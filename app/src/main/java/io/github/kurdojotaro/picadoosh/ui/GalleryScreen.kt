package io.github.kurdojotaro.picadoosh.ui

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.kurdojotaro.picadoosh.GalleryEmptyState
import io.github.kurdojotaro.picadoosh.GalleryDateFilter
import io.github.kurdojotaro.picadoosh.GalleryFilterCriteria
import io.github.kurdojotaro.picadoosh.GalleryFilterUiState
import io.github.kurdojotaro.picadoosh.AiScanScope
import io.github.kurdojotaro.picadoosh.AiScanScopeUiState
import io.github.kurdojotaro.picadoosh.GalleryLayoutPolicy
import io.github.kurdojotaro.picadoosh.GalleryPresentation
import io.github.kurdojotaro.picadoosh.LocalAiFailure
import io.github.kurdojotaro.picadoosh.LocalAiGalleryContent
import io.github.kurdojotaro.picadoosh.LocalAiGalleryPresentation
import io.github.kurdojotaro.picadoosh.LocalAiModelStatus
import io.github.kurdojotaro.picadoosh.LocalAiSearchPresentation
import io.github.kurdojotaro.picadoosh.LocalAiSearchUiState
import io.github.kurdojotaro.picadoosh.LocalAiTaskStatus
import io.github.kurdojotaro.picadoosh.forQuery
import io.github.kurdojotaro.picadoosh.MediaThumbnailLoader
import io.github.kurdojotaro.picadoosh.R
import io.github.kurdojotaro.picadoosh.CatalogJump
import io.github.kurdojotaro.picadoosh.catalogStableKey
import io.github.kurdojotaro.picadoosh.ThumbnailFailure
import io.github.kurdojotaro.picadoosh.ThumbnailLoadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionChange
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionScope
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import java.text.DateFormat
import java.util.Date

enum class GalleryExperience {
    GALLERY,
    LOCAL_AI,
}

@Composable
fun GalleryScreen(
    permission: MediaPermissionSnapshot,
    permissionChange: MediaPermissionChange,
    catalogResult: MediaCatalogResult?,
    catalogLoading: Boolean,
    catalogLoadingMore: Boolean = false,
    catalogPageFailed: Boolean = false,
    catalogSort: MediaCatalogSort = MediaCatalogSort.NEWEST_FIRST,
    catalogFilter: MediaCatalogFilter = MediaCatalogFilter.ALL,
    catalogJump: CatalogJump = CatalogJump.NONE,
    catalogJumpSequence: Long = 0,
    selectedItem: MediaCatalogItem?,
    thumbnailLoader: MediaThumbnailLoader,
    onRequestPermission: () -> Unit,
    onRefreshCatalog: () -> Unit,
    onLoadNextCatalogPage: () -> Unit = {},
    onLoadPreviousCatalogPage: () -> Unit = {},
    onCatalogQueryChange: (MediaCatalogSort, MediaCatalogFilter) -> Unit = { _, _ -> },
    filterUiState: GalleryFilterUiState = GalleryFilterUiState(),
    onApplyGalleryFilter: (GalleryFilterCriteria) -> Unit = {},
    onSaveGalleryFilter: (String?, String, GalleryFilterCriteria) -> Unit = { _, _, _ -> },
    onDeleteGalleryFilter: (String) -> Unit = {},
    onJumpToCatalogStart: () -> Unit = {},
    onJumpToCatalogEnd: () -> Unit = {},
    onSelectItem: (MediaCatalogItem) -> Unit,
    onCloseViewer: () -> Unit,
    onEditPhotoCategories: ((MediaCatalogItem) -> Unit)? = null,
    onMoveSelectedItem: ((MediaCatalogItem) -> Unit)? = null,
    modifier: Modifier = Modifier,
    localAiState: LocalAiSearchUiState = LocalAiSearchUiState(),
    scanScopeState: AiScanScopeUiState = AiScanScopeUiState(),
    onUpdateScanScope: (AiScanScope) -> Unit = {},
    onVerifyLocalAiModel: () -> Unit = {},
    onStartLocalAiIndex: () -> Unit = {},
    onPauseLocalAiIndex: () -> Unit = {},
    onResumeLocalAiIndex: () -> Unit = {},
    onCancelLocalAiWork: () -> Unit = {},
    onClearLocalAiResults: () -> Unit = {},
    onLocalAiSearch: (String) -> Unit = {},
    onSelectLocalAiResult: (MediaCatalogItem) -> Unit = onSelectItem,
    experience: GalleryExperience = GalleryExperience.GALLERY,
    onOpenLocalAi: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    catalogLimit: Int = 500,
    gridState: LazyGridState = rememberLazyGridState(),
    widgetScrollRequest: Long? = null,
    onWidgetScrollApplied: (Long) -> Unit = {},
) {
    var appliedCatalogJumpSequence by rememberSaveable { mutableStateOf(-1L) }
    var localAiQuery by rememberSaveable { mutableStateOf(localAiState.submittedQuery.orEmpty()) }
    var showMoreLocalAiResults by remember(localAiState.resultItems) { mutableStateOf(false) }
    val headerScrollState = rememberScrollState()
    LaunchedEffect(widgetScrollRequest) {
        if (widgetScrollRequest != null) {
            if (selectedItem != null) onCloseViewer()
            appliedCatalogJumpSequence = catalogJumpSequence
            headerScrollState.scrollTo(0)
            gridState.requestScrollToItem(0)
            onWidgetScrollApplied(widgetScrollRequest)
        }
    }
    BackHandler(enabled = selectedItem != null, onBack = onCloseViewer)
    Surface(
        modifier = modifier.fillMaxSize(),
        color = if (selectedItem == null) MaterialTheme.colorScheme.background else Color.Black,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            if (selectedItem != null) {
                MediaViewer(
                    item = selectedItem,
                    thumbnailLoader = thumbnailLoader,
                    onBack = onCloseViewer,
                    onEditPhotoCategories = onEditPhotoCategories,
                    onMoveSelectedItem = onMoveSelectedItem,
                )
            } else {
                GalleryCatalog(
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
                    appliedCatalogJumpSequence = appliedCatalogJumpSequence,
                    onCatalogJumpApplied = { appliedCatalogJumpSequence = it },
                    thumbnailLoader = thumbnailLoader,
                    catalogLimit = catalogLimit,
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
                    localAiState = localAiState.forQuery(localAiQuery),
                    scanScopeState = scanScopeState,
                    onUpdateScanScope = onUpdateScanScope,
                    localAiQuery = localAiQuery,
                    onLocalAiQueryChange = { draft ->
                        localAiQuery = draft
                        if (draft.trim() != localAiState.submittedQuery) onClearLocalAiResults()
                    },
                    showMoreLocalAiResults = showMoreLocalAiResults,
                    onToggleLocalAiResults = { showMoreLocalAiResults = !showMoreLocalAiResults },
                    onVerifyLocalAiModel = onVerifyLocalAiModel,
                    onStartLocalAiIndex = onStartLocalAiIndex,
                    onPauseLocalAiIndex = onPauseLocalAiIndex,
                    onResumeLocalAiIndex = onResumeLocalAiIndex,
                    onCancelLocalAiWork = onCancelLocalAiWork,
                    onClearLocalAiResults = onClearLocalAiResults,
                    onLocalAiSearch = onLocalAiSearch,
                    onSelectLocalAiResult = onSelectLocalAiResult,
                    experience = experience,
                    onOpenLocalAi = onOpenLocalAi,
                    onOpenSettings = onOpenSettings,
                    gridState = gridState,
                    headerScrollState = headerScrollState,
                )
            }
        }
    }
}

