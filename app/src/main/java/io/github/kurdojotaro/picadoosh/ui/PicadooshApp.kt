package io.github.kurdojotaro.picadoosh.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.kurdojotaro.picadoosh.AppNavigation
import io.github.kurdojotaro.picadoosh.AppNavigationState
import io.github.kurdojotaro.picadoosh.CategoryUiState
import io.github.kurdojotaro.picadoosh.CategoryPresentation
import io.github.kurdojotaro.picadoosh.CatalogJump
import io.github.kurdojotaro.picadoosh.GalleryPresentation
import io.github.kurdojotaro.picadoosh.LocalAiSearchUiState
import io.github.kurdojotaro.picadoosh.MediaThumbnailLoader
import io.github.kurdojotaro.picadoosh.R
import io.github.kurdojotaro.picadoosh.core.contracts.AppDestination
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionChange
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId

@Composable
fun PicadooshApp(
    initialDestination: AppDestination,
    permission: MediaPermissionSnapshot,
    permissionChange: MediaPermissionChange,
    catalogResult: MediaCatalogResult?,
    catalogLoading: Boolean,
    catalogLoadingMore: Boolean = false,
    catalogPageFailed: Boolean = false,
    catalogSort: MediaCatalogSort,
    catalogFilter: MediaCatalogFilter,
    catalogJump: CatalogJump,
    catalogJumpSequence: Long,
    selectedItem: MediaCatalogItem?,
    thumbnailLoader: MediaThumbnailLoader,
    catalogLimit: Int,
    onRequestPermission: () -> Unit,
    onRefreshCatalog: () -> Unit,
    onLoadNextCatalogPage: () -> Unit = {},
    onLoadPreviousCatalogPage: () -> Unit = {},
    onCatalogQueryChange: (MediaCatalogSort, MediaCatalogFilter) -> Unit,
    onJumpToCatalogStart: () -> Unit,
    onJumpToCatalogEnd: () -> Unit,
    onSelectItem: (MediaCatalogItem) -> Unit,
    onCloseViewer: () -> Unit,
    localAiState: LocalAiSearchUiState,
    onVerifyLocalAiModel: () -> Unit,
    onStartLocalAiIndex: () -> Unit,
    onPauseLocalAiIndex: () -> Unit,
    onResumeLocalAiIndex: () -> Unit,
    onCancelLocalAiWork: () -> Unit,
    onClearLocalAiResults: () -> Unit,
    onLocalAiSearch: (String) -> Unit,
    categoryState: CategoryUiState,
    onCreateCategory: (String, MediaCatalogItem) -> Unit,
    onAcceptCategorySuggestion: (UserCategoryId, MediaCatalogItem) -> Unit,
    onRejectCategorySuggestion: (UserCategoryId, MediaCatalogItem) -> Unit,
    onAcceptSelectedCategorySuggestions: (UserCategoryId, List<MediaCatalogItem>) -> Unit,
    onRejectSelectedCategorySuggestions: (UserCategoryId, List<MediaCatalogItem>) -> Unit,
) {
    var navigationState by rememberSaveable(stateSaver = AppNavigationStateSaver) {
        mutableStateOf(
            AppNavigationState(
                current = initialDestination,
                returnDestination = initialDestination,
            ),
        )
    }
    val stateHolder = rememberSaveableStateHolder()
    val routeSelectedItem = when (navigationState.current) {
        AppDestination.GALLERY,
        AppDestination.SMART,
        -> GalleryPresentation.retainSelection(selectedItem, permission, catalogResult)
        AppDestination.CATEGORIES ->
            CategoryPresentation.retainSelection(selectedItem, permission, categoryState)
        AppDestination.PEOPLE,
        AppDestination.SETTINGS,
        -> null
    }
    val viewerOpen = routeSelectedItem != null

    BackHandler(enabled = !viewerOpen && navigationState.current != AppDestination.GALLERY) {
        navigationState = AppNavigation.back(navigationState)
    }

    Scaffold(
        bottomBar = {
            if (!viewerOpen && navigationState.current != AppDestination.SETTINGS) {
                MainNavigationBar(
                    current = navigationState.current,
                    onSelect = { destination ->
                        navigationState = AppNavigation.selectTopLevel(
                            navigationState,
                            destination,
                        )
                    },
                )
            }
        },
    ) { contentPadding ->
        stateHolder.SaveableStateProvider(navigationState.current.name) {
            when (navigationState.current) {
                AppDestination.GALLERY,
                AppDestination.SMART,
                -> GalleryScreen(
                    permission = permission,
                    permissionChange = permissionChange,
                    catalogResult = catalogResult,
                    catalogLoading = catalogLoading,
                    catalogLoadingMore = catalogLoadingMore,
                    catalogPageFailed = catalogPageFailed,
                    catalogSort = catalogSort,
                    catalogFilter = catalogFilter,
                    catalogJump = catalogJump,
                    catalogJumpSequence = catalogJumpSequence,
                    selectedItem = routeSelectedItem,
                    thumbnailLoader = thumbnailLoader,
                    onRequestPermission = onRequestPermission,
                    onRefreshCatalog = onRefreshCatalog,
                    onLoadNextCatalogPage = onLoadNextCatalogPage,
                    onLoadPreviousCatalogPage = onLoadPreviousCatalogPage,
                    onCatalogQueryChange = onCatalogQueryChange,
                    onJumpToCatalogStart = onJumpToCatalogStart,
                    onJumpToCatalogEnd = onJumpToCatalogEnd,
                    onSelectItem = onSelectItem,
                    onCloseViewer = onCloseViewer,
                    localAiState = localAiState,
                    onVerifyLocalAiModel = onVerifyLocalAiModel,
                    onStartLocalAiIndex = onStartLocalAiIndex,
                    onPauseLocalAiIndex = onPauseLocalAiIndex,
                    onResumeLocalAiIndex = onResumeLocalAiIndex,
                    onCancelLocalAiWork = onCancelLocalAiWork,
                    onClearLocalAiResults = onClearLocalAiResults,
                    onLocalAiSearch = onLocalAiSearch,
                    experience = if (navigationState.current == AppDestination.SMART) {
                        GalleryExperience.LOCAL_AI
                    } else {
                        GalleryExperience.GALLERY
                    },
                    onOpenLocalAi = {
                        navigationState = AppNavigation.selectTopLevel(
                            navigationState,
                            AppDestination.SMART,
                        )
                    },
                    onExitLocalAi = {
                        navigationState = AppNavigation.selectTopLevel(
                            navigationState,
                            AppDestination.GALLERY,
                        )
                    },
                    onOpenSettings = {
                        navigationState = AppNavigation.openSettings(navigationState)
                    },
                    catalogLimit = catalogLimit,
                    modifier = Modifier.padding(contentPadding),
                )

                AppDestination.CATEGORIES -> CategoriesScreen(
                    state = categoryState,
                    localAiModelStatus = localAiState.modelStatus,
                    selectedItem = routeSelectedItem,
                    thumbnailLoader = thumbnailLoader,
                    onRefreshCatalog = onRefreshCatalog,
                    onLoadNextCatalogPage = onLoadNextCatalogPage,
                    onSelectItem = onSelectItem,
                    onCloseViewer = onCloseViewer,
                    onCreateCategory = onCreateCategory,
                    onAcceptSuggestion = onAcceptCategorySuggestion,
                    onRejectSuggestion = onRejectCategorySuggestion,
                    onAcceptSelectedSuggestions = onAcceptSelectedCategorySuggestions,
                    onRejectSelectedSuggestions = onRejectSelectedCategorySuggestions,
                    onOpenLocalAi = {
                        navigationState = AppNavigation.selectTopLevel(
                            navigationState,
                            AppDestination.SMART,
                        )
                    },
                    modifier = Modifier.padding(contentPadding),
                )

                AppDestination.PEOPLE -> DeferredFeatureScreen(
                    title = stringResource(R.string.navigation_people),
                    message = stringResource(R.string.people_route_description),
                    onOpenSearch = {
                        navigationState = AppNavigation.selectTopLevel(
                            navigationState,
                            AppDestination.SMART,
                        )
                    },
                    onOpenSettings = {
                        navigationState = AppNavigation.openSettings(navigationState)
                    },
                    modifier = Modifier.padding(contentPadding),
                )

                AppDestination.SETTINGS -> SettingsRouteScreen(
                    onBack = { navigationState = AppNavigation.back(navigationState) },
                    onOpenSearch = {
                        navigationState = AppNavigation.selectTopLevel(
                            navigationState,
                            AppDestination.SMART,
                        )
                    },
                    modifier = Modifier.padding(contentPadding),
                )
            }
        }
    }
}

