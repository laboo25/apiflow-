package com.example.core.network

import android.util.Base64
import com.example.core.model.AuthType
import com.example.core.model.BodyType
import com.example.core.model.ExecutionResult
import com.example.core.model.KeyValueEntry
import com.example.core.model.RequestDraft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.Buffer
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class HttpExecutor {

    private val defaultClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(DEFAULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val timeoutClients = ConcurrentHashMap<Long, OkHttpClient>()

    private fun clientForTimeout(timeoutSeconds: Long): OkHttpClient {
        if (timeoutSeconds == DEFAULT_TIMEOUT_SECONDS) return defaultClient
        return timeoutClients.computeIfAbsent(timeoutSeconds) { seconds ->
            defaultClient.newBuilder()
                .connectTimeout(seconds, TimeUnit.SECONDS)
                .readTimeout(seconds, TimeUnit.SECONDS)
                .writeTimeout(seconds, TimeUnit.SECONDS)
                .build()
        }
    }

    suspend fun execute(
        draft: RequestDraft,
        variables: Map<String, String>,
    ): ExecutionResult {
        val timeoutSeconds = VariableResolver.parseTimeoutSeconds(variables)
        val extraParams = buildList {
            addAll(draft.params)
            if (draft.auth.type == AuthType.API_KEY &&
                !draft.auth.apiKeyInHeader &&
                draft.auth.apiKeyName.isNotBlank()
            ) {
                add(
                    KeyValueEntry(
                        key = draft.auth.apiKeyName,
                        value = draft.auth.apiKeyValue,
                        enabled = true,
                    ),
                )
            }
        }

        val finalUrl = VariableResolver.buildFinalUrl(draft.url, extraParams, variables)
        if (finalUrl.isBlank()) {
            return ExecutionResult(
                errorMessage = "Enter a valid URL before sending.",
                resolvedMethod = draft.method,
                resolvedUrl = draft.url,
            )
        }

        return try {
            val requestBuilder = Request.Builder().url(finalUrl)
            var hasUserAgent = false

            draft.headers.filter { it.enabled && it.key.isNotBlank() }.forEach { header ->
                val name = VariableResolver.resolve(header.key.trim(), variables)
                val value = VariableResolver.resolve(header.value, variables)
                if (name.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
                requestBuilder.addHeader(name, value)
            }
            if (!hasUserAgent) {
                requestBuilder.header("User-Agent", "ApiClient/1.0.0 (Android)")
            }

            when (draft.auth.type) {
                AuthType.BEARER -> {
                    val token = VariableResolver.resolve(draft.auth.bearerToken, variables)
                    if (token.isNotBlank()) {
                        requestBuilder.header("Authorization", "Bearer $token")
                    }
                }
                AuthType.BASIC -> {
                    val user = VariableResolver.resolve(draft.auth.basicUsername, variables)
                    val pass = VariableResolver.resolve(draft.auth.basicPassword, variables)
                    val encoded = Base64.encodeToString(
                        "$user:$pass".toByteArray(StandardCharsets.UTF_8),
                        Base64.NO_WRAP,
                    )
                    requestBuilder.header("Authorization", "Basic $encoded")
                }
                AuthType.API_KEY -> {
                    if (draft.auth.apiKeyInHeader && draft.auth.apiKeyName.isNotBlank()) {
                        val k = VariableResolver.resolve(draft.auth.apiKeyName.trim(), variables)
                        val v = VariableResolver.resolve(draft.auth.apiKeyValue, variables)
                        requestBuilder.header(k, v)
                    }
                }
                AuthType.NONE -> Unit
            }

            val body: RequestBody? = if (draft.method.supportsBody) {
                when (draft.bodyType) {
                    BodyType.NONE -> ByteArray(0).toRequestBody(null)
                    BodyType.JSON -> {
                        val resolved = VariableResolver.resolve(draft.rawBody, variables)
                        resolved.toRequestBody(BodyType.JSON.mediaType?.toMediaTypeOrNull())
                    }
                    BodyType.RAW_TEXT -> {
                        val resolved = VariableResolver.resolve(draft.rawBody, variables)
                        resolved.toRequestBody(BodyType.RAW_TEXT.mediaType?.toMediaTypeOrNull())
                    }
                    BodyType.FORM_URL_ENCODED -> {
                        val form = FormBody.Builder()
                        draft.formFields.filter { it.enabled && it.key.isNotBlank() }.forEach { field ->
                            form.add(
                                VariableResolver.resolve(field.key, variables),
                                VariableResolver.resolve(field.value, variables),
                            )
                        }
                        form.build()
                    }
                }
            } else {
                null
            }

            requestBuilder.method(draft.method.label, body)

            val client = clientForTimeout(timeoutSeconds)

            val startNs = System.nanoTime()
            val call = client.newCall(requestBuilder.build())
            call.await().use { response ->
                val contentTypeHeader = response.header("Content-Type")
                val isBinary = isBinaryContentType(contentTypeHeader)
                val (rawText, reportedSize, truncated) = withContext(Dispatchers.IO) {
                    if (isBinary) {
                        val size = response.body?.contentLength()?.coerceAtLeast(0L) ?: 0L
                        val label = contentTypeHeader?.substringBefore(';')?.trim().orEmpty().ifBlank { "binary" }
                        val sizeLabel = if (size > 0L) JsonSyntaxUtils.formatSize(size) else "unknown size"
                        Triple("Binary response ($label, $sizeLabel) — preview skipped to save memory.", size, false)
                    } else {
                        readBoundedBody(response)
                    }
                }
                val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

                val responseHeaders = response.headers.names().flatMap { name ->
                    response.headers.values(name).map { value ->
                        KeyValueEntry(key = name, value = value, enabled = true)
                    }
                }
                val statusMsg = response.message.ifBlank { defaultStatusText(response.code) }

                withContext(Dispatchers.Default) {
                    val (pretty, isJson) = when {
                        isBinary -> rawText to false
                        truncated -> "$rawText\n\n/* Preview truncated at ${JsonSyntaxUtils.formatSize(MAX_PREVIEW_BYTES.toLong())} (${JsonSyntaxUtils.formatSize(reportedSize)} total) */" to false
                        else -> JsonSyntaxUtils.prettyPrintIfJson(rawText)
                    }
                    val typeLabel = JsonSyntaxUtils.detectTypeLabel(contentTypeHeader, rawText)
                    val assertionResults = JsonSyntaxUtils.evaluateAssertions(
                        assertions = draft.assertions,
                        statusCode = response.code,
                        durationMs = durationMs,
                        body = rawText,
                        isJson = isJson,
                    )

                    ExecutionResult(
                        statusCode = response.code,
                        statusMessage = statusMsg,
                        durationMs = durationMs,
                        sizeBytes = reportedSize,
                        contentTypeLabel = typeLabel,
                        headers = responseHeaders,
                        rawBody = rawText,
                        prettyBody = pretty,
                        isJson = isJson,
                        assertionResults = assertionResults,
                        errorMessage = null,
                        resolvedMethod = draft.method,
                        resolvedUrl = finalUrl,
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val friendly = e.localizedMessage ?: e::class.java.simpleName
            ExecutionResult(
                statusCode = 0,
                statusMessage = "Network Error",
                durationMs = 0L,
                sizeBytes = 0L,
                contentTypeLabel = "ERR",
                rawBody = friendly,
                prettyBody = friendly,
                isJson = false,
                assertionResults = JsonSyntaxUtils.evaluateAssertions(
                    assertions = draft.assertions,
                    statusCode = 0,
                    durationMs = 0L,
                    body = "",
                    isJson = false,
                ),
                errorMessage = friendly,
                resolvedMethod = draft.method,
                resolvedUrl = finalUrl,
            )
        }
    }

    private fun readBoundedBody(response: Response): Triple<String, Long, Boolean> {
        val body = response.body ?: return Triple("", 0L, false)
        val contentLength = body.contentLength()
        val source = body.source()
        val buffer = Buffer()
        var totalRead = 0L
        var truncated = false

        while (totalRead < MAX_PREVIEW_BYTES) {
            val toRead = (MAX_PREVIEW_BYTES - totalRead).coerceAtMost(8192L)
            val read = source.read(buffer, toRead)
            if (read == -1L) break
            totalRead += read
        }

        // Check if more bytes remain beyond the preview cap without buffering them into RAM
        if (!source.exhausted()) {
            truncated = true
        }

        val finalSize = if (contentLength > 0L) contentLength else totalRead
        return Triple(buffer.readString(StandardCharsets.UTF_8), finalSize, truncated)
    }

    private fun isBinaryContentType(contentType: String?): Boolean {
        val ct = contentType?.lowercase(Locale.US)?.substringBefore(';')?.trim().orEmpty()
        if (ct.isEmpty()) return false
        return ct.startsWith("image/") ||
            ct.startsWith("audio/") ||
            ct.startsWith("video/") ||
            ct.startsWith("font/") ||
            ct == "application/octet-stream" ||
            ct == "application/pdf" ||
            ct == "application/zip" ||
            ct == "application/gzip"
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!cont.isCancelled) {
                        cont.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    cont.resume(response)
                }
            },
        )
    }

    private fun defaultStatusText(code: Int): String = when (code) {
        200 -> "OK"
        201 -> "Created"
        202 -> "Accepted"
        204 -> "No Content"
        301 -> "Moved Permanently"
        302 -> "Found"
        304 -> "Not Modified"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        403 -> "Forbidden"
        404 -> "Not Found"
        405 -> "Method Not Allowed"
        409 -> "Conflict"
        422 -> "Unprocessable Entity"
        429 -> "Too Many Requests"
        500 -> "Internal Server Error"
        502 -> "Bad Gateway"
        503 -> "Service Unavailable"
        504 -> "Gateway Timeout"
        else -> "HTTP $code"
    }

    companion object {
        private const val DEFAULT_TIMEOUT_SECONDS = 30L
        private const val MAX_PREVIEW_BYTES = 512 * 1024 // 512 KB bounded memory cap
    }
}