@Composable
private fun GalleryCatalog(
    permission: MediaPermissionSnapshot,
    permissionChange: MediaPermissionChange,
    catalogResult: MediaCatalogResult?,
    catalogLoading: Boolean,
    catalogLoadingMore: Boolean,
    catalogPageFailed: Boolean,
    catalogSort: MediaCatalogSort,
    catalogFilter: MediaCatalogFilter,
    catalogJump: CatalogJump,
    catalogJumpSequence: Long,
    appliedCatalogJumpSequence: Long,
    onCatalogJumpApplied: (Long) -> Unit,
    thumbnailLoader: MediaThumbnailLoader,
    catalogLimit: Int,
    onRequestPermission: () -> Unit,
    onRefreshCatalog: () -> Unit,
    onLoadNextCatalogPage: () -> Unit,
    onLoadPreviousCatalogPage: () -> Unit,
    onCatalogQueryChange: (MediaCatalogSort, MediaCatalogFilter) -> Unit,
    filterUiState: GalleryFilterUiState,
    onApplyGalleryFilter: (GalleryFilterCriteria) -> Unit,
    onSaveGalleryFilter: (String?, String, GalleryFilterCriteria) -> Unit,
    onDeleteGalleryFilter: (String) -> Unit,
    onJumpToCatalogStart: () -> Unit,
    onJumpToCatalogEnd: () -> Unit,
    onSelectItem: (MediaCatalogItem) -> Unit,
    localAiState: LocalAiSearchUiState,
    scanScopeState: AiScanScopeUiState,
    onUpdateScanScope: (AiScanScope) -> Unit,
    localAiQuery: String,
    onLocalAiQueryChange: (String) -> Unit,
    showMoreLocalAiResults: Boolean,
    onToggleLocalAiResults: () -> Unit,
    onVerifyLocalAiModel: () -> Unit,
    onStartLocalAiIndex: () -> Unit,
    onPauseLocalAiIndex: () -> Unit,
    onResumeLocalAiIndex: () -> Unit,
    onCancelLocalAiWork: () -> Unit,
    onClearLocalAiResults: () -> Unit,
    onLocalAiSearch: (String) -> Unit,
    onSelectLocalAiResult: (MediaCatalogItem) -> Unit,
    experience: GalleryExperience,
    onOpenLocalAi: (() -> Unit)?,
    onOpenSettings: (() -> Unit)?,
    gridState: LazyGridState,
    headerScrollState: ScrollState,
) {
    var showPermissionDetails by rememberSaveable { mutableStateOf(false) }
    var standaloneLocalAiOpen by rememberSaveable { mutableStateOf(false) }
    var showFilterDialog by rememberSaveable { mutableStateOf(false) }
    val availableCatalog = catalogResult as? MediaCatalogResult.Available
    val canReadImages = permission.fullImageAccess || permission.selectedVisualAccess
    val currentLocalAiResults = remember(localAiState.resultItems, availableCatalog, canReadImages) {
        LocalAiSearchPresentation.retainCurrentImages(
            rankedImages = localAiState.resultItems.takeIf { canReadImages }.orEmpty(),
            currentCatalog = availableCatalog?.items.orEmpty(),
        )
    }
    val defaultLocalAiResultCount = remember(currentLocalAiResults) {
        LocalAiSearchPresentation.displayRankedImages(
            rankedImages = currentLocalAiResults,
            expanded = false,
        ).size
    }
    val expandedLocalAiResultCount = remember(currentLocalAiResults) {
        LocalAiSearchPresentation.displayRankedImages(
            rankedImages = currentLocalAiResults,
            expanded = true,
        ).size
    }
    val showLocalAi = experience == GalleryExperience.LOCAL_AI || standaloneLocalAiOpen
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val headerMaxHeight = GalleryLayoutPolicy.maxHeaderHeight(maxHeight, showLocalAi)
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = headerMaxHeight)
                    .verticalScroll(headerScrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        stringResource(
                            if (experience == GalleryExperience.LOCAL_AI) {
                                R.string.navigation_smart
                            } else {
                                R.string.gallery_title
                            },
                        ),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    if (onOpenSettings != null) {
                        TextButton(onClick = onOpenSettings) {
                            Text(stringResource(R.string.navigation_settings))
                        }
                    }
                }
                if (showLocalAi) {
                    LocalAiSearchControls(
                        state = localAiState,
                        scanScopeState = scanScopeState,
                        onUpdateScanScope = onUpdateScanScope,
                        query = localAiQuery,
                        canReadImages = canReadImages,
                        onQueryChange = onLocalAiQueryChange,
                        onVerifyModel = onVerifyLocalAiModel,
                        onStartIndex = onStartLocalAiIndex,
                        onPauseIndex = onPauseLocalAiIndex,
                        onResumeIndex = onResumeLocalAiIndex,
                        onCancel = onCancelLocalAiWork,
                        onClearResults = onClearLocalAiResults,
                        resultCount = expandedLocalAiResultCount,
                        defaultResultCount = defaultLocalAiResultCount,
                        currentCandidateCount = currentLocalAiResults.size,
                        resultsExpanded = showMoreLocalAiResults,
                        onToggleResultExpansion = onToggleLocalAiResults,
                        onSearch = { onLocalAiSearch(localAiQuery) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(onClick = { showPermissionDetails = !showPermissionDetails }) {
                        Text(permission.shortScopeText())
                    }
                    if (experience == GalleryExperience.GALLERY) {
                        TextButton(
                            onClick = {
                                if (onOpenLocalAi != null) {
                                    onOpenLocalAi()
                                } else {
                                    standaloneLocalAiOpen = !standaloneLocalAiOpen
                                }
                            },
                        ) {
                            Text(stringResource(R.string.local_ai_toggle))
                        }
                    }
                }
                if (experience == GalleryExperience.GALLERY) {
                    GalleryFilterControls(
                        state = filterUiState,
                        onOpen = { showFilterDialog = true },
                        onApply = onApplyGalleryFilter,
                    )
                }
                if (showPermissionDetails) {
                    Text(permission.detailText(), style = MaterialTheme.typography.bodySmall)
                    Text(
                        stringResource(R.string.media_permission_rationale),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (permission.scope == MediaPermissionScope.SELECTED ||
                    permission.scope == MediaPermissionScope.MIXED
                ) {
                    StatusMessage(
                        text = stringResource(R.string.media_partial_access_banner),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    )
                }
                if (availableCatalog == null &&
                    permissionChange != MediaPermissionChange.INITIAL &&
                    permissionChange != MediaPermissionChange.UNCHANGED
                ) {
                    StatusMessage(
                        text = permissionChange.messageText(),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = onRequestPermission,
                    ) { Text(stringResource(R.string.media_permission_manage)) }
                    Button(
                        modifier = Modifier.weight(1f),
                        enabled = permission.canReadVisualMedia && !catalogLoading,
                        onClick = onRefreshCatalog,
                    ) { Text(stringResource(R.string.media_catalog_refresh)) }
                }
            }

            GalleryResultContent(
                permission = permission,
                result = catalogResult,
                loading = catalogLoading,
                loadingMore = catalogLoadingMore,
                pageFailed = catalogPageFailed,
                thumbnailLoader = thumbnailLoader,
                catalogLimit = catalogLimit,
                onSelectItem = onSelectItem,
                onSelectLocalAiResult = onSelectLocalAiResult,
                onLoadNextPage = onLoadNextCatalogPage,
                onLoadPreviousPage = onLoadPreviousCatalogPage,
                catalogSort = catalogSort,
                catalogFilter = catalogFilter,
                catalogJump = catalogJump,
                catalogJumpSequence = catalogJumpSequence,
                appliedCatalogJumpSequence = appliedCatalogJumpSequence,
                onCatalogJumpApplied = onCatalogJumpApplied,
                onCatalogQueryChange = onCatalogQueryChange,
                onJumpToCatalogStart = onJumpToCatalogStart,
                onJumpToCatalogEnd = onJumpToCatalogEnd,
                gridState = gridState,
                localAiState = localAiState,
                localAiEnabled = showLocalAi,
                queryEmpty = localAiQuery.isBlank(),
                resultsExpanded = showMoreLocalAiResults,
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (showFilterDialog) {
        GalleryFilterDialog(
            state = filterUiState,
            onDismiss = { showFilterDialog = false },
            onApply = {
                onApplyGalleryFilter(it)
                showFilterDialog = false
            },
            onSave = onSaveGalleryFilter,
            onDelete = onDeleteGalleryFilter,
        )
    }
}

@Composable
private fun GalleryFilterControls(
    state: GalleryFilterUiState,
    onOpen: () -> Unit,
    onApply: (GalleryFilterCriteria) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onOpen) { Text(stringResource(R.string.combined_filters_manage)) }
            state.matchingCount?.let { Text(stringResource(R.string.combined_filters_count, it)) }
        }
        if (state.criteria.hasCombinedCriteria) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (state.criteria.dateFilter != GalleryDateFilter.ANY) {
                    FilterChip(
                        selected = true,
                        onClick = { onApply(state.criteria.copy(dateFilter = GalleryDateFilter.ANY)) },
                        label = { Text(state.criteria.dateFilter.label()) },
                    )
                }
                state.criteria.sourceKeys.forEach { key ->
                    val label = state.sources.firstOrNull { it.key == key }?.displayName
                        ?: stringResource(R.string.filter_unavailable_source)
                    FilterChip(
                        selected = true,
                        onClick = { onApply(state.criteria.copy(sourceKeys = state.criteria.sourceKeys - key)) },
                        label = { Text(label, maxLines = 1) },
                    )
                }
                state.criteria.categoryIds.forEach { id ->
                    val label = state.categories.firstOrNull { it.first == id }?.second
                        ?: stringResource(R.string.filter_unavailable_category)
                    FilterChip(
                        selected = true,
                        onClick = { onApply(state.criteria.copy(categoryIds = state.criteria.categoryIds - id)) },
                        label = { Text(label, maxLines = 1) },
                    )
                }
                TextButton(onClick = { onApply(GalleryFilterCriteria()) }) {
                    Text(stringResource(R.string.combined_filters_clear))
                }
            }
        }
    }
}

