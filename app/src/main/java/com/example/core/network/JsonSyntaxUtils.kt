package com.example.core.network

import com.example.core.model.AssertionKind
import com.example.core.model.AssertionResult
import com.example.core.model.ResponseAssertion
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.Locale

object JsonSyntaxUtils {

    private const val MAX_FORMAT_CHARS = 120_000

    fun prettyPrintIfJson(raw: String): Pair<String, Boolean> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return raw to false
        if (trimmed.length > MAX_FORMAT_CHARS) {
            val looksLikeJson = (trimmed.startsWith("{") && trimmed.endsWith("}")) ||
                (trimmed.startsWith("[") && trimmed.endsWith("]"))
            return raw to looksLikeJson
        }
        return try {
            val parsed = JSONTokener(trimmed).nextValue()
            when (parsed) {
                is JSONObject -> parsed.toString(2) to true
                is JSONArray -> parsed.toString(2) to true
                else -> raw to false
            }
        } catch (_: Exception) {
            raw to false
        }
    }

    fun isValidJson(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val parsed = JSONTokener(trimmed).nextValue()
            parsed is JSONObject || parsed is JSONArray
        } catch (_: Exception) {
            false
        }
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.2f MB", mb)
    }

    fun detectTypeLabel(contentType: String?, body: String): String {
        val ct = contentType?.lowercase(Locale.US).orEmpty()
        return when {
            "json" in ct -> "JSON"
            "html" in ct -> "HTML"
            "xml" in ct -> "XML"
            "javascript" in ct -> "JS"
            "text/plain" in ct -> "TEXT"
            isValidJson(body) -> "JSON"
            body.trimStart().startsWith("<html", ignoreCase = true) -> "HTML"
            body.trimStart().startsWith("<") -> "XML"
            else -> "TEXT"
        }
    }

    fun evaluateAssertions(
        assertions: List<ResponseAssertion>,
        statusCode: Int,
        durationMs: Long,
        body: String,
        isJson: Boolean,
    ): List<AssertionResult> {
        return assertions.filter { it.enabled }.map { assertion ->
            when (assertion.kind) {
                AssertionKind.STATUS_2XX -> {
                    val pass = statusCode in 200..299
                    AssertionResult(
                        id = assertion.id,
                        label = "Status is 2xx",
                        passed = pass,
                        detail = if (pass) "Received HTTP $statusCode" else "Expected 2xx, got $statusCode",
                    )
                }
                AssertionKind.STATUS_EQUALS -> {
                    val target = assertion.expected.trim().toIntOrNull()
                    val pass = target != null && statusCode == target
                    AssertionResult(
                        id = assertion.id,
                        label = "Status == ${assertion.expected.ifBlank { "?" }}",
                        passed = pass,
                        detail = if (pass) "Matched HTTP $statusCode" else "Got HTTP $statusCode",
                    )
                }
                AssertionKind.TIME_UNDER_MS -> {
                    val limit = assertion.expected.trim().toLongOrNull() ?: 2000L
                    val pass = durationMs in 0 until limit
                    AssertionResult(
                        id = assertion.id,
                        label = "Response time < ${limit} ms",
                        passed = pass,
                        detail = "Completed in $durationMs ms",
                    )
                }
                AssertionKind.VALID_JSON -> {
                    AssertionResult(
                        id = assertion.id,
                        label = "Valid JSON response",
                        passed = isJson,
                        detail = if (isJson) "Parsed JSON payload" else "Response is not valid JSON",
                    )
                }
                AssertionKind.JSON_KEY_EXISTS -> {
                    val keyPath = assertion.expected.trim()
                    val exists = keyPath.isNotEmpty() && hasJsonKey(body, keyPath)
                    AssertionResult(
                        id = assertion.id,
                        label = "JSON key '$keyPath' exists",
                        passed = exists,
                        detail = if (exists) "Key found in JSON" else "Key '$keyPath' not found",
                    )
                }
                AssertionKind.BODY_CONTAINS -> {
                    val needle = assertion.expected
                    val pass = needle.isNotEmpty() && body.contains(needle, ignoreCase = false)
                    AssertionResult(
                        id = assertion.id,
                        label = "Body contains '$needle'",
                        passed = pass,
                        detail = if (pass) "Substring matched" else "Substring missing",
                    )
                }
            }
        }
    }

    private fun hasJsonKey(body: String, dotPath: String): Boolean {
        return try {
            var current: Any? = JSONTokener(body.trim()).nextValue()
            val segments = dotPath.split(".")
            for (seg in segments) {
                current = when (current) {
                    is JSONObject -> if (current.has(seg)) current.get(seg) else return false
                    is JSONArray -> {
                        val idx = seg.toIntOrNull() ?: return false
                        if (idx in 0 until current.length()) current.get(idx) else return false
                    }
                    else -> return false
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
