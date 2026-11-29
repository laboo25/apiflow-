package com.example.core.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.model.AuthConfig
import com.example.core.model.AuthType
import com.example.core.model.BodyType
import com.example.core.model.CollectionSummary
import com.example.core.model.EnvVariableModel
import com.example.core.model.HistoryItem
import com.example.core.model.HistorySummary
import com.example.core.model.HttpMethod
import com.example.core.model.KeyValueEntry
import com.example.core.model.SavedRequestItem
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "saved_requests",
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("collectionId"), Index("updatedAt")],
)
data class SavedRequestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val collectionId: Long,
    val name: String,
    val method: String,
    val url: String,
    val headersJson: String = "[]",
    val paramsJson: String = "[]",
    val bodyType: String = BodyType.NONE.name,
    val rawBody: String = "",
    val authJson: String = "{}",
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "request_history",
    indices = [Index("executedAt")],
)
data class RequestHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val method: String,
    val url: String,
    val displayPath: String,
    val statusCode: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val responseBody: String,
    val responseHeadersJson: String,
    val requestHeadersJson: String,
    val requestParamsJson: String,
    val requestBodyType: String,
    val requestRawBody: String,
    val requestAuthJson: String,
    val executedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "environments")
data class EnvironmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "env_variables",
    foreignKeys = [
        ForeignKey(
            entity = EnvironmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["environmentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("environmentId")],
)
data class EnvVariableEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val environmentId: Long,
    val varKey: String,
    val varValue: String,
    val isSecret: Boolean = false,
)

data class CollectionWithCountRow(
    val id: Long,
    val name: String,
    val description: String,
    val requestCount: Int,
) {
    fun toDomain() = CollectionSummary(id = id, name = name, description = description, requestCount = requestCount)
}

data class HistorySummaryRow(
    val id: Long,
    val name: String,
    val method: String,
    val displayPath: String,
    val statusCode: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val executedAt: Long,
) {
    fun toDomain() = HistorySummary(
        id = id,
        name = name,
        method = HttpMethod.fromString(method),
        displayPath = displayPath,
        statusCode = statusCode,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        executedAt = executedAt,
    )
}

object EntityJsonCodec {
    fun encodeKeyValues(list: List<KeyValueEntry>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("key", item.key)
                    put("value", item.value)
                    put("enabled", item.enabled)
                },
            )
        }
        return arr.toString()
    }

    fun decodeKeyValues(json: String): List<KeyValueEntry> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                KeyValueEntry(
                    id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    key = obj.optString("key"),
                    value = obj.optString("value"),
                    enabled = obj.optBoolean("enabled", true),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeAuth(auth: AuthConfig): String {
        return JSONObject().apply {
            put("type", auth.type.name)
            put("bearerToken", auth.bearerToken)
            put("basicUsername", auth.basicUsername)
            put("basicPassword", auth.basicPassword)
            put("apiKeyName", auth.apiKeyName)
            put("apiKeyValue", auth.apiKeyValue)
            put("apiKeyInHeader", auth.apiKeyInHeader)
        }.toString()
    }

    fun decodeAuth(json: String): AuthConfig {
        if (json.isBlank()) return AuthConfig()
        return try {
            val obj = JSONObject(json)
            val type = AuthType.entries.firstOrNull { it.name == obj.optString("type") } ?: AuthType.NONE
            AuthConfig(
                type = type,
                bearerToken = obj.optString("bearerToken"),
                basicUsername = obj.optString("basicUsername"),
                basicPassword = obj.optString("basicPassword"),
                apiKeyName = obj.optString("apiKeyName", "X-API-Key"),
                apiKeyValue = obj.optString("apiKeyValue"),
                apiKeyInHeader = obj.optBoolean("apiKeyInHeader", true),
            )
        } catch (_: Exception) {
            AuthConfig()
        }
    }
}

fun SavedRequestEntity.toDomain(collectionName: String): SavedRequestItem = SavedRequestItem(
    id = id,
    collectionId = collectionId,
    collectionName = collectionName,
    name = name,
    method = HttpMethod.fromString(method),
    url = url,
    headersJson = headersJson,
    paramsJson = paramsJson,
    bodyType = BodyType.entries.firstOrNull { it.name == bodyType } ?: BodyType.NONE,
    rawBody = rawBody,
    authJson = authJson,
    updatedAt = updatedAt,
)

fun RequestHistoryEntity.toDomain(): HistoryItem = HistoryItem(
    id = id,
    name = name,
    method = HttpMethod.fromString(method),
    url = url,
    displayPath = displayPath,
    statusCode = statusCode,
    durationMs = durationMs,
    sizeBytes = sizeBytes,
    responseBody = responseBody,
    responseHeadersJson = responseHeadersJson,
    requestHeadersJson = requestHeadersJson,
    requestParamsJson = requestParamsJson,
    requestBodyType = BodyType.entries.firstOrNull { it.name == requestBodyType } ?: BodyType.NONE,
    requestRawBody = requestRawBody,
    requestAuthJson = requestAuthJson,
    executedAt = executedAt,
)

fun EnvVariableEntity.toDomain(): EnvVariableModel = EnvVariableModel(
    id = id,
    environmentId = environmentId,
    key = varKey,
    value = varValue,
    isSecret = isSecret,
)