@Composable
private fun GalleryFilterDialog(
    state: GalleryFilterUiState,
    onDismiss: () -> Unit,
    onApply: (GalleryFilterCriteria) -> Unit,
    onSave: (String?, String, GalleryFilterCriteria) -> Unit,
    onDelete: (String) -> Unit,
) {
    var draft by remember(state.criteria) { mutableStateOf(state.criteria) }
    var name by rememberSaveable { mutableStateOf("") }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.combined_filters_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.combined_filters_semantics), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.filter_date_title), style = MaterialTheme.typography.titleSmall)
                GalleryDateFilter.entries.forEach { option ->
                    FilterChip(
                        selected = draft.dateFilter == option,
                        onClick = { draft = draft.copy(dateFilter = option) },
                        label = { Text(option.label()) },
                    )
                }
                Text(stringResource(R.string.filter_sources_title), style = MaterialTheme.typography.titleSmall)
                state.sources.forEach { source ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            val selected = source.key !in draft.sourceKeys
                            draft = draft.copy(
                                sourceKeys = if (selected) draft.sourceKeys + source.key
                                else draft.sourceKeys - source.key,
                            )
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = source.key in draft.sourceKeys,
                            onCheckedChange = { selected ->
                                draft = draft.copy(
                                    sourceKeys = if (selected) draft.sourceKeys + source.key
                                    else draft.sourceKeys - source.key,
                                )
                            },
                        )
                        Text("${source.displayName} (${source.mediaCount})")
                    }
                }
                Text(stringResource(R.string.filter_categories_title), style = MaterialTheme.typography.titleSmall)
                if (state.categories.isEmpty()) Text(stringResource(R.string.filter_categories_empty))
                state.categories.forEach { (id, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            val selected = id !in draft.categoryIds
                            draft = draft.copy(
                                categoryIds = if (selected) draft.categoryIds + id else draft.categoryIds - id,
                            )
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = id in draft.categoryIds,
                            onCheckedChange = { selected ->
                                draft = draft.copy(
                                    categoryIds = if (selected) draft.categoryIds + id else draft.categoryIds - id,
                                )
                            },
                        )
                        Text(label)
                    }
                }
                Text(stringResource(R.string.saved_filters_title), style = MaterialTheme.typography.titleSmall)
                state.savedFilters.forEach { saved ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            draft = saved.criteria
                            name = saved.name
                            editingId = saved.id
                        }) { Text(saved.name) }
                        TextButton(onClick = { onDelete(saved.id) }) {
                            Text(stringResource(R.string.saved_filter_delete))
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text(stringResource(R.string.saved_filter_name)) },
                    singleLine = true,
                )
                Button(
                    enabled = name.trim().isNotEmpty(),
                    onClick = { onSave(editingId, name, draft) },
                ) { Text(stringResource(if (editingId == null) R.string.saved_filter_save else R.string.saved_filter_update)) }
            }
        },
        confirmButton = { Button(onClick = { onApply(draft) }) { Text(stringResource(R.string.filter_apply)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ScanScopeDialog(
    state: AiScanScopeUiState,
    onDismiss: () -> Unit,
    onSave: (AiScanScope) -> Unit,
) {
    var excluded by remember(state.scope) { mutableStateOf(state.scope.excludedSourceKeys) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.scan_scope_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.scan_scope_explanation), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.scan_scope_engine), style = MaterialTheme.typography.bodySmall)
                state.sources.forEach { source ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            excluded = if (source.key in excluded) excluded - source.key else excluded + source.key
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = source.key !in excluded,
                            onCheckedChange = { included ->
                                excluded = if (included) excluded - source.key else excluded + source.key
                            },
                        )
                        Text("${source.displayName} (${source.imageCount})")
                    }
                }
                if (state.unavailableExcludedSourceCount > 0) {
                    Text(
                        stringResource(R.string.scan_scope_unavailable, state.unavailableExcludedSourceCount),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(AiScanScope(excluded)) }) { Text(stringResource(R.string.scan_scope_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun GalleryDateFilter.label(): String = stringResource(
    when (this) {
        GalleryDateFilter.ANY -> R.string.filter_date_any
        GalleryDateFilter.LAST_7_DAYS -> R.string.filter_date_7
        GalleryDateFilter.LAST_30_DAYS -> R.string.filter_date_30
        GalleryDateFilter.LAST_365_DAYS -> R.string.filter_date_365
    },
)

@Composable
private fun LocalAiSearchControls(
    state: LocalAiSearchUiState,
    scanScopeState: AiScanScopeUiState,
    onUpdateScanScope: (AiScanScope) -> Unit,
    query: String,
    canReadImages: Boolean,
    onQueryChange: (String) -> Unit,
    onVerifyModel: () -> Unit,
    onStartIndex: () -> Unit,
    onPauseIndex: () -> Unit,
    onResumeIndex: () -> Unit,
    onCancel: () -> Unit,
    onClearResults: () -> Unit,
    resultCount: Int,
    defaultResultCount: Int,
    currentCandidateCount: Int,
    resultsExpanded: Boolean,
    onToggleResultExpansion: () -> Unit,
    onSearch: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var showIndexControls by rememberSaveable { mutableStateOf(false) }
    var showScopeDialog by rememberSaveable { mutableStateOf(false) }
    val canSearch = query.isNotBlank() && canReadImages && state.indexedCount > 0 &&
        state.modelCanRun && !state.busy
    val submit = {
        if (canSearch) {
            focusManager.clearFocus()
            onSearch()
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(stringResource(R.string.local_ai_query_label)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submit() }),
            trailingIcon = {
                if (query.isNotEmpty()) {
                    TextButton(onClick = { onQueryChange("") }) {
                        Text(stringResource(R.string.local_ai_clear_query))
                    }
                }
            },
        )
        Button(modifier = Modifier.fillMaxWidth(), enabled = canSearch, onClick = submit) {
            Text(stringResource(R.string.local_ai_search))
        }
        Text(
            state.localAiStatusText(),
            style = MaterialTheme.typography.bodySmall,
            color = if (state.failure != null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        val indexing = state.taskStatus == LocalAiTaskStatus.INDEXING ||
            state.taskStatus == LocalAiTaskStatus.PAUSING || state.taskStatus == LocalAiTaskStatus.PAUSED
        if (!indexing && state.taskStatus == LocalAiTaskStatus.SEARCHING) {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.local_ai_cancel)) }
        }
        TextButton(onClick = { showIndexControls = !showIndexControls }) {
            Text(stringResource(
                if (showIndexControls) R.string.local_ai_hide_index_controls
                else R.string.local_ai_show_index_controls,
            ))
        }
        if (showIndexControls || indexing) {
            Text(
                stringResource(R.string.local_ai_explanation),
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = { showScopeDialog = true }) {
                Text(stringResource(R.string.scan_scope_manage))
            }
            Text(
                stringResource(
                    R.string.scan_scope_summary,
                    scanScopeState.sources.size - scanScopeState.scope.excludedSourceKeys.count {
                        key -> scanScopeState.sources.any { it.key == key }
                    },
                    scanScopeState.candidateCount ?: 0,
                ),
                style = MaterialTheme.typography.labelSmall,
            )
            if (state.total > 0) {
                LinearProgressIndicator(
                    progress = { state.completed.toFloat() / state.total.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(
                        R.string.local_ai_progress,
                        state.completed,
                        state.total,
                        state.succeededThisRun,
                        state.failedThisRun,
                        state.persistedThisRun,
                        state.existingIndexedCount,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    modifier = Modifier.weight(1f),
                    enabled = !state.busy && state.modelStatus != LocalAiModelStatus.VERIFYING,
                    onClick = onVerifyModel,
                ) { Text(stringResource(R.string.local_ai_verify_model)) }
                Button(
                    modifier = Modifier.weight(1f),
                    enabled = canReadImages && state.modelCanRun && !state.busy,
                    onClick = onStartIndex,
                ) { Text(stringResource(R.string.local_ai_start_index)) }
            }
            if (indexing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        enabled = state.taskStatus != LocalAiTaskStatus.PAUSING,
                        onClick = if (state.taskStatus == LocalAiTaskStatus.PAUSED) {
                            onResumeIndex
                        } else {
                            onPauseIndex
                        },
                    ) {
                        Text(
                            stringResource(
                                if (state.taskStatus == LocalAiTaskStatus.PAUSED) {
                                    R.string.local_ai_resume
                                } else {
                                    R.string.local_ai_pause
                                },
                            ),
                        )
                    }
                    Button(modifier = Modifier.weight(1f), onClick = onCancel) {
                        Text(stringResource(R.string.local_ai_cancel))
                    }
                }
            }
        }
        if (state.resultItems != null) {
            Text(
                stringResource(
                    R.string.local_ai_current_candidate_pool,
                    currentCandidateCount,
                ),
                style = MaterialTheme.typography.labelSmall,
            )
            if (resultCount > defaultResultCount) {
                TextButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.busy,
                    onClick = onToggleResultExpansion,
                ) {
                    Text(
                        if (resultsExpanded) {
                            stringResource(R.string.local_ai_show_best_only)
                        } else {
                            stringResource(
                                R.string.local_ai_show_more,
                                resultCount - defaultResultCount,
                            )
                        },
                    )
                }
            }
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.busy,
                onClick = onClearResults,
            ) {
                Text(stringResource(R.string.local_ai_clear_results))
            }
        } else if (state.searchAttempted && !state.busy) {
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onClearResults,
            ) {
                Text(stringResource(R.string.local_ai_clear_results))
            }
        }
    }
    if (showScopeDialog) {
        ScanScopeDialog(
            state = scanScopeState,
            onDismiss = { showScopeDialog = false },
            onSave = {
                onUpdateScanScope(it)
                showScopeDialog = false
            },
        )
    }
}

