package com.example.core.network

import com.example.core.model.KeyValueEntry
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object VariableResolver {
    private val braceRegex = Regex("""\{\{?\s*([A-Za-z0-9_.\-]+)\s*\}?\}""")

    fun resolve(input: String, variables: Map<String, String>): String {
        if (input.isEmpty() || variables.isEmpty()) return input
        return braceRegex.replace(input) { match ->
            val key = match.groupValues[1]
            variables[key] ?: match.value
        }
    }

    fun findPlaceholders(input: String): List<IntRange> {
        return braceRegex.findAll(input).map { it.range }.toList()
    }

    fun hasPlaceholders(input: String): Boolean {
        return '{' in input && braceRegex.containsMatchIn(input)
    }

    fun buildFinalUrl(
        rawUrl: String,
        params: List<KeyValueEntry>,
        variables: Map<String, String>,
    ): String {
        val resolvedBase = resolve(rawUrl.trim(), variables)
        val withScheme = when {
            resolvedBase.startsWith("http://", ignoreCase = true) ||
                resolvedBase.startsWith("https://", ignoreCase = true) -> resolvedBase
            resolvedBase.startsWith("localhost", ignoreCase = true) ||
                resolvedBase.startsWith("10.0.2.2") ||
                resolvedBase.startsWith("127.0.0.1") -> "http://$resolvedBase"
            resolvedBase.isNotEmpty() -> "https://$resolvedBase"
            else -> ""
        }
        if (withScheme.isEmpty()) return ""

        val enabledParams = params.filter { it.enabled && it.key.isNotBlank() }
        if (enabledParams.isEmpty()) return withScheme

        val encoded = enabledParams.joinToString("&") { entry ->
            val k = URLEncoder.encode(resolve(entry.key, variables), StandardCharsets.UTF_8.name())
            val v = URLEncoder.encode(resolve(entry.value, variables), StandardCharsets.UTF_8.name())
            "$k=$v"
        }
        val separator = if ('?' in withScheme) "&" else "?"
        return "$withScheme$separator$encoded"
    }

    fun extractDisplayPath(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return "/"
        return try {
            val cleaned = trimmed.replace(Regex("""\{\{?[^}]+\}?\}"""), "https://placeholder")
            val uri = URI(cleaned)
            val path = uri.rawPath.orEmpty().ifEmpty { "/" }
            val query = uri.rawQuery?.let { "?$it" }.orEmpty()
            "$path$query"
        } catch (_: Exception) {
            trimmed
        }
    }

    fun parseTimeoutSeconds(variables: Map<String, String>): Long {
        val raw = variables["timeout"]?.trim()?.lowercase() ?: return 30L
        val digits = raw.removeSuffix("ms").removeSuffix("s").toLongOrNull() ?: return 30L
        return if (raw.endsWith("ms")) (digits / 1000L).coerceIn(3L, 120L) else digits.coerceIn(3L, 120L)
    }
}
