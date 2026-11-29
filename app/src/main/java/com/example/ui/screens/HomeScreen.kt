package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.CollectionSummary
import com.example.core.model.HistorySummary
import com.example.ui.components.BorderedSurfaceCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MethodBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.SquareIconButton
import com.example.ui.navigation.ApiWorkspaceUiState
import com.example.ui.theme.Dimens
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetricValueStyle
import com.example.ui.theme.UrlTextStyle
import com.example.ui.theme.apiColors
import java.util.Calendar

@Composable
fun HomeScreen(
    state: ApiWorkspaceUiState,
    onQuickInputChange: (String) -> Unit,
    onQuickLaunch: () -> Unit,
    onToggleLightDark: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEnvironmentTab: () -> Unit,
    onOpenHistory: (HistorySummary, Boolean) -> Unit,
    onOpenCollection: (CollectionSummary) -> Unit,
    onCreateCollection: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    var showNewCollectionDialog by remember { mutableStateOf(false) }

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Dimens.screenPadding,
            end = Dimens.screenPadding,
            top = Dimens.md,
            bottom = Dimens.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.xl),
    ) {
        // Header: Greeting + Workspace + Theme Toggle + Workspace Avatar
        item(key = "home_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Workspace",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SquareIconButton(
                        icon = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = if (isDark) "Switch to Light theme" else "Switch to Dark theme",
                        onClick = { onToggleLightDark(isDark) },
                        modifier = Modifier.testTag("theme_quick_toggle"),
                    )

                    Surface(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(Dimens.iconButton)
                            .testTag("workspace_settings_button"),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            Dimens.borderWidth,
                            MaterialTheme.colorScheme.outline,
                        ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "A",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Quick URL or cURL input bar
        item(key = "quick_input_bar") {
            BorderedSurfaceCard(shape = MaterialTheme.shapes.large) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.quickInput.isEmpty()) {
                            Text(
                                text = "Paste a URL or cURL…",
                                style = UrlTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = state.quickInput,
                            onValueChange = onQuickInputChange,
                            singleLine = true,
                            textStyle = UrlTextStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { onQuickLaunch() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_url_input"),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = onQuickLaunch,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .testTag("quick_launch_button"),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open request",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Active environment strip
        item(key = "active_env_strip") {
            val activeEnv = state.activeEnvironment
            Row(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClick = onOpenEnvironmentTab)
                    .padding(vertical = 4.dp, horizontal = 2.dp)
                    .testTag("active_env_chip"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.apiColors.status.success),
                )
                Text(
                    text = activeEnv?.name ?: "No Environment",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val count = activeEnv?.variables?.size ?: 0
                Text(
                    text = "· $count ${if (count == 1) "variable" else "variables"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Recent requests
        item(key = "recent_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "RECENT")
                val recent = remember(state.recentHistory) { state.recentHistory.take(5) }
                if (recent.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Outlined.History,
                        title = "No recent requests",
                        subtitle = "Paste any URL or cURL command above to send your first request.",
                    )
                } else {
                    BorderedSurfaceCard {
                        recent.forEachIndexed { index, item ->
                            RecentHistoryRow(
                                item = item,
                                onRowClick = { onOpenHistory(item, false) },
                                onStatusClick = { onOpenHistory(item, true) },
                            )
                            if (index < recent.lastIndex) {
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

        // Collections 2-column grid
        item(key = "collections_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "COLLECTIONS",
                    trailing = {
                        TextButton(
                            onClick = { showNewCollectionDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("new_collection_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("New", style = MaterialTheme.typography.labelLarge)
                        }
                    },
                )

                val chunked = remember(state.collections) { state.collections.chunked(2) }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    chunked.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowItems.forEach { col ->
                                CollectionGridCard(
                                    collection = col,
                                    onClick = { onOpenCollection(col) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewCollectionDialog) {
        CreateCollectionDialog(
            onCreate = { name, desc ->
                onCreateCollection(name, desc)
                showNewCollectionDialog = false
            },
            onDismiss = { showNewCollectionDialog = false },
        )
    }
}

@Composable
private fun RecentHistoryRow(
    item: HistorySummary,
    onRowClick: () -> Unit,
    onStatusClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRowClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag("recent_item_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MethodBadge(method = item.method.label)
        Spacer(Modifier.width(12.dp))
        Text(
            text = item.displayPath,
            style = UrlTextStyle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = item.statusCode.toString(),
            style = MetricValueStyle,
            color = MaterialTheme.apiColors.status.forCode(item.statusCode),
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .clickable(onClick = onStatusClick)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CollectionGridCard(
    collection: CollectionSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BorderedSurfaceCard(
        modifier = modifier.testTag("collection_card_${collection.id}"),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = collection.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${collection.requestCount} ${if (collection.requestCount == 1) "request" else "requests"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CreateCollectionDialog(
    onCreate: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("New Collection", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Collection name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("collection_name_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name, description) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_collection"),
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