@Composable
private fun LocalAiSearchUiState.localAiStatusText(): String {
    failure?.let { failure ->
        return stringResource(
            when (failure) {
                LocalAiFailure.MODEL_UNAVAILABLE -> R.string.local_ai_failure_model
                LocalAiFailure.PERMISSION_CHANGED -> R.string.local_ai_failure_permission
                LocalAiFailure.MEDIA_UNAVAILABLE -> R.string.local_ai_failure_media
                LocalAiFailure.MEDIA_TOO_LARGE -> R.string.local_ai_failure_large
                LocalAiFailure.INDEX_UNAVAILABLE -> R.string.local_ai_failure_index
                LocalAiFailure.CATALOG_CHANGED -> R.string.local_ai_failure_catalog
                LocalAiFailure.CAPACITY_EXCEEDED -> R.string.local_ai_failure_capacity
                LocalAiFailure.RUNTIME_ERROR -> R.string.local_ai_failure_runtime
            },
        )
    }
    if (taskStatus != LocalAiTaskStatus.CANCELLING) {
        when (modelStatus) {
            LocalAiModelStatus.VERIFYING -> return stringResource(R.string.local_ai_model_verifying)
            LocalAiModelStatus.INITIALIZING -> return stringResource(R.string.local_ai_model_initializing)
            else -> Unit
        }
    }
    return when (taskStatus) {
        LocalAiTaskStatus.INDEXING -> stringResource(R.string.local_ai_status_indexing)
        LocalAiTaskStatus.PAUSING -> stringResource(R.string.local_ai_status_pausing)
        LocalAiTaskStatus.PAUSED -> stringResource(R.string.local_ai_status_paused)
        LocalAiTaskStatus.CANCELLING -> stringResource(R.string.local_ai_status_cancelling)
        LocalAiTaskStatus.SEARCHING -> stringResource(R.string.local_ai_status_searching)
        LocalAiTaskStatus.CANCELLED -> stringResource(R.string.local_ai_status_cancelled)
        LocalAiTaskStatus.COMPLETED -> stringResource(
            R.string.local_ai_status_ready,
            indexedCount,
        )
        LocalAiTaskStatus.FAILED -> stringResource(R.string.local_ai_failure_runtime)
        LocalAiTaskStatus.IDLE -> stringResource(
            when (modelStatus) {
                LocalAiModelStatus.UNCHECKED -> R.string.local_ai_model_unchecked
                LocalAiModelStatus.VERIFYING -> R.string.local_ai_model_verifying
                LocalAiModelStatus.VERIFIED -> R.string.local_ai_model_verified
                LocalAiModelStatus.INITIALIZING -> R.string.local_ai_model_initializing
                LocalAiModelStatus.MISSING -> R.string.local_ai_model_missing
                LocalAiModelStatus.READY -> R.string.local_ai_model_ready
                LocalAiModelStatus.INVALID -> R.string.local_ai_model_invalid
            },
        )
    }
}

