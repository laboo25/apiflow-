package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.EnvVariableModel
import com.example.ui.components.BorderedSurfaceCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentedPillBar
import com.example.ui.components.SquareIconButton
import com.example.ui.navigation.ApiWorkspaceUiState
import com.example.ui.theme.Dimens
import com.example.ui.theme.UrlTextStyle

@Composable
fun EnvironmentsScreen(
    state: ApiWorkspaceUiState,
    onSelectEnvTab: (Long) -> Unit,
    onActivateEnv: (Long) -> Unit,
    onCreateEnv: (String) -> Unit,
    onDeleteEnv: (Long) -> Unit,
    onUpsertVariable: (Long?, Long, String, String, Boolean) -> Unit,
    onDeleteVariable: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedEnv = state.selectedEnvForEditing
    val activeEnvId = state.activeEnvironmentId
    val revealedVarIds = remember { mutableStateMapOf<Long, Boolean>() }
    var showNewEnvDialog by remember { mutableStateOf(false) }
    var editingVariable by remember { mutableStateOf<EnvVariableModel?>(null) }
    var showAddVarDialog by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(Dimens.xl),
        ) {
            // Header: Environments + "+"
            item(key = "env_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Environments",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (selectedEnv != null && state.environments.size > 1) {
                            SquareIconButton(
                                icon = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete environment",
                                onClick = { onDeleteEnv(selectedEnv.id) },
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                        SquareIconButton(
                            icon = Icons.Outlined.Add,
                            contentDescription = "New environment",
                            onClick = { showNewEnvDialog = true },
                            modifier = Modifier.testTag("add_env_button"),
                        )
                    }
                }
            }

            // Segmented Environment Selector (Production / Staging / Local ...)
            if (selectedEnv != null) {
                item(key = "env_selector") {
                    SegmentedPillBar(
                        items = state.environments,
                        selectedItem = selectedEnv,
                        onSelect = { onSelectEnvTab(it.id) },
                        labelProvider = { it.name },
                        scrollable = state.environments.size > 3,
                        testTagPrefix = "env_tab",
                    )
                }

                // Variables List Card
                item(key = "env_variables_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeader(title = "VARIABLES")
                        val vars = selectedEnv.variables
                        if (vars.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Outlined.Layers,
                                title = "No variables in ${selectedEnv.name}",
                                subtitle = "Add {base_url}, {token}, or {timeout} to reuse across requests.",
                            )
                        } else {
                            BorderedSurfaceCard {
                                vars.forEachIndexed { index, variable ->
                                    key(variable.id) {
                                        val isRevealed = revealedVarIds[variable.id] ?: !variable.isSecret
                                        EnvironmentVariableRow(
                                            variable = variable,
                                            isRevealed = isRevealed,
                                            onToggleReveal = {
                                                revealedVarIds[variable.id] = !isRevealed
                                            },
                                            onClick = { editingVariable = variable },
                                        )
                                        if (index < vars.lastIndex) {
                                            HorizontalDivider(
                                                thickness = 1.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // "+ Add variable" outlined button
                        OutlinedButton(
                            onClick = { showAddVarDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .height(Dimens.buttonHeight)
                                .testTag("add_variable_button"),
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                            border = BorderStroke(Dimens.borderWidth, MaterialTheme.colorScheme.outline),
                        ) {
                            Text(
                                text = "+ Add variable",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // Bottom CTA: "Use Production" / "Active: Production"
        if (selectedEnv != null) {
            val isAlreadyActive = selectedEnv.id == activeEnvId
            Button(
                onClick = { onActivateEnv(selectedEnv.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.screenPadding, vertical = 8.dp)
                    .minimumInteractiveComponentSize()
                    .height(Dimens.buttonHeight)
                    .testTag("use_environment_button"),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isAlreadyActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    contentColor = if (isAlreadyActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    },
                ),
            ) {
                if (isAlreadyActive) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Active: ${selectedEnv.name}", style = MaterialTheme.typography.labelLarge)
                } else {
                    Text("Use ${selectedEnv.name}", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showNewEnvDialog) {
        CreateEnvironmentDialog(
            onCreate = { name ->
                onCreateEnv(name)
                showNewEnvDialog = false
            },
            onDismiss = { showNewEnvDialog = false },
        )
    }

    if (showAddVarDialog && selectedEnv != null) {
        EditVariableDialog(
            existing = null,
            onSave = { key, value, isSecret ->
                onUpsertVariable(null, selectedEnv.id, key, value, isSecret)
                showAddVarDialog = false
            },
            onDelete = null,
            onDismiss = { showAddVarDialog = false },
        )
    }

    editingVariable?.let { target ->
        EditVariableDialog(
            existing = target,
            onSave = { key, value, isSecret ->
                onUpsertVariable(target.id, target.environmentId, key, value, isSecret)
                editingVariable = null
            },
            onDelete = {
                onDeleteVariable(target.id)
                editingVariable = null
            },
            onDismiss = { editingVariable = null },
        )
    }
}

@Composable
private fun EnvironmentVariableRow(
    variable: EnvVariableModel,
    isRevealed: Boolean,
    onToggleReveal: () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag("env_var_${variable.key}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = variable.key,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (isRevealed) variable.value else "••••••••••••",
                style = UrlTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        SquareIconButton(
            icon = if (isRevealed) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
            contentDescription = if (isRevealed) "Hide variable value" else "Reveal variable value",
            onClick = onToggleReveal,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
}

@Composable
private fun CreateEnvironmentDialog(
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("New Environment", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Environment name (e.g., QA)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_env_name_input"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_new_env"),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun EditVariableDialog(
    existing: EnvVariableModel?,
    onSave: (String, String, Boolean) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var key by remember { mutableStateOf(existing?.key.orEmpty()) }
    var value by remember { mutableStateOf(existing?.value.orEmpty()) }
    var isSecret by remember { mutableStateOf(existing?.isSecret ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = {
            Text(
                text = if (existing == null) "Add Variable" else "Edit Variable",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("Key (e.g., base_url)") },
                    textStyle = UrlTextStyle,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("var_key_input"),
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("Value") },
                    textStyle = UrlTextStyle,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("var_value_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Mask as secret", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isSecret, onCheckedChange = { isSecret = it })
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(
                    onClick = { onSave(key, value, isSecret) },
                    enabled = key.isNotBlank(),
                    modifier = Modifier.testTag("confirm_save_var"),
                ) {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
