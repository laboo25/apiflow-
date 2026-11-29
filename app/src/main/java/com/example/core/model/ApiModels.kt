package com.example.core.model

import androidx.compose.runtime.Immutable
import java.util.UUID

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class HttpMethod(val label: String, val shortLabel: String, val supportsBody: Boolean) {
    GET("GET", "GET", false),
    POST("POST", "POST", true),
    PUT("PUT", "PUT", true),
    DELETE("DELETE", "DEL", false),
    PATCH("PATCH", "PATCH", true),
    HEAD("HEAD", "HEAD", false),
    OPTIONS("OPTIONS", "OPT", false);

    companion object {
        fun fromString(value: String): HttpMethod =
            entries.firstOrNull {
                it.name.equals(value.trim(), ignoreCase = true) ||
                    it.shortLabel.equals(value.trim(), ignoreCase = true)
            } ?: GET
    }
}

enum class BodyType(val label: String, val mediaType: String?) {
    NONE("None", null),
    JSON("JSON", "application/json; charset=utf-8"),
    FORM_URL_ENCODED("Form", "application/x-www-form-urlencoded"),
    RAW_TEXT("Raw", "text/plain; charset=utf-8"),
}

enum class AuthType(val label: String) {
    NONE("None"),
    BEARER("Bearer"),
    BASIC("Basic"),
    API_KEY("API Key"),
}

@Immutable
data class KeyValueEntry(
    val id: String = UUID.randomUUID().toString(),
    val key: String = "",
    val value: String = "",
    val enabled: Boolean = true,
)

@Immutable
data class AuthConfig(
    val type: AuthType = AuthType.NONE,
    val bearerToken: String = "",
    val basicUsername: String = "",
    val basicPassword: String = "",
    val apiKeyName: String = "X-API-Key",
    val apiKeyValue: String = "",
    val apiKeyInHeader: Boolean = true,
)

enum class AssertionKind(val label: String) {
    STATUS_2XX("Status is 2xx"),
    STATUS_EQUALS("Status equals"),
    TIME_UNDER_MS("Response time < ms"),
    VALID_JSON("Valid JSON body"),
    JSON_KEY_EXISTS("JSON key exists"),
    BODY_CONTAINS("Body contains"),
}

@Immutable
data class ResponseAssertion(
    val id: String = UUID.randomUUID().toString(),
    val kind: AssertionKind,
    val expected: String = "",
    val enabled: Boolean = true,
)

@Immutable
data class AssertionResult(
    val id: String,
    val label: String,
    val passed: Boolean,
    val detail: String,
)

@Immutable
data class RequestDraft(
    val savedRequestId: Long? = null,
    val collectionId: Long? = null,
    val collectionName: String = "Scratchpad",
    val name: String = "New Request",
    val method: HttpMethod = HttpMethod.GET,
    val url: String = "",
    val params: List<KeyValueEntry> = emptyList(),
    val headers: List<KeyValueEntry> = listOf(
        KeyValueEntry(key = "Accept", value = "application/json", enabled = true),
    ),
    val bodyType: BodyType = BodyType.NONE,
    val rawBody: String = "",
    val formFields: List<KeyValueEntry> = emptyList(),
    val auth: AuthConfig = AuthConfig(),
    val assertions: List<ResponseAssertion> = defaultAssertions(),
) {
    companion object {
        fun defaultAssertions(): List<ResponseAssertion> = listOf(
            ResponseAssertion(kind = AssertionKind.STATUS_2XX),
            ResponseAssertion(kind = AssertionKind.TIME_UNDER_MS, expected = "2000"),
            ResponseAssertion(kind = AssertionKind.VALID_JSON),
        )
    }
}

@Immutable
data class ExecutionResult(
    val statusCode: Int = 0,
    val statusMessage: String = "",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val contentTypeLabel: String = "TEXT",
    val headers: List<KeyValueEntry> = emptyList(),
    val rawBody: String = "",
    val prettyBody: String = "",
    val isJson: Boolean = false,
    val assertionResults: List<AssertionResult> = emptyList(),
    val errorMessage: String? = null,
    val resolvedMethod: HttpMethod = HttpMethod.GET,
    val resolvedUrl: String = "",
    val timestampMillis: Long = System.currentTimeMillis(),
) {
    val isError: Boolean get() = errorMessage != null && statusCode == 0
}

@Immutable
data class CollectionSummary(
    val id: Long,
    val name: String,
    val description: String,
    val requestCount: Int,
)

@Immutable
data class SavedRequestItem(
    val id: Long,
    val collectionId: Long,
    val collectionName: String,
    val name: String,
    val method: HttpMethod,
    val url: String,
    val headersJson: String,
    val paramsJson: String,
    val bodyType: BodyType,
    val rawBody: String,
    val authJson: String,
    val updatedAt: Long,
)

@Immutable
data class HistorySummary(
    val id: Long,
    val name: String,
    val method: HttpMethod,
    val displayPath: String,
    val statusCode: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val executedAt: Long,
)

@Immutable
data class HistoryItem(
    val id: Long,
    val name: String,
    val method: HttpMethod,
    val url: String,
    val displayPath: String,
    val statusCode: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val responseBody: String,
    val responseHeadersJson: String,
    val requestHeadersJson: String,
    val requestParamsJson: String,
    val requestBodyType: BodyType,
    val requestRawBody: String,
    val requestAuthJson: String,
    val executedAt: Long,
)

@Immutable
data class EnvVariableModel(
    val id: Long,
    val environmentId: Long,
    val key: String,
    val value: String,
    val isSecret: Boolean,
)

@Immutable
data class EnvironmentModel(
    val id: Long,
    val name: String,
    val variables: List<EnvVariableModel>,
)
