package com.example.core.network

import com.example.core.model.AuthConfig
import com.example.core.model.AuthType
import com.example.core.model.BodyType
import com.example.core.model.HttpMethod
import com.example.core.model.KeyValueEntry
import com.example.core.model.RequestDraft

object CurlParser {

    fun isCurlCommand(raw: String): Boolean {
        val trimmed = raw.trimStart()
        return trimmed.startsWith("curl ", ignoreCase = true) || trimmed.equals("curl", ignoreCase = true)
    }

    fun parseInput(raw: String): RequestDraft {
        val trimmed = raw.trim()
        if (isCurlCommand(trimmed)) {
            return parseCurl(trimmed)
        }
        val normalizedUrl = when {
            trimmed.isEmpty() -> ""
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("{") -> trimmed
            trimmed.startsWith("localhost", ignoreCase = true) ||
                trimmed.startsWith("10.0.2.2") ||
                trimmed.startsWith("127.0.0.1") -> "http://$trimmed"
            else -> "https://$trimmed"
        }
        return RequestDraft(
            name = VariableResolver.extractDisplayPath(normalizedUrl).ifBlank { "Quick Request" },
            method = HttpMethod.GET,
            url = normalizedUrl,
        )
    }

    fun parseCurl(command: String): RequestDraft {
        val tokens = tokenize(command.replace("\\\n", " ").replace("\\\r\n", " "))
        var method: HttpMethod? = null
        var url = ""
        val headers = mutableListOf<KeyValueEntry>()
        val dataParts = mutableListOf<String>()
        var auth = AuthConfig()

        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            when {
                token == "curl" -> Unit
                token == "-X" || token == "--request" -> {
                    if (i + 1 < tokens.size) {
                        method = HttpMethod.fromString(tokens[++i])
                    }
                }
                token.startsWith("-X") && token.length > 2 -> {
                    method = HttpMethod.fromString(token.substring(2))
                }
                token == "-H" || token == "--header" -> {
                    if (i + 1 < tokens.size) {
                        val headerLine = tokens[++i]
                        val colonIndex = headerLine.indexOf(':')
                        if (colonIndex > 0) {
                            val key = headerLine.substring(0, colonIndex).trim()
                            val value = headerLine.substring(colonIndex + 1).trim()
                            if (key.equals("Authorization", ignoreCase = true) &&
                                value.startsWith("Bearer ", ignoreCase = true)
                            ) {
                                auth = AuthConfig(
                                    type = AuthType.BEARER,
                                    bearerToken = value.substring(7).trim(),
                                )
                            } else {
                                headers.add(KeyValueEntry(key = key, value = value, enabled = true))
                            }
                        }
                    }
                }
                token == "-d" || token == "--data" || token == "--data-raw" ||
                    token == "--data-binary" || token == "--data-urlencode" -> {
                    if (i + 1 < tokens.size) {
                        dataParts.add(tokens[++i])
                    }
                }
                token == "-u" || token == "--user" -> {
                    if (i + 1 < tokens.size) {
                        val creds = tokens[++i]
                        val parts = creds.split(":", limit = 2)
                        auth = AuthConfig(
                            type = AuthType.BASIC,
                            basicUsername = parts.getOrElse(0) { "" },
                            basicPassword = parts.getOrElse(1) { "" },
                        )
                    }
                }
                token == "-A" || token == "--user-agent" -> {
                    if (i + 1 < tokens.size) {
                        headers.add(KeyValueEntry(key = "User-Agent", value = tokens[++i], enabled = true))
                    }
                }
                token == "--url" -> {
                    if (i + 1 < tokens.size) {
                        url = tokens[++i]
                    }
                }
                !token.startsWith("-") && url.isEmpty() &&
                    (token.startsWith("http://", true) ||
                        token.startsWith("https://", true) ||
                        token.contains(".") ||
                        token.contains("{")) -> {
                    url = token
                }
            }
            i++
        }