@Composable
private fun MainNavigationBar(
    current: AppDestination,
    onSelect: (AppDestination) -> Unit,
) {
    NavigationBar {
        AppNavigation.topLevelDestinations.forEach { destination ->
            NavigationBarItem(
                selected = current == destination,
                onClick = { onSelect(destination) },
                icon = { Text(destination.shortLabel()) },
                label = { Text(destination.label()) },
            )
        }
    }
}

@Composable
private fun DeferredFeatureScreen(
    title: String,
    message: String,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            TextButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.navigation_settings))
            }
        }
        Text(message, style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(R.string.route_no_synthetic_results),
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onOpenSearch) {
            Text(stringResource(R.string.open_local_search))
        }
    }
}

@Composable
private fun SettingsRouteScreen(
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.gallery_back)) }
            Text(
                stringResource(R.string.navigation_settings),
                style = MaterialTheme.typography.headlineMedium,
            )
        }
        Text(
            stringResource(R.string.settings_route_description),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            stringResource(R.string.settings_deferred_description),
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onOpenSearch) {
            Text(stringResource(R.string.open_local_search))
        }
    }
}

@Composable
private fun AppDestination.label(): String = stringResource(
    when (this) {
        AppDestination.GALLERY -> R.string.navigation_gallery
        AppDestination.SMART -> R.string.navigation_smart
        AppDestination.CATEGORIES -> R.string.navigation_categories
        AppDestination.PEOPLE -> R.string.navigation_people
        AppDestination.SETTINGS -> R.string.navigation_settings
    },
)

private fun AppDestination.shortLabel(): String = when (this) {
    AppDestination.GALLERY -> "G"
    AppDestination.SMART -> "A"
    AppDestination.CATEGORIES -> "K"
    AppDestination.PEOPLE -> "P"
    AppDestination.SETTINGS -> "A"
}

private val AppNavigationStateSaver = listSaver<AppNavigationState, String>(
    save = { state -> listOf(state.current.name, state.returnDestination.name) },
    restore = { values ->
        val current = AppDestination.entries.firstOrNull { it.name == values.getOrNull(0) }
            ?: AppDestination.GALLERY
        val parent = AppDestination.entries.firstOrNull { it.name == values.getOrNull(1) }
            ?: AppDestination.GALLERY
        AppNavigationState(current = current, returnDestination = parent)
    },
)
