package com.example.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.local.EntityJsonCodec
import com.example.core.data.repository.ApiWorkspaceRepository
import com.example.core.model.AppScreen
import com.example.core.model.AuthConfig
import com.example.core.model.BodyType
import com.example.core.model.CollectionSummary
import com.example.core.model.EnvironmentModel
import com.example.core.model.ExecutionResult
import com.example.core.model.HistorySummary
import com.example.core.model.HttpMethod
import com.example.core.model.KeyValueEntry
import com.example.core.model.MainTab
import com.example.core.model.RequestDraft
import com.example.core.model.ResponseAssertion
import com.example.core.model.SavedRequestItem
import com.example.core.model.ThemeMode
import com.example.core.network.CurlParser
import com.example.core.network.JsonSyntaxUtils
import com.example.core.network.VariableResolver
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class ApiWorkspaceUiState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val currentScreen: AppScreen = AppScreen.Tab(MainTab.HOME),
    val quickInput: String = "",
    val collections: List<CollectionSummary> = emptyList(),
    val savedRequests: List<SavedRequestItem> = emptyList(),
    val recentHistory: List<HistorySummary> = emptyList(),
    val environments: List<EnvironmentModel> = emptyList(),
    val activeEnvironmentId: Long? = null,
    val selectedEnvTabId: Long? = null,
    val activeEnvironment: EnvironmentModel? = null,
    val activeVariablesMap: Map<String, String> = emptyMap(),
    val selectedEnvForEditing: EnvironmentModel? = null,
    val requestDraft: RequestDraft = defaultStarterDraft(),
    val executionResult: ExecutionResult? = null,
    val isSending: Boolean = false,
    val snackbarMessage: String? = null,
) {

    companion object {
        fun defaultStarterDraft(): RequestDraft = RequestDraft(
            collectionName = "JSONPlaceholder",
            name = "Create post",
            method = HttpMethod.POST,
            url = "{base_url}/posts",
            headers = listOf(
                KeyValueEntry(key = "Accept", value = "application/json", enabled = true),
                KeyValueEntry(key = "Content-Type", value = "application/json", enabled = true),
            ),
            bodyType = BodyType.JSON,
            rawBody = "{\n  \"title\": \"ApiClient Test\",\n  \"body\": \"Sent from Android\",\n  \"userId\": 1\n}",
        )
    }
}

private data class LocalUiSlice(
    val currentScreen: AppScreen = AppScreen.Tab(MainTab.HOME),
    val quickInput: String = "",
    val selectedEnvTabId: Long? = null,
    val requestDraft: RequestDraft = ApiWorkspaceUiState.defaultStarterDraft(),
    val executionResult: ExecutionResult? = null,
    val isSending: Boolean = false,
    val snackbarMessage: String? = null,
)

