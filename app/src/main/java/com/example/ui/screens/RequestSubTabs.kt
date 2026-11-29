package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.AuthConfig
import com.example.core.model.AuthType
import com.example.core.model.BodyType
import com.example.core.model.CollectionSummary
import com.example.core.model.KeyValueEntry
import com.example.core.model.RequestDraft
import com.example.ui.components.BorderedSurfaceCard
import com.example.ui.components.CompactTextField
import com.example.ui.components.EnvVariableVisualTransformation
import com.example.ui.components.LineNumberedCodeEditor
import com.example.ui.components.SegmentedPillBar
import com.example.ui.theme.Dimens
import com.example.ui.theme.UrlTextStyle
import com.example.ui.theme.apiColors

@Composable
fun KeyValueListEditor(
    entries: List<KeyValueEntry>,
    keyPlaceholder: String,
    valuePlaceholder: String,
    addButtonLabel: String,
    onUpdateEntries: (List<KeyValueEntry>) -> Unit,
    presets: List<Pair<String, String>> = emptyList(),
    testTagPrefix: String = "kv",
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (presets.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { (presetKey, presetValue) ->
                    FilterChip(
                        selected = entries.any { it.key.equals(presetKey, true) && it.enabled },
                        onClick = {
                            val exists = entries.any { it.key.equals(presetKey, true) }
                            val updated = if (exists) {
                                entries.map {
                                    if (it.key.equals(presetKey, true)) it.copy(value = presetValue, enabled = true) else it
                                }
                            } else {
                                entries + KeyValueEntry(key = presetKey, value = presetValue, enabled = true)
                            }
                            onUpdateEntries(updated)
                        },
                        label = { Text("$presetKey: $presetValue", maxLines = 1) },
                    )
                }
            }
        }

        if (entries.isNotEmpty()) {
            BorderedSurfaceCard {
                entries.forEachIndexed { index, item ->
                    key(item.id) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                        Checkbox(
                            checked = item.enabled,
                            onCheckedChange = { checked ->
                                onUpdateEntries(entries.map { if (it.id == item.id) it.copy(enabled = checked) else it })
                            },
                        )
                        CompactTextField(
                            value = item.key,
                            onValueChange = { k ->
                                onUpdateEntries(entries.map { if (it.id == item.id) it.copy(key = k) else it })
                            },
                            placeholder = keyPlaceholder,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("${testTagPrefix}_key_$index"),
                        )
                        Spacer(Modifier.width(6.dp))
                        CompactTextField(
                            value = item.value,
                            onValueChange = { v ->
                                onUpdateEntries(entries.map { if (it.id == item.id) it.copy(value = v) else it })
                            },
                            placeholder = valuePlaceholder,
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("${testTagPrefix}_val_$index"),
                        )
                        IconButton(
                            onClick = { onUpdateEntries(entries.filterNot { it.id == item.id }) },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Remove row",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                        if (index < entries.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = { onUpdateEntries(entries + KeyValueEntry()) },
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .height(Dimens.buttonHeight)
                .testTag("${testTagPrefix}_add_button"),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(addButtonLabel, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun BodyEditorSection(
    draft: RequestDraft,
    onBodyTypeChange: (BodyType) -> Unit,
    onRawBodyChange: (String) -> Unit,
    onFormFieldsChange: (List<KeyValueEntry>) -> Unit,
    onFormatJson: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SegmentedPillBar(
                items = BodyType.entries,
                selectedItem = draft.bodyType,
                onSelect = onBodyTypeChange,
                labelProvider = { it.label },
                modifier = Modifier.weight(1f),
                testTagPrefix = "body_type",
            )
            if (draft.bodyType == BodyType.JSON) {
                Surface(
                    onClick = onFormatJson,
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .testTag("format_json_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoFixHigh,
                            contentDescription = "Format JSON",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        when (draft.bodyType) {
            BodyType.NONE -> {
                BorderedSurfaceCard {
                    Text(
                        text = if (draft.method.supportsBody) {
                            "No request body will be sent. Select JSON, Form, or Raw above."
                        } else {
                            "${draft.method.label} requests typically do not carry a body."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            BodyType.JSON, BodyType.RAW_TEXT -> {
                LineNumberedCodeEditor(
                    value = draft.rawBody,
                    onValueChange = onRawBodyChange,
                    isJson = draft.bodyType == BodyType.JSON,
                    placeholder = if (draft.bodyType == BodyType.JSON) {
                        "{\n  \"key\": \"value\"\n}"
                    } else {
                        "Enter raw request payload..."
                    },
                )
            }
            BodyType.FORM_URL_ENCODED -> {
                KeyValueListEditor(
                    entries = draft.formFields,
                    keyPlaceholder = "field",
                    valuePlaceholder = "value",
                    addButtonLabel = "+ Add form field",
                    onUpdateEntries = onFormFieldsChange,
                    testTagPrefix = "form",
                )
            }
        }
    }
}

@Composable
fun AuthEditorSection(
    auth: AuthConfig,
    onAuthChange: (AuthConfig) -> Unit,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val varHighlight = remember(primaryColor) { EnvVariableVisualTransformation(primaryColor) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SegmentedPillBar(
            items = AuthType.entries,
            selectedItem = auth.type,
            onSelect = { onAuthChange(auth.copy(type = it)) },
            labelProvider = { it.label },
            testTagPrefix = "auth_type",
        )

        BorderedSurfaceCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (auth.type) {
                    AuthType.NONE -> {
                        Text(
                            text = "No authorization header or API key will be injected.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AuthType.BEARER -> {
                        CompactTextField(
                            value = auth.bearerToken,
                            onValueChange = { onAuthChange(auth.copy(bearerToken = it)) },
                            label = "Bearer Token (supports {token})",
                            placeholder = "{token}",
                            visualTransformation = varHighlight,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_bearer_input"),
                        )
                    }
                    AuthType.BASIC -> {
                        CompactTextField(
                            value = auth.basicUsername,
                            onValueChange = { onAuthChange(auth.copy(basicUsername = it)) },
                            label = "Username",
                            placeholder = "username",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        CompactTextField(
                            value = auth.basicPassword,
                            onValueChange = { onAuthChange(auth.copy(basicPassword = it)) },
                            label = "Password",
                            placeholder = "password",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    AuthType.API_KEY -> {
                        CompactTextField(
                            value = auth.apiKeyName,
                            onValueChange = { onAuthChange(auth.copy(apiKeyName = it)) },
                            label = "Key Name",
                            placeholder = "X-API-Key",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        CompactTextField(
                            value = auth.apiKeyValue,
                            onValueChange = { onAuthChange(auth.copy(apiKeyValue = it)) },
                            label = "Value (supports {api_key})",
                            placeholder = "{api_key}",
                            visualTransformation = varHighlight,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (auth.apiKeyInHeader) "Send in Header" else "Send as Query Param",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Switch(
                                checked = auth.apiKeyInHeader,
                                onCheckedChange = { onAuthChange(auth.copy(apiKeyInHeader = it)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CurlDialog(
    exportedCurl: String,
    onCopyCurl: (String) -> Unit,
    onImportCurl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var curlText by remember(exportedCurl) { mutableStateOf(exportedCurl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("cURL Import / Export", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Copy the generated cURL or paste any cURL command to load it into the builder.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = curlText,
                    onValueChange = { curlText = it },
                    textStyle = UrlTextStyle,
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("curl_dialog_input"),
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        onCopyCurl(curlText)
                        onDismiss()
                    },
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
                TextButton(
                    onClick = {
                        onImportCurl(curlText)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("curl_import_confirm"),
                ) {
                    Text("Import")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
fun SaveRequestDialog(
    initialName: String,
    initialCollectionId: Long?,
    collections: List<CollectionSummary>,
    onSave: (String, Long, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedId by remember(collections) {
        mutableStateOf(initialCollectionId ?: collections.firstOrNull()?.id ?: 0L)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Save Request", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Request name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_request_name_input"),
                )
                Text(
                    text = "COLLECTION",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                collections.forEach { col ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedId == col.id,
                            onClick = { selectedId = col.id },
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = col.name,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            val chosen = collections.firstOrNull { it.id == selectedId }
            TextButton(
                onClick = {
                    if (chosen != null) onSave(name, chosen.id, chosen.name)
                },
                enabled = chosen != null && name.isNotBlank(),
                modifier = Modifier.testTag("confirm_save_request"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
