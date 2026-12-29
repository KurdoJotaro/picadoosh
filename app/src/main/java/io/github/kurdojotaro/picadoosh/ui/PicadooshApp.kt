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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.text.DateFormat
import java.util.Date
import androidx.compose.ui.unit.dp
import io.github.kurdojotaro.picadoosh.AppNavigation
import io.github.kurdojotaro.picadoosh.AppNavigationState
import io.github.kurdojotaro.picadoosh.AppStatusSnapshot
import io.github.kurdojotaro.picadoosh.CategoryUiState
import io.github.kurdojotaro.picadoosh.BackupFailure
import io.github.kurdojotaro.picadoosh.BackupPhase
import io.github.kurdojotaro.picadoosh.BackupUiState
import io.github.kurdojotaro.picadoosh.AutomaticBackupSetupPhase
import io.github.kurdojotaro.picadoosh.AutomaticBackupUiState
import io.github.kurdojotaro.picadoosh.CategoryPresentation
import io.github.kurdojotaro.picadoosh.DiagnosticEvent
import io.github.kurdojotaro.picadoosh.CatalogJump
import io.github.kurdojotaro.picadoosh.GalleryPresentation
import io.github.kurdojotaro.picadoosh.LocalAiSearchUiState
import io.github.kurdojotaro.picadoosh.GalleryFilterCriteria
import io.github.kurdojotaro.picadoosh.GalleryFilterUiState
import io.github.kurdojotaro.picadoosh.AiScanScope
import io.github.kurdojotaro.picadoosh.AiScanScopeUiState
import io.github.kurdojotaro.picadoosh.MediaThumbnailLoader
import io.github.kurdojotaro.picadoosh.PicadooshWidgetKind
import io.github.kurdojotaro.picadoosh.R
import io.github.kurdojotaro.picadoosh.core.contracts.AppDestination
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupRunState
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionChange
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId
import io.github.kurdojotaro.picadoosh.PhotoCategoryEditor
import io.github.kurdojotaro.picadoosh.LocalAiGalleryPresentation

