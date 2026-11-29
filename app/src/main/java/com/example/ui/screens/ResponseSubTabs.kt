package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Http
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.core.model.AssertionKind
import com.example.core.model.AssertionResult
import com.example.core.model.ExecutionResult
import com.example.core.model.KeyValueEntry
import com.example.core.model.ResponseAssertion
import com.example.ui.components.BorderedSurfaceCard
import com.example.ui.components.CompactTextField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LineNumberedCodeViewer
import com.example.ui.theme.UrlTextStyle
import com.example.ui.theme.apiColors

@Composable
fun ResponseBodySection(
    result: ExecutionResult,
    showRaw: Boolean,
    wrapLines: Boolean,
    showSearch: Boolean,
    searchQuery: String,
    onToggleRaw: (Boolean) -> Unit,
    onToggleWrap: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
) {
    val bodyText = remember(result, showRaw) {
        (if (showRaw) result.rawBody else result.prettyBody).ifEmpty { "(Empty response body)" }
    }
    val matchCount by produceState(initialValue = 0, bodyText, searchQuery, showSearch) {
        value = if (!showSearch || searchQuery.isBlank()) {
            0
        } else {
            withContext(Dispatchers.Default) {
                var count = 0
                var idx = bodyText.indexOf(searchQuery, ignoreCase = true)
                while (idx >= 0) {
                    count++
                    idx = bodyText.indexOf(searchQuery, idx + searchQuery.length, ignoreCase = true)
                }
                count
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = !showRaw,
                onClick = { onToggleRaw(false) },
                label = { Text("Pretty") },
            )
            FilterChip(
                selected = showRaw,
                onClick = { onToggleRaw(true) },
                label = { Text("Raw") },
            )
            FilterChip(
                selected = wrapLines,
                onClick = onToggleWrap,
                label = { Text("Wrap") },
            )
            FilterChip(
                selected = showSearch,
                onClick = onToggleSearch,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Search body",
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = { Text("Find") },
                modifier = Modifier.testTag("toggle_response_search"),
            )
        }

        AnimatedVisibility(visible = showSearch) {
            CompactTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = "Search in response body…",
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("response_search_input"),
                trailingContent = if (searchQuery.isNotEmpty()) {
                    {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "$matchCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                } else {
                    null
                },
            )
        }

        LineNumberedCodeViewer(
            code = bodyText,
            isJson = result.isJson && !showRaw,
            wrapLines = wrapLines,
            searchQuery = if (showSearch) searchQuery else "",
        )
    }
}

@Composable
fun ResponseHeadersSection(
    headers: List<KeyValueEntry>,
    onCopyHeader: (KeyValueEntry) -> Unit,
) {
    if (headers.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Outlined.Http,
            title = "No response headers",
            subtitle = "The server did not return headers.",
        )
    } else {
        BorderedSurfaceCard {
            headers.forEachIndexed { index, h ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCopyHeader(h) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = h.key,
                        style = UrlTextStyle,
                        color = MaterialTheme.apiColors.syntax.key,
                    )
                    Spacer(Modifier.size(2.dp))
                    Text(
                        text = h.value,
                        style = UrlTextStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (index < headers.lastIndex) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun ResponseTestsSection(
    assertions: List<AssertionResult>,
    onShowAddDialog: () -> Unit,
    onRemoveAssertion: (String) -> Unit,
) {
    val passedCount = remember(assertions) { assertions.count { it.passed } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$passedCount / ${assertions.size} assertions passed",
                style = MaterialTheme.typography.titleMedium,
                color = if (passedCount == assertions.size) {
                    MaterialTheme.apiColors.status.success
                } else {
                    MaterialTheme.apiColors.status.warning
                },
            )
            TextButton(onClick = onShowAddDialog) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add test")
            }
        }

        BorderedSurfaceCard {
            assertions.forEachIndexed { index, item ->
                key(item.id) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                    Icon(
                        imageVector = if (item.passed) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = if (item.passed) "Passed" else "Failed",
                        tint = if (item.passed) {
                            MaterialTheme.apiColors.status.success
                        } else {
                            MaterialTheme.apiColors.status.error
                        },
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onRemoveAssertion(item.id) }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Remove assertion",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                    if (index < assertions.lastIndex) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddAssertionDialog(
    onAdd: (ResponseAssertion) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedKind by remember { mutableStateOf(AssertionKind.JSON_KEY_EXISTS) }
    var expected by remember { mutableStateOf("id") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Add Response Test", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AssertionKind.entries.forEach { kind ->
                    Surface(
                        onClick = { selectedKind = kind },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selectedKind == kind) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = kind.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selectedKind == kind) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
                if (selectedKind != AssertionKind.STATUS_2XX && selectedKind != AssertionKind.VALID_JSON) {
                    OutlinedTextField(
                        value = expected,
                        onValueChange = { expected = it },
                        label = { Text("Expected value") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(ResponseAssertion(kind = selectedKind, expected = expected)) },
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
