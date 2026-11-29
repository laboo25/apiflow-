package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Http
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.ResponseAssertion
import com.example.core.network.JsonSyntaxUtils
import com.example.core.network.VariableResolver
import com.example.ui.components.BorderedSurfaceCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SegmentedPillBar
import com.example.ui.components.SquareIconButton
import com.example.ui.navigation.ApiWorkspaceUiState
import com.example.ui.theme.Dimens
import com.example.ui.theme.MetricValueStyle
import com.example.ui.theme.StatusCodeStyle
import com.example.ui.theme.UrlTextStyle
import com.example.ui.theme.apiColors

private enum class ResponseSubTab(val label: String) {
    BODY("Body"),
    HEADERS("Headers"),
    TESTS("Tests"),
}

@Composable
fun ResponseScreen(
    state: ApiWorkspaceUiState,
    onBackToRequest: () -> Unit,
    onSaveRequest: (String, Long, String) -> Unit,
    onAddAssertion: (ResponseAssertion) -> Unit,
    onRemoveAssertion: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBackToRequest)

    val result = state.executionResult
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(ResponseSubTab.BODY) }
    var showRaw by remember { mutableStateOf(false) }
    var wrapLines by remember { mutableStateOf(true) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showAddTestDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = Dimens.screenPadding,
                end = Dimens.screenPadding,
                top = Dimens.md,
                bottom = Dimens.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "response_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SquareIconButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Back to request",
                        onClick = onBackToRequest,
                        modifier = Modifier.testTag("response_back_button"),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Response",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val methodLabel = result?.resolvedMethod?.label ?: state.requestDraft.method.label
                        val pathLabel = VariableResolver.extractDisplayPath(
                            result?.resolvedUrl?.ifBlank { state.requestDraft.url } ?: state.requestDraft.url,
                        )
                        Text(
                            text = "$methodLabel $pathLabel",
                            style = UrlTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (result == null) {
                item(key = "response_empty") {
                    EmptyStateCard(
                        icon = Icons.Outlined.Http,
                        title = "No response yet",
                        subtitle = "Send a request to inspect status code, latency, headers, JSON payload, and test results.",
                    )
                }
                item(key = "response_empty_cta") {
                    Button(
                        onClick = onBackToRequest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Dimens.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text("Open Request Builder")
                    }
                }
            } else {
                item(key = "response_status_hero") {
                    val statusColor = MaterialTheme.apiColors.status.forCode(result.statusCode)
                    BorderedSurfaceCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = if (result.isError) "ERR" else result.statusCode.toString(),
                                    style = StatusCodeStyle,
                                    color = if (result.isError) MaterialTheme.colorScheme.error else statusColor,
                                    modifier = Modifier.testTag("response_status_code"),
                                )
                                Text(
                                    text = result.statusMessage,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                            if (result.errorMessage != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = result.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }

                item(key = "response_metrics") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricCard(
                            label = "Time",
                            value = "${result.durationMs} ms",
                            modifier = Modifier.weight(1f),
                        )
                        MetricCard(
                            label = "Size",
                            value = JsonSyntaxUtils.formatSize(result.sizeBytes),
                            modifier = Modifier.weight(1f),
                        )
                        MetricCard(
                            label = "Type",
                            value = result.contentTypeLabel,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item(key = "response_tabs") {
                    SegmentedPillBar(
                        items = ResponseSubTab.entries,
                        selectedItem = activeTab,
                        onSelect = { activeTab = it },
                        labelProvider = { it.label },
                        testTagPrefix = "response_tab",
                    )
                }

                item(key = "response_tab_content") {
                    when (activeTab) {
                        ResponseSubTab.BODY -> ResponseBodySection(
                            result = result,
                            showRaw = showRaw,
                            wrapLines = wrapLines,
                            showSearch = showSearch,
                            searchQuery = searchQuery,
                            onToggleRaw = { showRaw = it },
                            onToggleWrap = { wrapLines = !wrapLines },
                            onToggleSearch = { showSearch = !showSearch },
                            onSearchQueryChange = { searchQuery = it },
                        )
                        ResponseSubTab.HEADERS -> ResponseHeadersSection(
                            headers = result.headers,
                            onCopyHeader = { h ->
                                clipboard.setText(AnnotatedString("${h.key}: ${h.value}"))
                                onShowMessage("Copied header ${h.key}")
                            },
                        )
                        ResponseSubTab.TESTS -> ResponseTestsSection(
                            assertions = result.assertionResults,
                            onShowAddDialog = { showAddTestDialog = true },
                            onRemoveAssertion = onRemoveAssertion,
                        )
                    }
                }
            }
        }

        if (result != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.screenPadding, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(result.prettyBody))
                        onShowMessage("Response copied to clipboard")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(Dimens.buttonHeight)
                        .testTag("copy_response_button"),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    border = BorderStroke(Dimens.borderWidth, MaterialTheme.colorScheme.outline),
                ) {
                    Text("Copy", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = { showSaveDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(Dimens.buttonHeight)
                        .testTag("save_from_response_button"),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    border = BorderStroke(Dimens.borderWidth, MaterialTheme.colorScheme.outline),
                ) {
                    Text("Save", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = {
                        val shareText = buildString {
                            appendLine("${result.resolvedMethod.label} ${result.resolvedUrl}")
                            appendLine("Status: ${result.statusCode} ${result.statusMessage} (${result.durationMs} ms)")
                            appendLine()
                            append(result.prettyBody)
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "API Response ${result.statusCode}")
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share API Response"))
                    },
                    modifier = Modifier
                        .weight(1.1f)
                        .minimumInteractiveComponentSize()
                        .height(Dimens.buttonHeight)
                        .testTag("share_response_button"),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text("Share", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveRequestDialog(
            initialName = state.requestDraft.name,
            initialCollectionId = state.requestDraft.collectionId,
            collections = state.collections,
            onSave = { name, colId, colName ->
                onSaveRequest(name, colId, colName)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false },
        )
    }

    if (showAddTestDialog) {
        AddAssertionDialog(
            onAdd = { assertion ->
                onAddAssertion(assertion)
                showAddTestDialog = false
            },
            onDismiss = { showAddTestDialog = false },
        )
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    BorderedSurfaceCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MetricValueStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