@Composable
internal fun PicadooshApp(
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
    filterUiState: GalleryFilterUiState,
    onApplyGalleryFilter: (GalleryFilterCriteria) -> Unit,
    onSaveGalleryFilter: (String?, String, GalleryFilterCriteria) -> Unit,
    onDeleteGalleryFilter: (String) -> Unit,
    onJumpToCatalogStart: () -> Unit,
    onJumpToCatalogEnd: () -> Unit,
    onSelectItem: (MediaCatalogItem) -> Unit,
    onCloseViewer: () -> Unit,
    onMoveSelectedItem: ((MediaCatalogItem) -> Unit)? = null,
    canMoveSelectedItem: (MediaCatalogItem) -> Boolean = { false },
    localAiState: LocalAiSearchUiState,
    scanScopeState: AiScanScopeUiState,
    onUpdateScanScope: (AiScanScope) -> Unit,
    onVerifyLocalAiModel: () -> Unit,
    onStartLocalAiIndex: () -> Unit,
    onPauseLocalAiIndex: () -> Unit,
    onResumeLocalAiIndex: () -> Unit,
    onCancelLocalAiWork: () -> Unit,
    onClearLocalAiResults: () -> Unit,
    onLocalAiSearch: (String) -> Unit,
    onSelectLocalAiResult: (MediaCatalogItem) -> Unit,
    categoryState: CategoryUiState,
    photoCategoryEditor: PhotoCategoryEditor?,
    onOpenPhotoCategoryEditor: (MediaCatalogItem) -> Unit,
    onClosePhotoCategoryEditor: () -> Unit,
    onSavePhotoCategories: (Set<UserCategoryId>) -> Unit,
    onCreateCategory: (String, MediaCatalogItem) -> Unit,
    onAcceptCategorySuggestion: (UserCategoryId, MediaCatalogItem) -> Unit,
    onRejectCategorySuggestion: (UserCategoryId, MediaCatalogItem) -> Unit,
    onAcceptSelectedCategorySuggestions: (UserCategoryId, List<MediaCatalogItem>) -> Unit,
    onRejectSelectedCategorySuggestions: (UserCategoryId, List<MediaCatalogItem>) -> Unit,
    backupState: BackupUiState,
    onCreateBackup: (CharArray, CharArray) -> Unit,
    onChooseBackupToRestore: (CharArray) -> Unit,
    onConfirmBackupRestore: () -> Unit,
    onCancelBackupAction: () -> Unit,
    onDismissBackupStatus: () -> Unit,
    automaticBackupState: AutomaticBackupUiState,
    onSetupAutomaticBackup: (CharArray, CharArray) -> Unit,
    onDisableAutomaticBackup: () -> Unit,
    diagnosticStatus: AppStatusSnapshot,
    diagnosticEvents: List<DiagnosticEvent>,
    widgetPinSupported: Boolean,
    onPinWidget: (PicadooshWidgetKind) -> Boolean,
    requestedDestination: AppDestination? = null,
    destinationRequestSequence: Long = 0,
    onDestinationRequestConsumed: (Long) -> Unit = {},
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
    LaunchedEffect(destinationRequestSequence, requestedDestination) {
        requestedDestination?.let { destination ->
            onCloseViewer()
            navigationState = if (destination == AppDestination.SETTINGS) {
                AppNavigation.openSettings(navigationState)
            } else {
                AppNavigation.selectTopLevel(navigationState, destination)
            }
            if (destination == AppDestination.CATEGORIES || destination == AppDestination.PEOPLE) {
                onDestinationRequestConsumed(destinationRequestSequence)
            }
        }
    }
    val routeSelectedItem = when (navigationState.current) {
        AppDestination.GALLERY -> GalleryPresentation.retainSelection(selectedItem, permission, catalogResult)
        AppDestination.SMART ->
            LocalAiGalleryPresentation.retainSelection(selectedItem, permission, localAiState, catalogResult)
        AppDestination.CATEGORIES ->
            CategoryPresentation.retainSelection(selectedItem, permission, categoryState)
        AppDestination.PEOPLE,
        AppDestination.SETTINGS,
        -> null
    }
    val viewerOpen = routeSelectedItem != null

    BackHandler(enabled = !viewerOpen && navigationState.current != AppDestination.GALLERY) {
        onCloseViewer()
        navigationState = AppNavigation.back(navigationState)
    }

    Scaffold(
        bottomBar = {
            if (!viewerOpen && navigationState.current != AppDestination.SETTINGS) {
                MainNavigationBar(
                    current = navigationState.current,
                    onSelect = { destination ->
                        onCloseViewer()
                        navigationState = AppNavigation.selectTopLevel(
                            navigationState,
                            destination,
                        )
                    },
                )
            }
        },
    ) { contentPadding ->
        val widgetScrollRequest = destinationRequestSequence.takeIf {
            requestedDestination == navigationState.current
        }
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
                    filterUiState = filterUiState,
                    onApplyGalleryFilter = onApplyGalleryFilter,
                    onSaveGalleryFilter = onSaveGalleryFilter,
                    onDeleteGalleryFilter = onDeleteGalleryFilter,
                    onJumpToCatalogStart = onJumpToCatalogStart,
                    onJumpToCatalogEnd = onJumpToCatalogEnd,
                    onSelectItem = onSelectItem,
                    onCloseViewer = onCloseViewer,
                    onEditPhotoCategories = onOpenPhotoCategoryEditor,
                    onMoveSelectedItem = onMoveSelectedItem?.takeIf {
                        routeSelectedItem?.let(canMoveSelectedItem) == true
                    },
                    localAiState = localAiState,
                    scanScopeState = scanScopeState,
                    onUpdateScanScope = onUpdateScanScope,
                    onVerifyLocalAiModel = onVerifyLocalAiModel,
                    onStartLocalAiIndex = onStartLocalAiIndex,
                    onPauseLocalAiIndex = onPauseLocalAiIndex,
                    onResumeLocalAiIndex = onResumeLocalAiIndex,
                    onCancelLocalAiWork = onCancelLocalAiWork,
                    onClearLocalAiResults = onClearLocalAiResults,
                    onLocalAiSearch = onLocalAiSearch,
                    onSelectLocalAiResult = onSelectLocalAiResult,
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
                    onOpenSettings = {
                        onCloseViewer()
                        navigationState = AppNavigation.openSettings(navigationState)
                    },
                    catalogLimit = catalogLimit,
                    modifier = Modifier.padding(contentPadding),
                    widgetScrollRequest = widgetScrollRequest,
                    onWidgetScrollApplied = onDestinationRequestConsumed,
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
                    onEditPhotoCategories = onOpenPhotoCategoryEditor,
                    onMoveSelectedItem = onMoveSelectedItem?.takeIf {
                        routeSelectedItem?.let(canMoveSelectedItem) == true
                    },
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
                    backupState = backupState,
                    diagnosticStatus = diagnosticStatus,
                    diagnosticEvents = diagnosticEvents,
                    widgetPinSupported = widgetPinSupported,
                    onBack = { navigationState = AppNavigation.back(navigationState) },
                    onOpenSearch = {
                        navigationState = AppNavigation.selectTopLevel(
                            navigationState,
                            AppDestination.SMART,
                        )
                    },
                    onCreateBackup = onCreateBackup,
                    onChooseBackupToRestore = onChooseBackupToRestore,
                    onConfirmBackupRestore = onConfirmBackupRestore,
                    onCancelBackupAction = onCancelBackupAction,
                    onDismissBackupStatus = onDismissBackupStatus,
                    automaticBackupState = automaticBackupState,
                    onSetupAutomaticBackup = onSetupAutomaticBackup,
                    onDisableAutomaticBackup = onDisableAutomaticBackup,
                    onRequestPermission = onRequestPermission,
                    onRefreshCatalog = onRefreshCatalog,
                    onPinWidget = onPinWidget,
                    modifier = Modifier.padding(contentPadding),
                    widgetScrollRequest = widgetScrollRequest,
                    onWidgetScrollApplied = onDestinationRequestConsumed,
                )
            }
        }
        if (photoCategoryEditor != null && routeSelectedItem == photoCategoryEditor.item) {
            PhotoCategoriesDialog(
                editor = photoCategoryEditor,
                onDismiss = onClosePhotoCategoryEditor,
                onSave = onSavePhotoCategories,
            )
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
    backupState: BackupUiState,
    automaticBackupState: AutomaticBackupUiState,
    diagnosticStatus: AppStatusSnapshot,
    diagnosticEvents: List<DiagnosticEvent>,
    widgetPinSupported: Boolean,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    onCreateBackup: (CharArray, CharArray) -> Unit,
    onChooseBackupToRestore: (CharArray) -> Unit,
    onConfirmBackupRestore: () -> Unit,
    onCancelBackupAction: () -> Unit,
    onDismissBackupStatus: () -> Unit,
    onSetupAutomaticBackup: (CharArray, CharArray) -> Unit,
    onDisableAutomaticBackup: () -> Unit,
    onRequestPermission: () -> Unit,
    onRefreshCatalog: () -> Unit,
    onPinWidget: (PicadooshWidgetKind) -> Boolean,
    modifier: Modifier = Modifier,
    widgetScrollRequest: Long?,
    onWidgetScrollApplied: (Long) -> Unit,
) {
    var exportPassword by remember { mutableStateOf("") }
    var exportConfirmation by remember { mutableStateOf("") }
    var restorePassword by remember { mutableStateOf("") }
    var automaticPassword by remember { mutableStateOf("") }
    var automaticConfirmation by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()
    LaunchedEffect(widgetScrollRequest) {
        if (widgetScrollRequest != null) {
            scrollState.scrollTo(0)
            onWidgetScrollApplied(widgetScrollRequest)
        }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(scrollState)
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
        DiagnosticsSettingsSection(
            status = diagnosticStatus,
            events = diagnosticEvents,
            widgetPinSupported = widgetPinSupported,
            onRequestPermission = onRequestPermission,
            onRefreshCatalog = onRefreshCatalog,
            onPinWidget = onPinWidget,
        )
        Text(
            stringResource(R.string.automatic_backup_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            stringResource(R.string.automatic_backup_description),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            stringResource(
                R.string.automatic_backup_status,
                automaticBackupState.status.runState.displayLabel(),
                automaticBackupState.verifiedBackupCount,
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        automaticBackupState.status.lastCompletedAtEpochMillis?.let { completedAt ->
            Text(
                stringResource(
                    R.string.automatic_backup_last_success,
                    completedAt.displayDateTime(),
                ),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        automaticBackupState.status.lastFailedAtEpochMillis?.let { failedAt ->
            Text(
                stringResource(
                    R.string.automatic_backup_last_failure,
                    failedAt.displayDateTime(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (automaticBackupState.status.isLate(System.currentTimeMillis())) {
            Text(
                stringResource(R.string.automatic_backup_late),
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (automaticBackupState.busy) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator()
                Text(stringResource(R.string.automatic_backup_setting_up))
            }
        }
        OutlinedTextField(
            value = automaticPassword,
            onValueChange = { automaticPassword = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = !automaticBackupState.busy,
            label = { Text(stringResource(R.string.backup_password)) },
            supportingText = { Text(stringResource(R.string.automatic_backup_password_warning)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
        )
        OutlinedTextField(
            value = automaticConfirmation,
            onValueChange = { automaticConfirmation = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = !automaticBackupState.busy,
            label = { Text(stringResource(R.string.backup_password_confirmation)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                enabled = !automaticBackupState.busy,
                onClick = {
                    onSetupAutomaticBackup(
                        automaticPassword.toCharArray(),
                        automaticConfirmation.toCharArray(),
                    )
                    automaticPassword = ""
                    automaticConfirmation = ""
                },
            ) { Text(stringResource(R.string.automatic_backup_setup)) }
            if (automaticBackupState.status.enabled) {
                TextButton(
                    enabled = !automaticBackupState.busy,
                    onClick = onDisableAutomaticBackup,
                ) { Text(stringResource(R.string.automatic_backup_disable)) }
            }
        }
        if (automaticBackupState.phase == AutomaticBackupSetupPhase.ERROR ||
            automaticBackupState.lastFailureCode != null
        ) {
            Text(
                stringResource(R.string.automatic_backup_error),
                color = MaterialTheme.colorScheme.error,
            )
        }
        Text(
            stringResource(R.string.backup_scope_included),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            stringResource(R.string.backup_scope_excluded),
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
            value = exportPassword,
            onValueChange = { exportPassword = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = !backupState.busy,
            label = { Text(stringResource(R.string.backup_password)) },
            supportingText = { Text(stringResource(R.string.backup_password_hint)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
        )
        OutlinedTextField(
            value = exportConfirmation,
            onValueChange = { exportConfirmation = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = !backupState.busy,
            label = { Text(stringResource(R.string.backup_password_confirmation)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
        )
        Button(
            enabled = !backupState.busy,
            onClick = {
                onCreateBackup(
                    exportPassword.toCharArray(),
                    exportConfirmation.toCharArray(),
                )
                exportPassword = ""
                exportConfirmation = ""
            },
        ) {
            Text(stringResource(R.string.backup_create))
        }
        OutlinedTextField(
            value = restorePassword,
            onValueChange = { restorePassword = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = !backupState.busy,
            label = { Text(stringResource(R.string.restore_password)) },
            supportingText = { Text(stringResource(R.string.restore_preview_first)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
        )
        Button(
            enabled = !backupState.busy,
            onClick = {
                onChooseBackupToRestore(restorePassword.toCharArray())
                restorePassword = ""
            },
        ) {
            Text(stringResource(R.string.restore_choose_file))
        }
        BackupStatus(
            state = backupState,
            onConfirmRestore = onConfirmBackupRestore,
            onCancel = onCancelBackupAction,
            onDismiss = onDismissBackupStatus,
        )
        TextButton(onClick = onOpenSearch) {
            Text(stringResource(R.string.open_local_search))
        }
    }
}

@Composable
private fun BackupStatus(
    state: BackupUiState,
    onConfirmRestore: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (state.busy) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator()
            Text(
                stringResource(
                    when (state.phase) {
                        BackupPhase.EXPORTING -> R.string.backup_status_exporting
                        BackupPhase.VERIFYING_RESTORE -> R.string.backup_status_verifying
                        else -> R.string.backup_status_restoring
                    },
                ),
            )
        }
        if (state.phase != BackupPhase.RESTORING) {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
        }
    }
    state.exportSummary?.let { summary ->
        Text(
            stringResource(
                R.string.backup_success_summary,
                summary.categoryCount,
                summary.decisionCount,
                summary.verifiedDecisionCount,
                summary.reviewNeededCount,
            ),
        )
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
    }
    state.restorePreview?.let { preview ->
        Text(
            stringResource(
                R.string.restore_preview_summary,
                preview.categoriesToAdd,
                preview.decisionsToAdd,
                preview.unchangedCount,
                preview.conflictCount,
                preview.reviewNeededCount,
            ),
        )
        Text(stringResource(R.string.restore_preview_warning))
        if (preview.moveHistoryToAdd > 0) {
            Text(stringResource(R.string.restore_move_history_count, preview.moveHistoryToAdd))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                enabled = preview.hasApplicableChanges,
                onClick = onConfirmRestore,
            ) {
                Text(stringResource(R.string.restore_confirm))
            }
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
        }
    }
    state.restoreSummary?.let { summary ->
        Text(
            stringResource(
                R.string.restore_success_summary,
                summary.appliedCategoryCount,
                summary.appliedDecisionCount,
                summary.skippedCount,
                summary.errorCount,
            ),
        )
        if (summary.appliedMoveHistoryCount > 0) {
            Text(stringResource(R.string.restore_move_history_count, summary.appliedMoveHistoryCount))
        }
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
    }
    state.failure?.let { failure ->
        Text(
            stringResource(failure.messageResource()),
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
    }
}

private fun BackupFailure.messageResource(): Int = when (this) {
    BackupFailure.PASSWORD_INVALID -> R.string.backup_error_password
    BackupFailure.PASSWORDS_DO_NOT_MATCH -> R.string.backup_error_password_mismatch
    BackupFailure.DOCUMENT_CANCELLED -> R.string.backup_error_cancelled
    BackupFailure.DOCUMENT_IO -> R.string.backup_error_document
    BackupFailure.BACKUP_DATA_UNAVAILABLE -> R.string.backup_error_data
    BackupFailure.MEDIA_SCOPE_CHANGED -> R.string.backup_error_media_scope
    BackupFailure.AUTHENTICATION_FAILED -> R.string.backup_error_authentication
    BackupFailure.UNSUPPORTED_BACKUP -> R.string.backup_error_unsupported
    BackupFailure.MALFORMED_BACKUP -> R.string.backup_error_malformed
    BackupFailure.RESTORE_CONFLICT -> R.string.backup_error_conflict
    BackupFailure.RESTORE_STORAGE_FAILURE -> R.string.backup_error_restore_storage
}

private fun AutomaticBackupRunState.displayLabel(): String = when (this) {
    AutomaticBackupRunState.DISABLED -> "Kapalı"
    AutomaticBackupRunState.READY -> "Hazır"
    AutomaticBackupRunState.PENDING -> "Bekliyor"
    AutomaticBackupRunState.RUNNING -> "Yedekleniyor"
    AutomaticBackupRunState.SUCCEEDED -> "Doğrulandı"
    AutomaticBackupRunState.FAILED -> "Başarısız"
    AutomaticBackupRunState.TARGET_PERMISSION_LOST -> "Klasör izni kayıp"
    AutomaticBackupRunState.KEY_UNAVAILABLE -> "Yerel anahtar kullanılamıyor"
}

private fun Long.displayDateTime(): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(this))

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
