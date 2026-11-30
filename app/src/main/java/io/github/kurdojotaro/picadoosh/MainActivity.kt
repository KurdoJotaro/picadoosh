package io.github.kurdojotaro.picadoosh

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.kurdojotaro.picadoosh.core.contracts.AppLaunchContract
import io.github.kurdojotaro.picadoosh.core.contracts.AppDestination
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogCountResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionChange
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.storage.AndroidMediaPermissionReader
import io.github.kurdojotaro.picadoosh.core.storage.AndroidReadOnlyMediaCatalog
import io.github.kurdojotaro.picadoosh.core.storage.SQLiteUserCategoryStore
import io.github.kurdojotaro.picadoosh.feature.ai.AtomicVectorIndexFile
import io.github.kurdojotaro.picadoosh.feature.ai.CategorySuggestionEngine
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingGemma2ProductConfig
import io.github.kurdojotaro.picadoosh.ui.PicadooshApp
import io.github.kurdojotaro.picadoosh.ui.theme.PicadooshTheme
import java.io.File
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val backgroundExecutor = Executors.newSingleThreadExecutor()
    private val categoryCatalogExecutor = Executors.newSingleThreadExecutor()
    private val catalogRequestGate = CatalogRequestGate()
    private val categoryCatalogRequestGate = CatalogRequestGate()
    private val aiViewerRequestGate = CatalogRequestGate()
    private val permissionReader by lazy { AndroidMediaPermissionReader(this) }
    private val appStatusStore by lazy { AppStatusStore(this) }
    private val mediaCatalog by lazy { AndroidReadOnlyMediaCatalog(this, contentResolver) }
    private val indexCandidateSource by lazy {
        MediaCatalogIndexCandidateSource(mediaCatalog, permissionReader::readCurrent)
    }
    private val categoryCatalogSource by lazy {
        MediaCatalogCategorySource(mediaCatalog, permissionReader::readCurrent)
    }
    private val thumbnailLoaderDelegate = lazy { MediaThumbnailLoader(contentResolver) }
    private val thumbnailLoader by thumbnailLoaderDelegate
    private val vectorIndexStore by lazy {
        AtomicVectorIndexFile(
            file = File(noBackupFilesDir, "ai/embeddinggemma2-256.index"),
            vectorSpaceId = EmbeddingGemma2ProductConfig.manifest.vectorSpaceId,
            dimension = EmbeddingGemma2ProductConfig.EMBEDDING_DIMENSION,
        )
    }
    private val localAiControllerDelegate = lazy {
        LocalAiSearchController(
            context = this,
            contentResolver = contentResolver,
            permissionProvider = permissionReader::readCurrent,
            readabilityProvider = mediaCatalog::checkReadability,
            postToMain = { action -> runOnUiThread { if (!isDestroyed) action() } },
            publishState = ::publishLocalAiState,
            indexStore = vectorIndexStore,
        )
    }
    private val localAiController by localAiControllerDelegate
    private val categoryControllerDelegate = lazy {
        CategoryController(
            store = SQLiteUserCategoryStore(this),
            suggestionEngine = CategorySuggestionEngine(vectorIndexStore),
            vectorSpaceId = vectorIndexStore.vectorSpaceId,
            postToMain = { action -> runOnUiThread { if (!isDestroyed) action() } },
            publishState = { categoryState = it },
            isCurrentPhoto = { item ->
                val permission = permissionReader.readCurrent()
                (permission.fullImageAccess || permission.selectedVisualAccess) &&
                    mediaCatalog.isCurrentReadableImage(item) &&
                    permissionReader.readCurrent() == permission
            },
            publishPhotoEditor = { photoCategoryEditor = it },
        )
    }
    private val categoryController by categoryControllerDelegate
    private val backupControllerDelegate = lazy {
        val backupStore = SQLiteUserCategoryStore(this)
        BackupController(
            store = backupStore,
            restoreTarget = backupStore,
            documentStore = AndroidBackupDocumentStore(contentResolver),
            mediaIdentityResolver = AndroidBackupMediaIdentityResolver(
                contentResolver = contentResolver,
                permissionProvider = permissionReader::readCurrent,
                inventoryProvider = categoryCatalogSource::enumerate,
            ),
            installationIdProvider = InstallationIdentityStore(this)::getOrCreate,
            publishState = { next ->
                runOnUiThread {
                    if (!isDestroyed) {
                        backupState = next
                        publishAppStatus()
                    }
                }
            },
            onRestoreApplied = {
                runOnUiThread {
                    if (!isDestroyed && categoryControllerDelegate.isInitialized()) {
                        categoryController.refreshCurrentCatalog()
                    }
                }
            },
        )
    }
    private val backupController by backupControllerDelegate
    private var permissionInitialized = false
    private var permission by mutableStateOf(MediaPermissionSnapshot())
    private var permissionChange by mutableStateOf(MediaPermissionChange.INITIAL)
    private var catalogResult by mutableStateOf<MediaCatalogResult?>(null)
    private var catalogLoading by mutableStateOf(false)
    private var catalogLoadingMore by mutableStateOf(false)
    private var catalogPageFailed by mutableStateOf(false)
    private var catalogSort by mutableStateOf(MediaCatalogSort.NEWEST_FIRST)
    private var catalogFilter by mutableStateOf(MediaCatalogFilter.ALL)
    private var catalogJump by mutableStateOf(CatalogJump.NONE)
    private var catalogJumpSequence by mutableStateOf(0L)
    private var catalogCollection: CatalogCollection? = null
    private var selectedMedia by mutableStateOf<MediaCatalogItem?>(null)
    private var localAiState by mutableStateOf(LocalAiSearchUiState())
    private var categoryState by mutableStateOf(CategoryUiState())
    private var photoCategoryEditor by mutableStateOf<PhotoCategoryEditor?>(null)
    private var backupState by mutableStateOf(BackupUiState())
    private var diagnosticStatus by mutableStateOf(AppStatusSnapshot())
    private var diagnosticEvents by mutableStateOf(emptyList<DiagnosticEvent>())
    private var widgetPinSupported by mutableStateOf(false)
    private var requestedDestination by mutableStateOf<AppDestination?>(null)
    private var destinationRequestSequence by mutableStateOf(0L)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        invalidateCatalogRequests()
        refreshPermissionState()
    }

    private val createBackupDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE),
    ) { uri ->
        if (uri == null) backupController.cancelPendingAction() else {
            backupController.exportTo(uri.toString())
        }
    }

    private val openBackupDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) backupController.cancelPendingAction() else {
            backupController.previewRestore(uri.toString())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        diagnosticStatus = appStatusStore.read()
        diagnosticEvents = appStatusStore.recentEvents()
        widgetPinSupported = AppWidgetManager.getInstance(this).isRequestPinAppWidgetSupported
        handleWidgetIntent(intent)
        catalogSort = savedInstanceState?.getString(STATE_CATALOG_SORT)
            ?.let { value -> runCatching { MediaCatalogSort.valueOf(value) }.getOrNull() }
            ?: MediaCatalogSort.NEWEST_FIRST
        catalogFilter = savedInstanceState?.getString(STATE_CATALOG_FILTER)
            ?.let { value -> runCatching { MediaCatalogFilter.valueOf(value) }.getOrNull() }
            ?: MediaCatalogFilter.ALL
        refreshPermissionState()
        categoryController.invalidateCatalog()
        setContent {
            PicadooshTheme {
                PicadooshApp(
                    initialDestination = AppLaunchContract.initialDestination,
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
                    selectedItem = selectedMedia,
                    thumbnailLoader = thumbnailLoader,
                    catalogLimit = CATALOG_PAGE_SIZE,
                    onRequestPermission = ::requestMediaPermission,
                    onRefreshCatalog = ::refreshCatalog,
                    onLoadNextCatalogPage = ::loadNextCatalogPage,
                    onLoadPreviousCatalogPage = ::loadPreviousCatalogPage,
                    onCatalogQueryChange = ::changeCatalogQuery,
                    onJumpToCatalogStart = ::jumpToCatalogStart,
                    onJumpToCatalogEnd = ::jumpToCatalogEnd,
                    onSelectItem = { selectedMedia = it },
                    onCloseViewer = {
                        aiViewerRequestGate.invalidate()
                        categoryController.closePhotoEditor()
                        selectedMedia = null
                    },
                    localAiState = localAiState,
                    onVerifyLocalAiModel = { localAiController.verifyModelByUser() },
                    onStartLocalAiIndex = {
                        localAiController.startIndexingByUser(::enumerateIndexCandidates)
                    },
                    onPauseLocalAiIndex = { localAiController.pauseByUser() },
                    onResumeLocalAiIndex = { localAiController.resumeByUser() },
                    onCancelLocalAiWork = { localAiController.cancelByUser() },
                    onClearLocalAiResults = { localAiController.clearSearchResultsByUser() },
                    onLocalAiSearch = { query ->
                        localAiController.searchByUser(query, ::enumerateSearchCandidates)
                    },
                    onSelectLocalAiResult = ::openLocalAiResult,
                    categoryState = categoryState,
                    photoCategoryEditor = photoCategoryEditor,
                    onOpenPhotoCategoryEditor = categoryController::openPhotoEditor,
                    onClosePhotoCategoryEditor = categoryController::closePhotoEditor,
                    onSavePhotoCategories = categoryController::savePhotoCategories,
                    onCreateCategory = categoryController::createCategory,
                    onAcceptCategorySuggestion = categoryController::accept,
                    onRejectCategorySuggestion = categoryController::reject,
                    onAcceptSelectedCategorySuggestions = categoryController::acceptSelected,
                    onRejectSelectedCategorySuggestions = categoryController::rejectSelected,
                    backupState = backupState,
                    onCreateBackup = { password, confirmation ->
                        if (backupController.prepareExport(password, confirmation)) {
                            createBackupDocumentLauncher.launch(BACKUP_FILE_NAME)
                        }
                    },
                    onChooseBackupToRestore = { password ->
                        if (backupController.prepareRestore(password)) {
                            openBackupDocumentLauncher.launch(
                                arrayOf(BACKUP_MIME_TYPE, "application/octet-stream"),
                            )
                        }
                    },
                    onConfirmBackupRestore = backupController::confirmRestore,
                    onCancelBackupAction = backupController::cancelPendingAction,
                    onDismissBackupStatus = backupController::dismissStatus,
                    diagnosticStatus = diagnosticStatus,
                    diagnosticEvents = diagnosticEvents,
                    widgetPinSupported = widgetPinSupported,
                    onPinWidget = ::pinWidget,
                    requestedDestination = requestedDestination,
                    destinationRequestSequence = destinationRequestSequence,
                    onDestinationRequestConsumed = { sequence ->
                        if (destinationRequestSequence == sequence) requestedDestination = null
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        invalidateCatalogRequests()
        refreshPermissionState()
    }

    override fun onDestroy() {
        catalogRequestGate.invalidate()
        categoryCatalogRequestGate.invalidate()
        aiViewerRequestGate.invalidate()
        backgroundExecutor.shutdownNow()
        categoryCatalogExecutor.shutdownNow()
        if (thumbnailLoaderDelegate.isInitialized()) thumbnailLoader.close()
        if (localAiControllerDelegate.isInitialized()) localAiController.close()
        if (categoryControllerDelegate.isInitialized()) categoryController.close()
        if (backupControllerDelegate.isInitialized()) backupController.close()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_CATALOG_SORT, catalogSort.name)
        outState.putString(STATE_CATALOG_FILTER, catalogFilter.name)
        super.onSaveInstanceState(outState)
    }

    private fun requestMediaPermission() {
        invalidateCatalogRequests()
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            ),
        )
    }

    private fun invalidateCatalogRequests() {
        catalogRequestGate.invalidate()
        categoryCatalogRequestGate.invalidate()
        aiViewerRequestGate.invalidate()
        catalogLoading = false
        catalogLoadingMore = false
        catalogPageFailed = false
        catalogCollection = null
        selectedMedia = null
        if (thumbnailLoaderDelegate.isInitialized()) thumbnailLoader.invalidate()
        if (localAiControllerDelegate.isInitialized()) localAiController.invalidateCatalog()
        if (categoryControllerDelegate.isInitialized()) categoryController.invalidateCatalog()
        if (catalogResult is MediaCatalogResult.Available) {
            catalogResult = MediaCatalogResult.RefreshRequired
        }
        publishAppStatus()
    }

    private fun refreshPermissionState() {
        val current = permissionReader.readCurrent()
        val change = current.changeFrom(permission.takeIf { permissionInitialized })
        if (permissionInitialized && change != MediaPermissionChange.UNCHANGED) {
            permissionChange = change
            catalogResult = null
        }
        permission = current
        permissionInitialized = true
        publishAppStatus()
    }

    private fun refreshCatalog() {
        if (localAiControllerDelegate.isInitialized()) localAiController.clearSearchResultsByUser()
        requestCatalogPage(token = null, mode = CatalogLoadMode.START)
        requestCategoryCatalog()
    }

    private fun loadNextCatalogPage() {
        if (catalogLoading || catalogLoadingMore) return
        val nextPageToken = catalogCollection?.nextPageToken ?: return
        requestCatalogPage(token = nextPageToken, mode = CatalogLoadMode.APPEND)
    }

    private fun loadPreviousCatalogPage() {
        if (catalogLoading || catalogLoadingMore) return
        val previousPageToken = catalogCollection?.previousPageToken ?: return
        requestCatalogPage(token = previousPageToken, mode = CatalogLoadMode.PREPEND)
    }

    private fun changeCatalogQuery(sort: MediaCatalogSort, filter: MediaCatalogFilter) {
        if (catalogSort == sort && catalogFilter == filter) return
        catalogRequestGate.invalidate()
        catalogSort = sort
        catalogFilter = filter
        catalogCollection = null
        catalogResult = null
        selectedMedia = null
        requestCatalogPage(token = null, mode = CatalogLoadMode.START)
    }

    private fun jumpToCatalogStart() {
        if (catalogLoading || catalogLoadingMore) return
        requestCatalogPage(token = null, mode = CatalogLoadMode.START)
    }

    private fun jumpToCatalogEnd() {
        if (catalogLoading || catalogLoadingMore) return
        requestCatalogPage(token = null, mode = CatalogLoadMode.END)
    }

    private fun requestCatalogPage(
        token: MediaCatalogPageToken?,
        mode: CatalogLoadMode,
    ) {
        val requestGeneration = catalogRequestGate.beginRequest()
        val permissionAtStart = permissionReader.readCurrent()
        permission = permissionAtStart
        if (!permissionAtStart.canReadVisualMedia) {
            catalogLoading = false
            catalogLoadingMore = false
            catalogPageFailed = false
            catalogResult = MediaCatalogResult.PermissionRequired
            publishAppStatus()
            return
        }

        catalogPageFailed = false
        if (mode == CatalogLoadMode.APPEND || mode == CatalogLoadMode.PREPEND) {
            catalogLoadingMore = true
        } else {
            catalogLoading = true
        }
        publishAppStatus()
        val displaySort = catalogSort
        val requestedSort = when (mode) {
            CatalogLoadMode.END -> displaySort.opposite()
            CatalogLoadMode.PREPEND -> displaySort.opposite()
            else -> displaySort
        }
        val requestedFilter = catalogFilter
        val collectionAtStart = catalogCollection
        backgroundExecutor.execute {
            val countResult = if (mode == CatalogLoadMode.START || mode == CatalogLoadMode.END) {
                mediaCatalog.countVisibleMedia(permissionAtStart, requestedFilter)
            } else {
                null
            }
            val result = if (countResult == null || countResult is MediaCatalogCountResult.Available) {
                mediaCatalog.readVisibleMedia(
                    permission = permissionAtStart,
                    limit = CATALOG_PAGE_SIZE,
                    after = token,
                    sort = requestedSort,
                    filter = requestedFilter,
                )
            } else {
                countResult.toCatalogResult()
            }
            val nextCollection = (result as? MediaCatalogResult.Available)?.let { available ->
                try {
                    when (mode) {
                        CatalogLoadMode.START -> CatalogCollection.fromStart(
                            result = available,
                            count = requireNotNull(
                                countResult as? MediaCatalogCountResult.Available,
                            ),
                            sort = displaySort,
                            filter = requestedFilter,
                        )
                        CatalogLoadMode.END -> CatalogCollection.fromEnd(
                            oppositeResult = available,
                            count = requireNotNull(
                                countResult as? MediaCatalogCountResult.Available,
                            ),
                            sort = displaySort,
                            filter = requestedFilter,
                        )
                        CatalogLoadMode.APPEND -> {
                            if (collectionAtStart == null || token == null) {
                                null
                            } else {
                                collectionAtStart.append(token, available)
                            }
                        }
                        CatalogLoadMode.PREPEND -> {
                            if (collectionAtStart == null || token == null) {
                                null
                            } else {
                                collectionAtStart.prepend(token, available)
                            }
                        }
                    }
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                catalogRequestGate.publishIfCurrent(requestGeneration) {
                    val permissionAfterQuery = permissionReader.readCurrent()
                    if (permissionAfterQuery != permissionAtStart) {
                        permissionChange = permissionAfterQuery.changeFrom(permissionAtStart)
                        permission = permissionAfterQuery
                        catalogResult = MediaCatalogResult.AccessRevokedOrMissing
                    } else if (
                        (mode == CatalogLoadMode.APPEND || mode == CatalogLoadMode.PREPEND) &&
                        result == MediaCatalogResult.QueryFailed
                    ) {
                        catalogPageFailed = true
                    } else if (result is MediaCatalogResult.Available) {
                        if (nextCollection == null) {
                            catalogResult = MediaCatalogResult.RefreshRequired
                        } else {
                            catalogCollection = nextCollection
                            catalogResult = nextCollection.asResult(CATALOG_PAGE_SIZE)
                            if (mode == CatalogLoadMode.START || mode == CatalogLoadMode.END) {
                                catalogJump = if (mode == CatalogLoadMode.END) {
                                    CatalogJump.END
                                } else {
                                    CatalogJump.START
                                }
                                catalogJumpSequence += 1
                            }
                        }
                    } else {
                        if (mode == CatalogLoadMode.START || mode == CatalogLoadMode.END) {
                            catalogCollection = null
                        }
                        catalogResult = result
                    }
                    catalogLoading = false
                    catalogLoadingMore = false
                    publishAppStatus()
                }
            }
        }
    }

    private fun enumerateIndexCandidates(
        permissionAtStart: MediaPermissionSnapshot,
        isCancelled: () -> Boolean,
    ): IndexCandidateInventoryResult = indexCandidateSource.enumerate(permissionAtStart, isCancelled)

    private fun openLocalAiResult(item: MediaCatalogItem) {
        val resultSet = localAiState.resultItems ?: return
        if (resultSet.none { it.item == item }) return
        val request = aiViewerRequestGate.beginRequest()
        val permissionAtStart = permissionReader.readCurrent()
        backgroundExecutor.execute {
            val available = (permissionAtStart.fullImageAccess || permissionAtStart.selectedVisualAccess) &&
                mediaCatalog.isCurrentReadableImage(item)
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                aiViewerRequestGate.publishIfCurrent(request) {
                    if (localAiState.resultItems !== resultSet) return@publishIfCurrent
                    if (available && permissionReader.readCurrent() == permissionAtStart) {
                        selectedMedia = item
                    } else {
                        localAiController.hideUnavailableSearchResult(item)
                    }
                }
            }
        }
    }

    private fun enumerateSearchCandidates(
        permissionAtStart: MediaPermissionSnapshot,
        indexedStableKeys: Set<String>,
        isCancelled: () -> Boolean,
    ): IndexCandidateInventoryResult = indexCandidateSource.enumerateIndexed(
        permissionAtStart,
        indexedStableKeys,
        isCancelled,
    )

    private fun requestCategoryCatalog() {
        val requestGeneration = categoryCatalogRequestGate.beginRequest()
        val permissionAtStart = permissionReader.readCurrent()
        if (!permissionAtStart.canReadVisualMedia) {
            categoryController.invalidateCatalog()
            return
        }
        categoryCatalogExecutor.execute {
            val result = categoryCatalogSource.enumerate(permissionAtStart) {
                Thread.currentThread().isInterrupted
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                categoryCatalogRequestGate.publishIfCurrent(requestGeneration) {
                    when (result) {
                        is CategoryCatalogInventoryResult.Complete ->
                            categoryController.refresh(result.items, isComplete = true)
                        CategoryCatalogInventoryResult.PermissionChanged ->
                            categoryController.invalidateCatalog()
                        CategoryCatalogInventoryResult.RefreshRequired ->
                            categoryController.reportCatalogFailure(
                                CategoryUiFailure.CATALOG_REFRESH_REQUIRED,
                            )
                        CategoryCatalogInventoryResult.QueryFailed ->
                            categoryController.reportCatalogFailure(
                                CategoryUiFailure.CATALOG_QUERY_FAILED,
                            )
                        CategoryCatalogInventoryResult.CapacityExceeded ->
                            categoryController.reportCatalogFailure(
                                CategoryUiFailure.CATALOG_CAPACITY_EXCEEDED,
                            )
                        CategoryCatalogInventoryResult.Cancelled -> Unit
                    }
                }
            }
        }
    }

    private fun publishLocalAiState(next: LocalAiSearchUiState) {
        val indexChanged = next.indexedCount != localAiState.indexedCount
        val completedIndexing = next.submittedQuery == null &&
            next.taskStatus == LocalAiTaskStatus.COMPLETED &&
            localAiState.taskStatus != LocalAiTaskStatus.COMPLETED
        localAiState = next
        publishAppStatus()
        if (indexChanged || completedIndexing) categoryController.refreshCurrentCatalog()
    }

    private fun publishAppStatus() {
        val published = appStatusStore.publish(
            buildAppStatusSnapshot(
                permission = permission,
                catalogResult = catalogResult,
                catalogLoading = catalogLoading || catalogLoadingMore,
                localAiState = localAiState,
                backupState = backupState,
            ),
        )
        diagnosticStatus = published
        diagnosticEvents = appStatusStore.recentEvents()
    }

    private fun pinWidget(kind: PicadooshWidgetKind): Boolean =
        PicadooshWidgetUpdater.requestPin(this, kind)

    private fun handleWidgetIntent(intent: Intent?) {
        if (intent?.action != ACTION_OPEN_FROM_WIDGET) return
        val destination = intent.getStringExtra(EXTRA_WIDGET_DESTINATION)
            ?.let { value -> AppDestination.entries.firstOrNull { it.name == value } }
            ?.takeIf { it == AppDestination.SETTINGS || it in AppNavigation.topLevelDestinations }
            ?: return
        requestedDestination = destination
        destinationRequestSequence += 1
        intent.removeExtra(EXTRA_WIDGET_DESTINATION)
    }

    private companion object {
        const val CATALOG_PAGE_SIZE = 200
        const val STATE_CATALOG_SORT = "catalog.sort"
        const val STATE_CATALOG_FILTER = "catalog.filter"
        const val BACKUP_MIME_TYPE = "application/vnd.picadoosh.metadata-backup"
        const val BACKUP_FILE_NAME = "picadoosh-metadata-backup.picadoosh"
    }

    private enum class CatalogLoadMode { START, END, APPEND, PREPEND }
}

private fun MediaCatalogCountResult.toCatalogResult(): MediaCatalogResult = when (this) {
    is MediaCatalogCountResult.Available -> error("Available count is not a catalog failure")
    MediaCatalogCountResult.PermissionRequired -> MediaCatalogResult.PermissionRequired
    MediaCatalogCountResult.AccessRevokedOrMissing -> MediaCatalogResult.AccessRevokedOrMissing
    MediaCatalogCountResult.RefreshRequired -> MediaCatalogResult.RefreshRequired
    MediaCatalogCountResult.QueryFailed -> MediaCatalogResult.QueryFailed
}

enum class CatalogJump { NONE, START, END }
