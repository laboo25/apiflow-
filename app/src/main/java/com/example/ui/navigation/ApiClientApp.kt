package com.example.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.model.AppScreen
import com.example.core.model.MainTab
import com.example.ui.components.WorkspaceSettingsDialog
import com.example.ui.screens.CollectionDetailScreen
import com.example.ui.screens.EnvironmentsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RequestScreen
import com.example.ui.screens.ResponseScreen
import com.example.ui.theme.Dimens

private data class NavItem(
    val tab: MainTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@Composable
fun ApiClientApp(
    state: ApiWorkspaceUiState,
    viewModel: AppStateViewModel,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showSettingsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val navItems = remember {
        listOf(
            NavItem(MainTab.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
            NavItem(MainTab.REQUEST, "Request", Icons.AutoMirrored.Filled.Send, Icons.AutoMirrored.Outlined.Send),
            NavItem(MainTab.RESPONSE, "Response", Icons.Filled.Description, Icons.Outlined.Description),
            NavItem(MainTab.ENVS, "Envs", Icons.Filled.Layers, Icons.Outlined.Layers),
        )
    }

    val selectedTab = when (val s = state.currentScreen) {
        is AppScreen.Tab -> s.tab
        is AppScreen.CollectionDetail -> MainTab.HOME
    }

    val indicatorColor = MaterialTheme.colorScheme.secondaryContainer

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
            ),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    CompactBottomNavBar(
                        items = navItems,
                        selectedTab = selectedTab,
                        indicatorColor = indicatorColor,
                        onSelectTab = viewModel::selectTab,
                    )
                }
            },
        ) { innerPadding ->
            val railPaddingModifier = if (useRail) Modifier.navigationBarsPadding() else Modifier
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .then(railPaddingModifier)
                    .imePadding(),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        navItems.forEach { item ->
                            val selected = item.tab == selectedTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                modifier = Modifier.testTag("rail_${item.tab.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = indicatorColor,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val contentModifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()

                    when (val screen = state.currentScreen) {
                        is AppScreen.CollectionDetail -> {
                            val collection = remember(state.collections, screen.collectionId) {
                                state.collections.firstOrNull { it.id == screen.collectionId }
                            }
                            val requests = remember(state.savedRequests, screen.collectionId) {
                                state.savedRequests.filter { it.collectionId == screen.collectionId }
                            }
                            CollectionDetailScreen(
                                collection = collection,
                                requests = requests,
                                onBack = { viewModel.navigateBackToHome() },
                                onOpenRequest = { item, autoSend -> viewModel.openSavedRequest(item, autoSend) },
                                onNewRequestInCollection = { colId, colName ->
                                    viewModel.openNewRequest(colId, colName)
                                },
                                onDeleteRequest = { id -> viewModel.deleteSavedRequest(id) },
                                onDeleteCollection = { id -> viewModel.deleteCollection(id) },
                                modifier = contentModifier,
                            )
                        }

                        is AppScreen.Tab -> when (screen.tab) {
                            MainTab.HOME -> HomeScreen(
                                state = state,
                                onQuickInputChange = viewModel::updateQuickInput,
                                onQuickLaunch = viewModel::launchFromQuickInput,
                                onToggleLightDark = viewModel::toggleLightDark,
                                onOpenSettings = { showSettingsDialog = true },
                                onOpenEnvironmentTab = { viewModel.selectTab(MainTab.ENVS) },
                                onOpenHistory = viewModel::openHistoryItem,
                                onOpenCollection = { col -> viewModel.openCollection(col.id) },
                                onCreateCollection = viewModel::createCollection,
                                modifier = contentModifier,
                            )

                            MainTab.REQUEST -> RequestScreen(
                                state = state,
                                onBack = { viewModel.selectTab(MainTab.HOME) },
                                onNewRequest = { viewModel.openNewRequest() },
                                onUpdateDraft = viewModel::updateDraft,
                                onFormatJson = viewModel::formatJsonBody,
                                onSend = viewModel::sendRequest,
                                onCancelSend = viewModel::cancelRequest,
                                onSaveRequest = viewModel::saveCurrentRequest,
                                onBuildCurl = viewModel::buildCurlForCurrentDraft,
                                onImportCurl = { curl -> viewModel.importCurlIntoDraft(curl) },
                                onShowMessage = viewModel::showMessage,
                                modifier = contentModifier,
                            )

                            MainTab.RESPONSE -> ResponseScreen(
                                state = state,
                                onBackToRequest = { viewModel.selectTab(MainTab.REQUEST) },
                                onSaveRequest = viewModel::saveCurrentRequest,
                                onAddAssertion = viewModel::addAssertion,
                                onRemoveAssertion = viewModel::removeAssertion,
                                onShowMessage = viewModel::showMessage,
                                modifier = contentModifier,
                            )

                            MainTab.ENVS -> EnvironmentsScreen(
                                state = state,
                                onSelectEnvTab = viewModel::selectEnvTab,
                                onActivateEnv = viewModel::activateEnvironment,
                                onCreateEnv = viewModel::createEnvironment,
                                onDeleteEnv = viewModel::deleteEnvironment,
                                onUpsertVariable = viewModel::upsertVariable,
                                onDeleteVariable = viewModel::deleteVariable,
                                modifier = contentModifier,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettingsDialog) {
        WorkspaceSettingsDialog(
            currentTheme = state.themeMode,
            versionName = BuildConfig.VERSION_NAME,
            onSelectTheme = viewModel::setThemeMode,
            onClearHistory = viewModel::clearHistory,
            onDismiss = { showSettingsDialog = false },
        )
    }
}

@Composable
private fun CompactBottomNavBar(
    items: List<NavItem>,
    selectedTab: MainTab,
    indicatorColor: Color,
    onSelectTab: (MainTab) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(Dimens.bottomBarHeight)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    val selected = item.tab == selectedTab
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) indicatorColor else Color.Transparent,
                        label = "bottom_nav_pill",
                    )
                    val contentColor = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pillColor)
                            .clickable { onSelectTab(item.tab) }
                            .testTag("nav_${item.tab.route}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = contentColor,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = contentColor,
                            )
                        }
                    }
                }
            }
        }
    }
}