@Composable
private fun GalleryResultContent(
    permission: MediaPermissionSnapshot,
    result: MediaCatalogResult?,
    loading: Boolean,
    loadingMore: Boolean,
    pageFailed: Boolean,
    thumbnailLoader: MediaThumbnailLoader,
    catalogLimit: Int,
    onSelectItem: (MediaCatalogItem) -> Unit,
    onSelectLocalAiResult: (MediaCatalogItem) -> Unit,
    onLoadNextPage: () -> Unit,
    onLoadPreviousPage: () -> Unit,
    catalogSort: MediaCatalogSort,
    catalogFilter: MediaCatalogFilter,
    catalogJump: CatalogJump,
    catalogJumpSequence: Long,
    appliedCatalogJumpSequence: Long,
    onCatalogJumpApplied: (Long) -> Unit,
    onCatalogQueryChange: (MediaCatalogSort, MediaCatalogFilter) -> Unit,
    onJumpToCatalogStart: () -> Unit,
    onJumpToCatalogEnd: () -> Unit,
    gridState: LazyGridState,
    localAiState: LocalAiSearchUiState,
    localAiEnabled: Boolean,
    queryEmpty: Boolean,
    resultsExpanded: Boolean,
    modifier: Modifier = Modifier,
) {
    val effectiveLocalAiState = if (localAiEnabled) {
        localAiState
    } else {
        LocalAiSearchUiState()
    }
    when (
        val aiContent = LocalAiGalleryPresentation.content(
            state = effectiveLocalAiState,
            permissionGranted = permission.fullImageAccess || permission.selectedVisualAccess,
            catalogLoading = loading,
            catalogResult = result,
            expanded = resultsExpanded,
        )
    ) {
        LocalAiGalleryContent.Searching -> CenteredState(modifier) {
            CircularProgressIndicator()
            Text(stringResource(R.string.local_ai_status_searching))
        }
        LocalAiGalleryContent.Cancelled -> CenteredState(modifier) {
            Text(
                stringResource(R.string.local_ai_status_cancelled),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
        }
        LocalAiGalleryContent.PermissionRequired -> CenteredState(modifier) {
            Text(
                stringResource(R.string.media_permission_required),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
        LocalAiGalleryContent.CatalogLoading -> CenteredState(modifier) {
            CircularProgressIndicator()
            Text(stringResource(R.string.media_catalog_loading))
        }
        LocalAiGalleryContent.NoResults -> CenteredState(modifier) {
            Text(stringResource(R.string.local_ai_no_results))
        }
        is LocalAiGalleryContent.Failed -> CenteredState(modifier) {
            Text(
                effectiveLocalAiState.localAiStatusText(),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
        is LocalAiGalleryContent.CatalogState -> {
            when (aiContent.result) {
                null -> CenteredState(modifier) {
                    Text(stringResource(R.string.media_catalog_not_started))
                }
                MediaCatalogResult.PermissionRequired -> CenteredState(modifier) {
                    Text(stringResource(R.string.media_permission_required))
                }
                MediaCatalogResult.AccessRevokedOrMissing -> CenteredState(modifier) {
                    Text(
                        stringResource(R.string.media_access_revoked_or_missing),
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
                MediaCatalogResult.RefreshRequired -> CenteredState(modifier) {
                    Text(
                        stringResource(R.string.media_catalog_refresh_required),
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                }
                MediaCatalogResult.QueryFailed -> CenteredState(modifier) {
                    Text(
                        stringResource(R.string.media_catalog_failed),
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
                is MediaCatalogResult.Available -> CenteredState(modifier) {
                    Text(stringResource(R.string.local_ai_no_results))
                }
            }
        }
        is LocalAiGalleryContent.Results -> {
            MediaGrid(
                items = aiContent.items,
                thumbnailLoader = thumbnailLoader,
                catalogLimit = catalogLimit,
                onSelectItem = onSelectLocalAiResult,
                gridState = gridState,
                semanticMode = true,
                nextPageToken = null,
                previousPageToken = null,
                loadingMore = false,
                pageFailed = false,
                onLoadNextPage = {},
                onLoadPreviousPage = {},
                catalogSort = catalogSort,
                catalogFilter = catalogFilter,
                totalCount = aiContent.items.size,
                loadedStartIndex = 0,
                catalogJump = CatalogJump.NONE,
                catalogJumpSequence = 0,
                appliedCatalogJumpSequence = 0,
                onCatalogJumpApplied = {},
                onCatalogQueryChange = { _, _ -> },
                onJumpToCatalogStart = {},
                onJumpToCatalogEnd = {},
                modifier = modifier,
            )
        }
        LocalAiGalleryContent.Gallery -> {
            if (localAiEnabled) {
                val message = when {
                    !permission.fullImageAccess && !permission.selectedVisualAccess ->
                        R.string.local_ai_photo_permission_required
                    !localAiState.modelCanRun -> R.string.local_ai_search_model_required
                    localAiState.indexedCount == 0 -> R.string.local_ai_search_index_required
                    queryEmpty -> R.string.local_ai_search_prompt
                    else -> R.string.local_ai_search_submit_prompt
                }
                CenteredState(modifier) {
                    Text(stringResource(message), textAlign = TextAlign.Center)
                }
            } else if (!permission.canReadVisualMedia) {
                CenteredState(modifier) {
                    Text(stringResource(R.string.media_permission_required))
                }
            } else if (loading) {
                CenteredState(modifier) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.media_catalog_loading))
                }
            } else {
                when (result) {
                    null -> CenteredState(modifier) {
                        Text(stringResource(R.string.media_catalog_not_started))
                    }
                    MediaCatalogResult.PermissionRequired -> CenteredState(modifier) {
                        Text(stringResource(R.string.media_permission_required))
                    }
                    MediaCatalogResult.AccessRevokedOrMissing -> CenteredState(modifier) {
                        Text(
                            stringResource(R.string.media_access_revoked_or_missing),
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }
                    MediaCatalogResult.RefreshRequired -> CenteredState(modifier) {
                        Text(
                            stringResource(R.string.media_catalog_refresh_required),
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    MediaCatalogResult.QueryFailed -> CenteredState(modifier) {
                        Text(
                            stringResource(R.string.media_catalog_failed),
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }
                    is MediaCatalogResult.Available -> {
                        MediaGrid(
                            items = result.items,
                            thumbnailLoader = thumbnailLoader,
                            catalogLimit = catalogLimit,
                            onSelectItem = onSelectItem,
                            gridState = gridState,
                            semanticMode = false,
                            nextPageToken = result.nextPageToken,
                            previousPageToken = result.previousPageToken,
                            loadingMore = loadingMore,
                            pageFailed = pageFailed,
                            onLoadNextPage = onLoadNextPage,
                            onLoadPreviousPage = onLoadPreviousPage,
                            catalogSort = catalogSort,
                            catalogFilter = catalogFilter,
                            totalCount = result.totalCount ?: result.items.size,
                            loadedStartIndex = result.loadedStartIndex,
                            catalogJump = catalogJump,
                            catalogJumpSequence = catalogJumpSequence,
                            appliedCatalogJumpSequence = appliedCatalogJumpSequence,
                            onCatalogJumpApplied = onCatalogJumpApplied,
                            onCatalogQueryChange = onCatalogQueryChange,
                            onJumpToCatalogStart = onJumpToCatalogStart,
                            onJumpToCatalogEnd = onJumpToCatalogEnd,
                            modifier = modifier,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaGrid(
    items: List<MediaCatalogItem>,
    thumbnailLoader: MediaThumbnailLoader,
    catalogLimit: Int,
    onSelectItem: (MediaCatalogItem) -> Unit,
    gridState: LazyGridState,
    semanticMode: Boolean,
    nextPageToken: MediaCatalogPageToken?,
    previousPageToken: MediaCatalogPageToken?,
    loadingMore: Boolean,
    pageFailed: Boolean,
    onLoadNextPage: () -> Unit,
    onLoadPreviousPage: () -> Unit,
    catalogSort: MediaCatalogSort,
    catalogFilter: MediaCatalogFilter,
    totalCount: Int,
    loadedStartIndex: Int,
    catalogJump: CatalogJump,
    catalogJumpSequence: Long,
    appliedCatalogJumpSequence: Long,
    onCatalogJumpApplied: (Long) -> Unit,
    onCatalogQueryChange: (MediaCatalogSort, MediaCatalogFilter) -> Unit,
    onJumpToCatalogStart: () -> Unit,
    onJumpToCatalogEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleItems = items
    val globalIndexByKey = remember(visibleItems, loadedStartIndex) {
        GalleryPresentation.globalPositionByStableKey(visibleItems, loadedStartIndex)
    }
    val visibleGlobalRange by remember(gridState, globalIndexByKey) {
        derivedStateOf {
            GalleryPresentation.visibleGlobalRange(
                visibleKeys = gridState.layoutInfo.visibleItemsInfo.map { it.key },
                globalPositionByStableKey = globalIndexByKey,
            )
        }
    }
    val jumpTargetIndex = GalleryPresentation.catalogJumpTargetIndex(
        jump = catalogJump,
        sequence = catalogJumpSequence,
        appliedSequence = appliedCatalogJumpSequence,
        itemCount = visibleItems.size,
        semanticMode = semanticMode,
        hasPreviousPage = previousPageToken != null,
    )
    LaunchedEffect(catalogJumpSequence, jumpTargetIndex) {
        if (jumpTargetIndex != null) {
            gridState.scrollToItem(jumpTargetIndex)
            if (catalogJump == CatalogJump.END) {
                // A square final row may extend below a short viewport.
                gridState.scrollBy(gridState.layoutInfo.viewportSize.width.toFloat())
            }
            onCatalogJumpApplied(catalogJumpSequence)
        }
    }
    Column(modifier = modifier.fillMaxSize()) {
        if (!semanticMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MediaCatalogFilter.entries.forEach { option ->
                    FilterChip(
                        modifier = Modifier.weight(1f),
                        selected = catalogFilter == option,
                        onClick = { onCatalogQueryChange(catalogSort, option) },
                        label = {
                            Text(
                                when (option) {
                                    MediaCatalogFilter.ALL -> stringResource(R.string.gallery_filter_all)
                                    MediaCatalogFilter.IMAGES -> stringResource(R.string.gallery_filter_images)
                                    MediaCatalogFilter.VIDEOS -> stringResource(R.string.gallery_filter_videos)
                                },
                            )
                        },
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            if (semanticMode) {
                Text(
                    stringResource(R.string.local_ai_result_count, visibleItems.size),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(
                    stringResource(R.string.media_catalog_position_summary, totalCount, visibleItems.size),
                    style = MaterialTheme.typography.bodyMedium,
                )
                val rangeLabel = visibleGlobalRange?.let { "${it.first}–${it.last}" } ?: "—"
                Text(
                    stringResource(R.string.media_catalog_visible_range, rangeLabel),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (!semanticMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val nextSort = if (catalogSort == MediaCatalogSort.NEWEST_FIRST) {
                            MediaCatalogSort.OLDEST_FIRST
                        } else {
                            MediaCatalogSort.NEWEST_FIRST
                        }
                        onCatalogQueryChange(nextSort, catalogFilter)
                    },
                ) {
                    Text(
                        if (catalogSort == MediaCatalogSort.NEWEST_FIRST) {
                            stringResource(R.string.gallery_sort_newest)
                        } else {
                            stringResource(R.string.gallery_sort_oldest)
                        },
                    )
                }
                TextButton(
                    modifier = Modifier.weight(1f),
                    enabled = !loadingMore,
                    onClick = onJumpToCatalogStart,
                ) { Text(stringResource(R.string.gallery_jump_start)) }
                TextButton(
                    modifier = Modifier.weight(1f),
                    enabled = !loadingMore,
                    onClick = onJumpToCatalogEnd,
                ) { Text(stringResource(R.string.gallery_jump_end)) }
            }
        }
        val emptyState = GalleryPresentation.emptyState(
            items = visibleItems,
            hasPreviousPage = previousPageToken != null,
            hasNextPage = nextPageToken != null,
            filter = catalogFilter,
        )
        if (emptyState != GalleryEmptyState.NONE) {
            CenteredState(Modifier.weight(1f)) {
                Text(
                    stringResource(
                        when (emptyState) {
                            GalleryEmptyState.CATALOG_EMPTY -> R.string.media_catalog_empty
                            GalleryEmptyState.FILTER_EMPTY -> R.string.gallery_filter_empty
                            GalleryEmptyState.NONE -> error("Unreachable empty state")
                        },
                    ),
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = gridState,
                contentPadding = PaddingValues(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!semanticMode && previousPageToken != null) {
                    item(
                        key = "catalog-previous-page",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        CatalogPreviousPageHeader(
                            pageToken = previousPageToken,
                            loading = loadingMore,
                            failed = pageFailed,
                            autoLoad = appliedCatalogJumpSequence == catalogJumpSequence,
                            onLoadPreviousPage = onLoadPreviousPage,
                        )
                    }
                }
                items(visibleItems, key = MediaCatalogItem::catalogStableKey) { item ->
                    MediaGridCell(item, thumbnailLoader, onSelectItem)
                }
                if (!semanticMode && nextPageToken != null) {
                    item(
                        key = "catalog-next-page",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        CatalogNextPageFooter(
                            pageToken = nextPageToken,
                            loading = loadingMore,
                            failed = pageFailed,
                            onLoadNextPage = onLoadNextPage,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogPreviousPageHeader(
    pageToken: MediaCatalogPageToken,
    loading: Boolean,
    failed: Boolean,
    autoLoad: Boolean,
    onLoadPreviousPage: () -> Unit,
) {
    LaunchedEffect(pageToken, loading, failed, autoLoad) {
        if (autoLoad && !loading && !failed) onLoadPreviousPage()
    }
    CatalogPageProgress(loading, failed, onLoadPreviousPage)
}

@Composable
private fun CatalogNextPageFooter(
    pageToken: MediaCatalogPageToken,
    loading: Boolean,
    failed: Boolean,
    onLoadNextPage: () -> Unit,
) {
    LaunchedEffect(pageToken, loading, failed) {
        if (!loading && !failed) onLoadNextPage()
    }
    CatalogPageProgress(loading, failed, onLoadNextPage)
}

@Composable
private fun CatalogPageProgress(
    loading: Boolean,
    failed: Boolean,
    retry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            loading -> {
                CircularProgressIndicator()
                Text(stringResource(R.string.media_catalog_loading_more))
            }
            failed -> {
                Text(
                    stringResource(R.string.media_catalog_load_more_failed),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = retry) {
                    Text(stringResource(R.string.media_catalog_retry_more))
                }
            }
        }
    }
}

@Composable
internal fun MediaGridCell(
    item: MediaCatalogItem,
    thumbnailLoader: MediaThumbnailLoader,
    onSelectItem: (MediaCatalogItem) -> Unit,
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button) { onSelectItem(item) },
    ) {
        AsyncThumbnail(
            contentUri = item.contentUri,
            loader = thumbnailLoader,
            requestedEdge = GRID_THUMBNAIL_EDGE,
            contentDescription = item.displayName,
            modifier = Modifier.fillMaxSize(),
        )
        if (item.kind == MediaKind.VIDEO) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.65f),
            ) {
                Text(
                    text = "▶",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    color = Color.White,
                )
            }
        }
        Text(
            text = item.displayName,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun MediaViewer(
    item: MediaCatalogItem,
    thumbnailLoader: MediaThumbnailLoader,
    onBack: () -> Unit,
    onEditPhotoCategories: ((MediaCatalogItem) -> Unit)? = null,
    onMoveSelectedItem: ((MediaCatalogItem) -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.gallery_back), color = Color.White)
            }
            Text(
                text = item.displayName,
                modifier = Modifier.weight(1f),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.kind == MediaKind.IMAGE && onEditPhotoCategories != null) {
            TextButton(
                modifier = Modifier.align(Alignment.End).padding(horizontal = 8.dp),
                onClick = { onEditPhotoCategories(item) },
            ) {
                Text(stringResource(R.string.photo_categories_action), color = Color.White)
            }
        }
        if (onMoveSelectedItem != null) {
            TextButton(
                modifier = Modifier.align(Alignment.End).padding(horizontal = 8.dp),
                onClick = { onMoveSelectedItem(item) },
            ) { Text("Sentetik taşıma deneyini aç", color = Color.White) }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            if (item.kind == MediaKind.IMAGE) {
                AsyncThumbnail(
                    contentUri = item.contentUri,
                    loader = thumbnailLoader,
                    requestedEdge = VIEWER_THUMBNAIL_EDGE,
                    contentDescription = item.displayName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    showFailureText = true,
                )
            } else {
                ReadOnlyVideoPlayer(item)
            }
        }
        Text(
            text = item.modifiedDateText(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            color = Color.White,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
internal fun AsyncThumbnail(
    contentUri: String,
    loader: MediaThumbnailLoader,
    requestedEdge: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    showFailureText: Boolean = false,
) {
    var result by remember(contentUri, requestedEdge) {
        mutableStateOf<ThumbnailLoadResult?>(null)
    }
    DisposableEffect(loader, contentUri, requestedEdge) {
        result = null
        val request = loader.load(contentUri, requestedEdge, requestedEdge) { loaded ->
            result = loaded
        }
        onDispose { request.cancel() }
    }
    val loaded = result
    if (loaded is ThumbnailLoadResult.Success) {
        Image(
            bitmap = loaded.bitmap.asImageBitmap(),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            when {
                loaded == null -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
                loaded is ThumbnailLoadResult.Failure &&
                    loaded.reason == ThumbnailFailure.CANCELLED -> Unit
                showFailureText -> Text(
                    thumbnailFailureText((loaded as ThumbnailLoadResult.Failure).reason),
                    modifier = Modifier.padding(16.dp),
                    textAlign = TextAlign.Center,
                )
                else -> Text(
                    thumbnailFailureText((loaded as ThumbnailLoadResult.Failure).reason),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun thumbnailFailureText(reason: ThumbnailFailure): String = when (reason) {
    ThumbnailFailure.INVALID_REQUEST -> stringResource(R.string.gallery_media_reference_invalid)
    ThumbnailFailure.ACCESS_DENIED -> stringResource(R.string.gallery_media_unavailable)
    ThumbnailFailure.IO_ERROR -> stringResource(R.string.gallery_media_read_failed)
    ThumbnailFailure.DECODE_ERROR -> stringResource(R.string.gallery_media_decode_failed)
    ThumbnailFailure.CANCELLED -> ""
}

@Composable
@SuppressLint("UseKtx") // The project intentionally has no direct core-ktx dependency.
private fun ReadOnlyVideoPlayer(item: MediaCatalogItem) {
    val uri = remember(item.contentUri) { Uri.parse(item.contentUri) }
    var failed by remember(item.contentUri) { mutableStateOf(false) }
    if (uri.scheme != ContentResolver.SCHEME_CONTENT || failed) {
        Text(
            stringResource(R.string.gallery_media_unavailable),
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        return
    }
    val context = LocalContext.current
    val videoView = remember(item.contentUri) {
        VideoView(context).apply {
            val controls = MediaController(context)
            controls.setAnchorView(this)
            setMediaController(controls)
            setOnPreparedListener { player ->
                player.isLooping = false
                seekTo(1)
            }
            setOnErrorListener { _, _, _ ->
                failed = true
                true
            }
            setVideoURI(uri)
        }
    }
    DisposableEffect(videoView) {
        onDispose { videoView.stopPlayback() }
    }
    AndroidView(
        factory = { videoView },
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(),
    )
}

@Composable
private fun CenteredState(
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        content = content,
    )
}

@Composable
private fun StatusMessage(text: String, color: Color) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = color,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(text, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun MediaPermissionSnapshot.shortScopeText(): String = when (scope) {
    MediaPermissionScope.NONE -> stringResource(R.string.media_scope_none_short)
    MediaPermissionScope.SELECTED -> stringResource(R.string.media_scope_selected_short)
    MediaPermissionScope.IMAGES_ONLY -> stringResource(R.string.media_scope_images_short)
    MediaPermissionScope.VIDEOS_ONLY -> stringResource(R.string.media_scope_videos_short)
    MediaPermissionScope.MIXED -> stringResource(R.string.media_scope_mixed_short)
    MediaPermissionScope.FULL -> stringResource(R.string.media_scope_full_short)
}

@Composable
private fun MediaPermissionSnapshot.detailText(): String = stringResource(
    R.string.media_scope_detail,
    fullImageAccess.yesNoText(),
    fullVideoAccess.yesNoText(),
    selectedVisualAccess.yesNoText(),
)

@Composable
private fun Boolean.yesNoText(): String = if (this) {
    stringResource(R.string.yes)
} else {
    stringResource(R.string.no)
}

@Composable
private fun MediaPermissionChange.messageText(): String = when (this) {
    MediaPermissionChange.INITIAL,
    MediaPermissionChange.UNCHANGED,
    -> ""
    MediaPermissionChange.GRANTED -> stringResource(R.string.media_permission_granted)
    MediaPermissionChange.REVOKED -> stringResource(R.string.media_permission_revoked)
    MediaPermissionChange.SCOPE_CHANGED -> stringResource(R.string.media_permission_changed)
}

private fun MediaCatalogItem.modifiedDateText(): String = DateFormat.getDateTimeInstance(
    DateFormat.MEDIUM,
    DateFormat.SHORT,
).format(Date(modifiedEpochSeconds * 1_000))

private const val GRID_THUMBNAIL_EDGE = 320
private const val VIEWER_THUMBNAIL_EDGE = 1_600