        val combinedBody = dataParts.joinToString("&")
        val resolvedMethod = method ?: if (combinedBody.isNotEmpty()) HttpMethod.POST else HttpMethod.GET
        val isJson = combinedBody.trimStart().startsWith("{") ||
            combinedBody.trimStart().startsWith("[") ||
            headers.any {
                it.key.equals("Content-Type", ignoreCase = true) &&
                    it.value.contains("json", ignoreCase = true)
            }
        val bodyType = when {
            combinedBody.isEmpty() -> BodyType.NONE
            isJson -> BodyType.JSON
            else -> BodyType.RAW_TEXT
        }
        val finalBody = if (isJson) JsonSyntaxUtils.prettyPrintIfJson(combinedBody).first else combinedBody

        return RequestDraft(
            name = VariableResolver.extractDisplayPath(url).ifBlank { "cURL Request" },
            method = resolvedMethod,
            url = url,
            headers = headers.ifEmpty {
                listOf(KeyValueEntry(key = "Accept", value = "application/json", enabled = true))
            },
            bodyType = bodyType,
            rawBody = finalBody,
            auth = auth,
        )
    }

    fun toCurl(draft: RequestDraft, variables: Map<String, String>): String {
        val finalUrl = VariableResolver.buildFinalUrl(draft.url, draft.params, variables)
            .ifEmpty { "https://example.com" }
        val sb = StringBuilder("curl -X ${draft.method.label} '${escapeSingleQuotes(finalUrl)}'")

        draft.headers.filter { it.enabled && it.key.isNotBlank() }.forEach { h ->
            val k = VariableResolver.resolve(h.key, variables)
            val v = VariableResolver.resolve(h.value, variables)
            sb.append(" \\\n  -H '${escapeSingleQuotes("$k: $v")}'")
        }

        when (draft.auth.type) {
            AuthType.BEARER -> {
                val token = VariableResolver.resolve(draft.auth.bearerToken, variables)
                if (token.isNotBlank()) {
                    sb.append(" \\\n  -H 'Authorization: Bearer ${escapeSingleQuotes(token)}'")
                }
            }
            AuthType.BASIC -> {
                val u = VariableResolver.resolve(draft.auth.basicUsername, variables)
                val p = VariableResolver.resolve(draft.auth.basicPassword, variables)
                sb.append(" \\\n  -u '${escapeSingleQuotes("$u:$p")}'")
            }
            AuthType.API_KEY -> {
                if (draft.auth.apiKeyInHeader && draft.auth.apiKeyName.isNotBlank()) {
                    val v = VariableResolver.resolve(draft.auth.apiKeyValue, variables)
                    sb.append(" \\\n  -H '${escapeSingleQuotes("${draft.auth.apiKeyName}: $v")}'")
                }
            }
            AuthType.NONE -> Unit
        }

        if (draft.method.supportsBody && draft.bodyType != BodyType.NONE) {
            val bodyContent = when (draft.bodyType) {
                BodyType.FORM_URL_ENCODED -> draft.formFields
                    .filter { it.enabled && it.key.isNotBlank() }
                    .joinToString("&") {
                        "${VariableResolver.resolve(it.key, variables)}=${VariableResolver.resolve(it.value, variables)}"
                    }
                else -> VariableResolver.resolve(draft.rawBody, variables)
            }
            if (bodyContent.isNotBlank()) {
                if (draft.bodyType == BodyType.JSON &&
                    draft.headers.none { it.enabled && it.key.equals("Content-Type", true) }
                ) {
                    sb.append(" \\\n  -H 'Content-Type: application/json'")
                }
                sb.append(" \\\n  -d '${escapeSingleQuotes(bodyContent)}'")
            }
        }
        return sb.toString()
    }

    private fun escapeSingleQuotes(value: String): String = value.replace("'", "'\\''")

    private fun tokenize(input: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inSingleQuote = false
        var inDoubleQuote = false
        var escaping = false

        for (ch in input) {
            when {
                escaping -> {
                    current.append(ch)
                    escaping = false
                }
                ch == '\\' && !inSingleQuote -> escaping = true
                ch == '\'' && !inDoubleQuote -> inSingleQuote = !inSingleQuote
                ch == '"' && !inSingleQuote -> inDoubleQuote = !inDoubleQuote
                ch.isWhitespace() && !inSingleQuote && !inDoubleQuote -> {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current.setLength(0)
                    }
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }
}