class AppStateViewModel(
    private val repository: ApiWorkspaceRepository,
) : ViewModel() {

    private val localState = MutableStateFlow(LocalUiSlice())
    private var activeRequestJob: Job? = null

    val uiState: StateFlow<ApiWorkspaceUiState> = combine(
        repository.themeMode,
        repository.collections,
        repository.savedRequests,
        repository.recentHistory,
        repository.environments,
        repository.activeEnvironmentId,
        localState,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val themeMode = values[0] as ThemeMode
        @Suppress("UNCHECKED_CAST")
        val collections = values[1] as List<CollectionSummary>
        @Suppress("UNCHECKED_CAST")
        val savedRequests = values[2] as List<SavedRequestItem>
        @Suppress("UNCHECKED_CAST")
        val history = values[3] as List<HistorySummary>
        @Suppress("UNCHECKED_CAST")
        val envs = values[4] as List<EnvironmentModel>
        val activeEnvId = values[5] as Long?
        val local = values[6] as LocalUiSlice

        val activeEnv = envs.firstOrNull { it.id == activeEnvId } ?: envs.firstOrNull()
        val resolvedActiveEnvId = activeEnv?.id
        val selectedEnv = envs.firstOrNull { it.id == local.selectedEnvTabId } ?: activeEnv
        val activeVars = activeEnv?.variables?.associate { it.key to it.value }.orEmpty()

        ApiWorkspaceUiState(
            themeMode = themeMode,
            currentScreen = local.currentScreen,
            quickInput = local.quickInput,
            collections = collections,
            savedRequests = savedRequests,
            recentHistory = history,
            environments = envs,
            activeEnvironmentId = resolvedActiveEnvId,
            selectedEnvTabId = selectedEnv?.id,
            activeEnvironment = activeEnv,
            activeVariablesMap = activeVars,
            selectedEnvForEditing = selectedEnv,
            requestDraft = local.requestDraft,
            executionResult = local.executionResult,
            isSending = local.isSending,
            snackbarMessage = local.snackbarMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ApiWorkspaceUiState(),
    )

    fun selectTab(tab: MainTab) {
        localState.update { it.copy(currentScreen = AppScreen.Tab(tab)) }
    }

    fun openCollection(collectionId: Long) {
        localState.update { it.copy(currentScreen = AppScreen.CollectionDetail(collectionId)) }
    }

    fun navigateBackToHome() {
        localState.update { it.copy(currentScreen = AppScreen.Tab(MainTab.HOME)) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun toggleLightDark(isCurrentlyDark: Boolean) {
        val next = if (isCurrentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        viewModelScope.launch { repository.setThemeMode(next) }
    }

    fun updateQuickInput(value: String) {
        localState.update { it.copy(quickInput = value) }
    }

    fun launchFromQuickInput() {
        val input = localState.value.quickInput.trim()
        if (input.isEmpty()) {
            localState.update {
                it.copy(
                    requestDraft = RequestDraft(name = "New Request", method = HttpMethod.GET, url = "{base_url}/posts"),
                    currentScreen = AppScreen.Tab(MainTab.REQUEST),
                )
            }
            return
        }
        viewModelScope.launch {
            val isCurl = CurlParser.isCurlCommand(input)
            val parsed = withContext(Dispatchers.Default) { CurlParser.parseInput(input) }
            localState.update {
                it.copy(
                    quickInput = "",
                    requestDraft = parsed,
                    currentScreen = AppScreen.Tab(MainTab.REQUEST),
                    snackbarMessage = if (isCurl) "Imported cURL command" else null,
                )
            }
        }
    }

    fun openNewRequest(collectionId: Long? = null, collectionName: String = "Scratchpad") {
        localState.update {
            it.copy(
                requestDraft = RequestDraft(
                    collectionId = collectionId,
                    collectionName = collectionName,
                    name = "New Request",
                    method = HttpMethod.GET,
                    url = "{base_url}/",
                ),
                currentScreen = AppScreen.Tab(MainTab.REQUEST),
            )
        }
    }

    fun openSavedRequest(item: SavedRequestItem, autoSend: Boolean = false) {
        viewModelScope.launch {
            val draft = withContext(Dispatchers.Default) {
                RequestDraft(
                    savedRequestId = item.id,
                    collectionId = item.collectionId,
                    collectionName = item.collectionName,
                    name = item.name,
                    method = item.method,
                    url = item.url,
                    headers = EntityJsonCodec.decodeKeyValues(item.headersJson),
                    params = EntityJsonCodec.decodeKeyValues(item.paramsJson),
                    bodyType = item.bodyType,
                    rawBody = item.rawBody,
                    auth = EntityJsonCodec.decodeAuth(item.authJson),
                )
            }
            localState.update {
                it.copy(
                    requestDraft = draft,
                    currentScreen = AppScreen.Tab(MainTab.REQUEST),
                )
            }
            if (autoSend) {
                sendRequest()
            }
        }
    }

    fun openHistoryItem(summary: HistorySummary, openResponseTab: Boolean = false) {
        viewModelScope.launch {
            val item = withContext(Dispatchers.IO) { repository.getHistoryItem(summary.id) } ?: return@launch
            val (draft, result) = withContext(Dispatchers.Default) {
                val parsedDraft = RequestDraft(
                    collectionName = "History",
                    name = item.name,
                    method = item.method,
                    url = item.url,
                    headers = EntityJsonCodec.decodeKeyValues(item.requestHeadersJson),
                    params = EntityJsonCodec.decodeKeyValues(item.requestParamsJson),
                    bodyType = item.requestBodyType,
                    rawBody = item.requestRawBody,
                    auth = EntityJsonCodec.decodeAuth(item.requestAuthJson),
                )
                val (pretty, isJson) = JsonSyntaxUtils.prettyPrintIfJson(item.responseBody)
                val respHeaders = EntityJsonCodec.decodeKeyValues(item.responseHeadersJson)
                val contentType = respHeaders.firstOrNull { it.key.equals("content-type", true) }?.value
                val parsedResult = ExecutionResult(
                    statusCode = item.statusCode,
                    statusMessage = defaultStatusMessage(item.statusCode),
                    durationMs = item.durationMs,
                    sizeBytes = item.sizeBytes,
                    contentTypeLabel = JsonSyntaxUtils.detectTypeLabel(contentType, item.responseBody),
                    headers = respHeaders,
                    rawBody = item.responseBody,
                    prettyBody = pretty,
                    isJson = isJson,
                    assertionResults = JsonSyntaxUtils.evaluateAssertions(
                        assertions = parsedDraft.assertions,
                        statusCode = item.statusCode,
                        durationMs = item.durationMs,
                        body = item.responseBody,
                        isJson = isJson,
                    ),
                    resolvedMethod = item.method,
                    resolvedUrl = item.displayPath,
                    timestampMillis = item.executedAt,
                )
                parsedDraft to parsedResult
            }
            localState.update {
                it.copy(
                    requestDraft = draft,
                    executionResult = result,
                    currentScreen = AppScreen.Tab(if (openResponseTab) MainTab.RESPONSE else MainTab.REQUEST),
                )
            }
        }
    }

    fun updateDraft(transform: (RequestDraft) -> RequestDraft) {
        localState.update { it.copy(requestDraft = transform(it.requestDraft)) }
    }

    fun formatJsonBody() {
        val current = localState.value.requestDraft.rawBody
        viewModelScope.launch {
            val (pretty, isJson) = withContext(Dispatchers.Default) {
                JsonSyntaxUtils.prettyPrintIfJson(current)
            }
            if (isJson) {
                localState.update {
                    it.copy(
                        requestDraft = it.requestDraft.copy(rawBody = pretty),
                        snackbarMessage = "JSON formatted",
                    )
                }
            } else {
                localState.update { it.copy(snackbarMessage = "Body is not valid JSON") }
            }
        }
    }

    fun sendRequest() {
        if (localState.value.isSending) return
        val draft = localState.value.requestDraft
        val vars = uiState.value.activeVariablesMap

        localState.update { it.copy(isSending = true) }
        activeRequestJob?.cancel()
        activeRequestJob = viewModelScope.launch {
            try {
                val result = repository.executeAndRecord(draft, vars)
                localState.update {
                    it.copy(
                        isSending = false,
                        executionResult = result,
                        currentScreen = AppScreen.Tab(MainTab.RESPONSE),
                    )
                }
            } catch (_: CancellationException) {
                localState.update {
                    it.copy(
                        isSending = false,
                        snackbarMessage = "Request cancelled",
                    )
                }
            }
        }
    }

    fun cancelRequest() {
        activeRequestJob?.cancel()
        activeRequestJob = null
        localState.update { it.copy(isSending = false) }
    }

    fun importCurlIntoDraft(rawCurl: String): Boolean {
        val trimmed = rawCurl.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.Default) { CurlParser.parseInput(trimmed) }
            localState.update {
                it.copy(
                    requestDraft = parsed,
                    snackbarMessage = "Request updated from cURL",
                )
            }
        }
        return true
    }

    fun buildCurlForCurrentDraft(): String {
        return CurlParser.toCurl(localState.value.requestDraft, uiState.value.activeVariablesMap)
    }

    fun saveCurrentRequest(name: String, collectionId: Long, collectionName: String) {
        val draft = localState.value.requestDraft.copy(
            name = name.trim().ifBlank { VariableResolver.extractDisplayPath(localState.value.requestDraft.url) },
            collectionId = collectionId,
            collectionName = collectionName,
        )
        viewModelScope.launch {
            val savedId = repository.saveRequest(draft, collectionId)
            localState.update {
                it.copy(
                    requestDraft = draft.copy(savedRequestId = savedId),
                    snackbarMessage = "Saved to $collectionName",
                )
            }
        }
    }

    fun createCollection(name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createCollection(name, description)
            localState.update { it.copy(snackbarMessage = "Collection '$name' created") }
        }
    }

    fun deleteCollection(id: Long) {
        viewModelScope.launch {
            repository.deleteCollection(id)
            localState.update {
                it.copy(
                    currentScreen = AppScreen.Tab(MainTab.HOME),
                    snackbarMessage = "Collection deleted",
                )
            }
        }
    }

    fun deleteSavedRequest(id: Long) {
        viewModelScope.launch {
            repository.deleteSavedRequest(id)
            localState.update { it.copy(snackbarMessage = "Request deleted") }
        }
    }

    fun selectEnvTab(envId: Long) {
        localState.update { it.copy(selectedEnvTabId = envId) }
    }

    fun activateEnvironment(envId: Long) {
        viewModelScope.launch {
            repository.setActiveEnvironment(envId)
            val name = uiState.value.environments.firstOrNull { it.id == envId }?.name ?: "Environment"
            localState.update { it.copy(snackbarMessage = "Active environment: $name") }
        }
    }

    fun createEnvironment(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val newId = repository.createEnvironment(name)
            localState.update {
                it.copy(
                    selectedEnvTabId = newId,
                    snackbarMessage = "Created environment '$name'",
                )
            }
        }
    }

    fun deleteEnvironment(envId: Long) {
        if (uiState.value.environments.size <= 1) {
            showMessage("Keep at least one environment")
            return
        }
        viewModelScope.launch {
            repository.deleteEnvironment(envId)
            localState.update { it.copy(selectedEnvTabId = null, snackbarMessage = "Environment deleted") }
        }
    }

    fun upsertVariable(id: Long?, environmentId: Long, key: String, value: String, isSecret: Boolean) {
        if (key.isBlank()) return
        viewModelScope.launch {
            repository.upsertVariable(id, environmentId, key, value, isSecret)
            localState.update { it.copy(snackbarMessage = if (id == null) "Variable added" else "Variable updated") }
        }
    }

    fun deleteVariable(id: Long) {
        viewModelScope.launch {
            repository.deleteVariable(id)
            localState.update { it.copy(snackbarMessage = "Variable removed") }
        }
    }

    fun addAssertion(assertion: ResponseAssertion) {
        updateAssertionsOffMain { it + assertion }
    }

    fun removeAssertion(id: String) {
        updateAssertionsOffMain { list -> list.filterNot { it.id == id } }
    }

    private fun updateAssertionsOffMain(transform: (List<ResponseAssertion>) -> List<ResponseAssertion>) {
        val updatedAssertions = transform(localState.value.requestDraft.assertions)
        val currentResult = localState.value.executionResult
        localState.update { it.copy(requestDraft = it.requestDraft.copy(assertions = updatedAssertions)) }
        if (currentResult != null) {
            viewModelScope.launch {
                val evaluated = withContext(Dispatchers.Default) {
                    JsonSyntaxUtils.evaluateAssertions(
                        assertions = updatedAssertions,
                        statusCode = currentResult.statusCode,
                        durationMs = currentResult.durationMs,
                        body = currentResult.rawBody,
                        isJson = currentResult.isJson,
                    )
                }
                localState.update { slice ->
                    val latest = slice.executionResult ?: return@update slice
                    slice.copy(executionResult = latest.copy(assertionResults = evaluated))
                }
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            localState.update { it.copy(snackbarMessage = "History cleared") }
        }
    }

    fun showMessage(msg: String) {
        localState.update { it.copy(snackbarMessage = msg) }
    }

    fun consumeSnackbar() {
        localState.update { it.copy(snackbarMessage = null) }
    }

    private fun defaultStatusMessage(code: Int): String = when (code) {
        200 -> "OK"
        201 -> "Created"
        204 -> "No Content"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        403 -> "Forbidden"
        404 -> "Not Found"
        429 -> "Too Many Requests"
        500 -> "Internal Server Error"
        else -> "HTTP $code"
    }

    class Factory(
        private val repository: ApiWorkspaceRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppStateViewModel(repository) as T
        }
    }
}
