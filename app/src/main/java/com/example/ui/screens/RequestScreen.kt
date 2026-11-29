package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.HttpMethod
import com.example.core.model.RequestDraft
import com.example.core.network.VariableResolver
import com.example.ui.components.BorderedSurfaceCard
import com.example.ui.components.EnvVariableVisualTransformation
import com.example.ui.components.SegmentedPillBar
import com.example.ui.components.SquareIconButton
import com.example.ui.navigation.ApiWorkspaceUiState
import com.example.ui.theme.Dimens
import com.example.ui.theme.UrlTextStyle
import com.example.ui.theme.apiColors

private enum class RequestSubTab(val label: String) {
    PARAMS("Params"),
    HEADERS("Headers"),
    BODY("Body"),
    AUTH("Auth"),
}

@Composable
fun RequestScreen(
    state: ApiWorkspaceUiState,
    onBack: () -> Unit,
    onNewRequest: () -> Unit,
    onUpdateDraft: ((RequestDraft) -> RequestDraft) -> Unit,
    onFormatJson: () -> Unit,
    onSend: () -> Unit,
    onCancelSend: () -> Unit,
    onSaveRequest: (String, Long, String) -> Unit,
    onBuildCurl: () -> String,
    onImportCurl: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val draft = state.requestDraft
    val clipboard = LocalClipboardManager.current
    var activeSubTab by remember { mutableStateOf(RequestSubTab.BODY) }
    var showMoreMethods by remember { mutableStateOf(false) }
    var showCurlDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }

    val primaryMethods = remember {
        listOf(HttpMethod.GET, HttpMethod.POST, HttpMethod.PUT, HttpMethod.DELETE)
    }
    val extraMethods = remember {
        listOf(HttpMethod.PATCH, HttpMethod.HEAD, HttpMethod.OPTIONS)
    }
    val apiColors = MaterialTheme.apiColors
    val primaryColor = MaterialTheme.colorScheme.primary
    val envVarTransformation = remember(primaryColor) { EnvVariableVisualTransformation(primaryColor) }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = Dimens.screenPadding,
                end = Dimens.screenPadding,
                top = 12.dp,
                bottom = 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar: Back + Request Title/Collection + Save
            item(key = "request_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SquareIconButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Back",
                        onClick = onBack,
                        modifier = Modifier.testTag("request_back_button"),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = draft.name.ifBlank { "Untitled Request" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = draft.collectionName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    SquareIconButton(
                        icon = Icons.Outlined.Add,
                        contentDescription = "New blank request",
                        onClick = onNewRequest,
                        modifier = Modifier.testTag("new_request_button"),
                    )
                    SquareIconButton(
                        icon = Icons.Outlined.BookmarkBorder,
                        contentDescription = "Save request",
                        onClick = { showSaveDialog = true },
                        modifier = Modifier.testTag("save_request_button"),
                    )
                }
            }

            // HTTP Method Selector + Extra methods button
            item(key = "method_selector") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SegmentedPillBar(
                        items = primaryMethods,
                        selectedItem = draft.method,
                        onSelect = { m -> onUpdateDraft { it.copy(method = m) } },
                        labelProvider = { it.shortLabel },
                        activeTextColorProvider = { m -> apiColors.method.forMethod(m.label).content },
                        modifier = Modifier.weight(1f),
                        testTagPrefix = "method",
                    )
                    Box {
                        SquareIconButton(
                            icon = Icons.Outlined.MoreHoriz,
                            contentDescription = "More HTTP methods",
                            onClick = { showMoreMethods = true },
                            tint = if (draft.method in extraMethods) {
                                MaterialTheme.apiColors.method.forMethod(draft.method.label).content
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        DropdownMenu(
                            expanded = showMoreMethods,
                            onDismissRequest = { showMoreMethods = false },
                        ) {
                            extraMethods.forEach { method ->
                                DropdownMenuItem(
                                    text = { Text(method.label) },
                                    onClick = {
                                        onUpdateDraft { it.copy(method = method) }
                                        showMoreMethods = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // URL Input Field with {variable} highlighting
            item(key = "url_input_card") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BorderedSurfaceCard {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            if (draft.url.isEmpty()) {
                                Text(
                                    text = "{base_url}/v1/endpoint",
                                    style = UrlTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            BasicTextField(
                                value = draft.url,
                                onValueChange = { url -> onUpdateDraft { it.copy(url = url) } },
                                singleLine = true,
                                textStyle = UrlTextStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                visualTransformation = envVarTransformation,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("request_url_input"),
                            )
                        }
                    }
                    val hasPlaceholders = remember(draft.url) { VariableResolver.hasPlaceholders(draft.url) }
                    if (hasPlaceholders) {
                        val resolved = remember(draft.url, state.activeVariablesMap) {
                            VariableResolver.resolve(draft.url, state.activeVariablesMap)
                        }
                        Text(
                            text = "Resolved: $resolved",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }

            // Params / Headers / Body / Auth segmented sub-tabs
            item(key = "request_sub_tabs") {
                SegmentedPillBar(
                    items = RequestSubTab.entries,
                    selectedItem = activeSubTab,
                    onSelect = { activeSubTab = it },
                    labelProvider = { tab ->
                        when (tab) {
                            RequestSubTab.PARAMS -> if (draft.params.isNotEmpty()) "Params (${draft.params.size})" else "Params"
                            RequestSubTab.HEADERS -> if (draft.headers.isNotEmpty()) "Headers (${draft.headers.size})" else "Headers"
                            RequestSubTab.BODY -> "Body"
                            RequestSubTab.AUTH -> "Auth"
                        }
                    },
                    testTagPrefix = "request_tab",
                )
            }

            // Active sub-tab content
            item(key = "request_sub_tab_content") {
                when (activeSubTab) {
                    RequestSubTab.PARAMS -> KeyValueListEditor(
                        entries = draft.params,
                        keyPlaceholder = "param",
                        valuePlaceholder = "value",
                        addButtonLabel = "+ Add query param",
                        onUpdateEntries = { params -> onUpdateDraft { it.copy(params = params) } },
                        testTagPrefix = "param",
                    )
                    RequestSubTab.HEADERS -> KeyValueListEditor(
                        entries = draft.headers,
                        keyPlaceholder = "Header",
                        valuePlaceholder = "Value",
                        addButtonLabel = "+ Add header",
                        onUpdateEntries = { headers -> onUpdateDraft { it.copy(headers = headers) } },
                        presets = listOf(
                            "Content-Type" to "application/json",
                            "Accept" to "application/json",
                            "Cache-Control" to "no-cache",
                        ),
                        testTagPrefix = "header",
                    )
                    RequestSubTab.BODY -> BodyEditorSection(
                        draft = draft,
                        onBodyTypeChange = { type -> onUpdateDraft { it.copy(bodyType = type) } },
                        onRawBodyChange = { raw -> onUpdateDraft { it.copy(rawBody = raw) } },
                        onFormFieldsChange = { fields -> onUpdateDraft { it.copy(formFields = fields) } },
                        onFormatJson = onFormatJson,
                    )
                    RequestSubTab.AUTH -> AuthEditorSection(
                        auth = draft.auth,
                        onAuthChange = { auth -> onUpdateDraft { it.copy(auth = auth) } },
                    )
                }
            }
        }

        // Sticky Bottom Action Bar: cURL + Send ->
        Surface(
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.screenPadding, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { showCurlDialog = true },
                    modifier = Modifier
                        .weight(0.35f)
                        .minimumInteractiveComponentSize()
                        .height(Dimens.buttonHeight)
                        .testTag("curl_button"),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    border = BorderStroke(Dimens.borderWidth, MaterialTheme.colorScheme.outline),
                ) {
                    Text("cURL", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = if (state.isSending) onCancelSend else onSend,
                    modifier = Modifier
                        .weight(0.65f)
                        .minimumInteractiveComponentSize()
                        .height(Dimens.buttonHeight)
                        .testTag("send_request_button"),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isSending) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (state.isSending) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        },
                    ),
                ) {
                    if (state.isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Cancel", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Cancel request",
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text("Send", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }

    if (showCurlDialog) {
        CurlDialog(
            exportedCurl = onBuildCurl(),
            onCopyCurl = { curl ->
                clipboard.setText(AnnotatedString(curl))
                onShowMessage("Copied cURL to clipboard")
            },
            onImportCurl = onImportCurl,
            onDismiss = { showCurlDialog = false },
        )
    }

    if (showSaveDialog) {
        SaveRequestDialog(
            initialName = draft.name,
            initialCollectionId = draft.collectionId,
            collections = state.collections,
            onSave = { name, colId, colName ->
                onSaveRequest(name, colId, colName)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false },
        )
    }
}
