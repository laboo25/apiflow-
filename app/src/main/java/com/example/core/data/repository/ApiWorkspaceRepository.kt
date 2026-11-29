package com.example.core.data.repository

import com.example.core.data.local.ApiDao
import com.example.core.data.local.CollectionEntity
import com.example.core.data.local.EntityJsonCodec
import com.example.core.data.local.EnvVariableEntity
import com.example.core.data.local.EnvironmentEntity
import com.example.core.data.local.RequestHistoryEntity
import com.example.core.data.local.SavedRequestEntity
import com.example.core.data.local.ThemePreferences
import com.example.core.data.local.toDomain
import com.example.core.model.CollectionSummary
import com.example.core.model.EnvironmentModel
import com.example.core.model.ExecutionResult
import com.example.core.model.HistoryItem
import com.example.core.model.HistorySummary
import com.example.core.model.RequestDraft
import com.example.core.model.SavedRequestItem
import com.example.core.model.ThemeMode
import com.example.core.network.HttpExecutor
import com.example.core.network.VariableResolver
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class ApiWorkspaceRepository(
    private val dao: ApiDao,
    private val prefs: ThemePreferences,
    private val httpExecutor: HttpExecutor,
) {
    val themeMode: Flow<ThemeMode> = prefs.themeMode

    val activeEnvironmentId: Flow<Long?> = prefs.activeEnvironmentId

    val collections: Flow<List<CollectionSummary>> = dao.observeCollectionsWithCount().map { rows ->
        rows.map { it.toDomain() }
    }

    val savedRequests: Flow<List<SavedRequestItem>> = combine(
        dao.observeAllSavedRequests(),
        dao.observeCollectionsWithCount(),
    ) { requests, cols ->
        val colNames = cols.associate { it.id to it.name }
        requests.map { req -> req.toDomain(colNames[req.collectionId] ?: "Collection") }
    }

    val recentHistory: Flow<List<HistorySummary>> = dao.observeRecentHistorySummaries().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun getHistoryItem(id: Long): HistoryItem? = dao.getHistoryById(id)?.toDomain()

    val environments: Flow<List<EnvironmentModel>> = combine(
        dao.observeEnvironments(),
        dao.observeAllEnvVariables(),
    ) { envs, vars ->
        val grouped = vars.groupBy { it.environmentId }
        envs.map { env ->
            EnvironmentModel(
                id = env.id,
                name = env.name,
                variables = grouped[env.id].orEmpty().map { it.toDomain() },
            )
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        prefs.setThemeMode(mode)
    }

    suspend fun setActiveEnvironment(id: Long) {
        prefs.setActiveEnvironmentId(id)
    }

    suspend fun createCollection(name: String, description: String): Long {
        return dao.insertCollection(CollectionEntity(name = name.trim(), description = description.trim()))
    }

    suspend fun deleteCollection(id: Long) {
        dao.deleteCollectionById(id)
    }

    suspend fun saveRequest(draft: RequestDraft, targetCollectionId: Long): Long {
        val entity = SavedRequestEntity(
            id = draft.savedRequestId ?: 0L,
            collectionId = targetCollectionId,
            name = draft.name.ifBlank { VariableResolver.extractDisplayPath(draft.url) },
            method = draft.method.label,
            url = draft.url.trim(),
            headersJson = EntityJsonCodec.encodeKeyValues(draft.headers),
            paramsJson = EntityJsonCodec.encodeKeyValues(draft.params),
            bodyType = draft.bodyType.name,
            rawBody = draft.rawBody,
            authJson = EntityJsonCodec.encodeAuth(draft.auth),
            updatedAt = System.currentTimeMillis(),
        )
        return dao.insertSavedRequest(entity)
    }

    suspend fun deleteSavedRequest(id: Long) {
        dao.deleteSavedRequestById(id)
    }

    suspend fun createEnvironment(name: String): Long {
        return dao.insertEnvironment(EnvironmentEntity(name = name.trim()))
    }

    suspend fun deleteEnvironment(id: Long) {
        dao.deleteEnvironmentById(id)
    }

    suspend fun upsertVariable(
        id: Long?,
        environmentId: Long,
        key: String,
        value: String,
        isSecret: Boolean,
    ) {
        val entity = EnvVariableEntity(
            id = id ?: 0L,
            environmentId = environmentId,
            varKey = key.trim(),
            varValue = value,
            isSecret = isSecret,
        )
        if (id == null || id == 0L) {
            dao.insertEnvVariable(entity)
        } else {
            dao.updateEnvVariable(entity)
        }
    }

    suspend fun deleteVariable(id: Long) {
        dao.deleteEnvVariableById(id)
    }

    suspend fun clearHistory() {
        dao.clearHistory()
    }

    suspend fun executeAndRecord(
        draft: RequestDraft,
        variables: Map<String, String>,
    ): ExecutionResult {
        val result = httpExecutor.execute(draft, variables)
        if (result.statusCode > 0) {
            val displayPath = VariableResolver.extractDisplayPath(
                VariableResolver.resolve(draft.url, variables),
            )
            dao.insertHistory(
                RequestHistoryEntity(
                    name = draft.name.ifBlank { displayPath },
                    method = draft.method.label,
                    url = draft.url,
                    displayPath = displayPath,
                    statusCode = result.statusCode,
                    durationMs = result.durationMs,
                    sizeBytes = result.sizeBytes,
                    responseBody = result.prettyBody.take(32_000),
                    responseHeadersJson = EntityJsonCodec.encodeKeyValues(result.headers),
                    requestHeadersJson = EntityJsonCodec.encodeKeyValues(draft.headers),
                    requestParamsJson = EntityJsonCodec.encodeKeyValues(draft.params),
                    requestBodyType = draft.bodyType.name,
                    requestRawBody = draft.rawBody.take(16_000),
                    requestAuthJson = EntityJsonCodec.encodeAuth(draft.auth),
                    executedAt = System.currentTimeMillis(),
                ),
            )
            dao.pruneOldHistory(keepCount = 50)
        }
        return result
    }
}
