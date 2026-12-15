package io.github.kurdojotaro.picadoosh

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.ApplicationInfo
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
import java.util.UUID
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
    private val productPreferences by lazy { ProductPreferenceStore(this) }
    private val productFilterCategoryStore by lazy { SQLiteUserCategoryStore(this) }
    private val productCatalogSource by lazy {
        MediaCatalogProductSource(
            mediaCatalog,
            productFilterCategoryStore,
            permissionReader::readCurrent,
        )
    }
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
            publishState = ::publishCategoryState,
            isCurrentPhoto = { item ->
                val permission = permissionReader.readCurrent()
                (permission.fullImageAccess || permission.selectedVisualAccess) &&
                    mediaCatalog.isCurrentReadableImage(item) &&
                    permissionReader.readCurrent() == permission
            },
            publishPhotoEditor = { photoCategoryEditor = it },
            onDurableDataChanged = {
                applicationContext.requestImportantAutomaticBackup()
                if (automaticBackupControllerDelegate.isInitialized()) {
                    automaticBackupController.refresh()
                }
            },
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
                applicationContext.requestImportantAutomaticBackup()
                runOnUiThread {
                    if (!isDestroyed && categoryControllerDelegate.isInitialized()) {
                        categoryController.refreshCurrentCatalog()
                    }
                }
            },
        )
    }
    private val backupController by backupControllerDelegate
    private val automaticBackupStoreDelegate = lazy { SQLiteUserCategoryStore(this) }
    private val automaticBackupStore by automaticBackupStoreDelegate
    private val automaticBackupControllerDelegate = lazy {
        val identityResolver = AndroidBackupMediaIdentityResolver(
            contentResolver = contentResolver,
            permissionProvider = permissionReader::readCurrent,
            inventoryProvider = categoryCatalogSource::enumerate,
        )
        AutomaticBackupController(
            stateStore = AndroidAutomaticBackupStateStore(this),
            keyVault = AndroidLocalBackupKeyVault(),
            treeStore = AndroidAutomaticBackupTreeStore(contentResolver),
            snapshotProvider = BackupSnapshotAssembler(
                automaticBackupStore,
                identityResolver,
                InstallationIdentityStore(this)::getOrCreate,
            )::assemble,
            scheduler = AutomaticBackupScheduler(this),
            publishState = { next ->
                runOnUiThread {
                    if (!isDestroyed) automaticBackupState = next
                }
            },
        )
    }
    private val automaticBackupController by automaticBackupControllerDelegate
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
    private var filteredCatalogSnapshot: FilteredCatalogSnapshot? = null
    private var selectedMedia by mutableStateOf<MediaCatalogItem?>(null)
    private var localAiState by mutableStateOf(LocalAiSearchUiState())
    private var categoryState by mutableStateOf(CategoryUiState())
    private var filterUiState by mutableStateOf(GalleryFilterUiState())
    private var scanScopeState by mutableStateOf(AiScanScopeUiState())
    private var photoCategoryEditor by mutableStateOf<PhotoCategoryEditor?>(null)
    private var backupState by mutableStateOf(BackupUiState())
    private var automaticBackupState by mutableStateOf(AutomaticBackupUiState())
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

    private val automaticBackupTreeLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) {
            automaticBackupController.cancelSetup()
        } else if (contentResolver.persistAutomaticBackupTree(uri)) {
            automaticBackupController.completeSetup(uri.toString())
        } else {
            automaticBackupController.cancelSetup()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        diagnosticStatus = appStatusStore.read()
        diagnosticEvents = appStatusStore.recentEvents()
        widgetPinSupported = AppWidgetManager.getInstance(this).isRequestPinAppWidgetSupported
        val activeCriteria = productPreferences.loadActiveCriteria()
        filterUiState = GalleryFilterUiState(
            criteria = activeCriteria,
            savedFilters = productPreferences.loadSavedFilters(),
        )
        scanScopeState = AiScanScopeUiState(scope = productPreferences.loadScanScope())
        catalogFilter = activeCriteria.mediaFilter
        handleWidgetIntent(intent)
        catalogSort = savedInstanceState?.getString(STATE_CATALOG_SORT)
            ?.let { value -> runCatching { MediaCatalogSort.valueOf(value) }.getOrNull() }
            ?: MediaCatalogSort.NEWEST_FIRST
        catalogFilter = savedInstanceState?.getString(STATE_CATALOG_FILTER)
            ?.let { value -> runCatching { MediaCatalogFilter.valueOf(value) }.getOrNull() }
            ?: activeCriteria.mediaFilter
        filterUiState = filterUiState.copy(
            criteria = filterUiState.criteria.copy(mediaFilter = catalogFilter),
        )
        refreshPermissionState()
        categoryController.invalidateCatalog()
        automaticBackupController.refresh()
        if (automaticBackupState.status.enabled) {
            AutomaticBackupScheduler(this).scheduleDaily()
        }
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
                    filterUiState = filterUiState,
                    onApplyGalleryFilter = ::applyGalleryFilter,
                    onSaveGalleryFilter = ::saveGalleryFilter,
                    onDeleteGalleryFilter = ::deleteGalleryFilter,
                    onJumpToCatalogStart = ::jumpToCatalogStart,
                    onJumpToCatalogEnd = ::jumpToCatalogEnd,
                    onSelectItem = { selectedMedia = it },
                    onCloseViewer = {
                        aiViewerRequestGate.invalidate()
                        categoryController.closePhotoEditor()
                        selectedMedia = null
                    },
                    onMoveSelectedItem = if (isSt01MoveEntryEnabled()) {
                        ::openSelectedSt01Fixture
                    } else null,
                    localAiState = localAiState,
                    scanScopeState = scanScopeState,
                    onUpdateScanScope = ::updateScanScope,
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
                    automaticBackupState = automaticBackupState,
                    onSetupAutomaticBackup = { password, confirmation ->
                        if (automaticBackupController.prepareSetup(password, confirmation)) {
                            automaticBackupTreeLauncher.launch(null)
                        }
                    },
                    onDisableAutomaticBackup = automaticBackupController::disable,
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

    /** Only the isolated ST-01 package can open the synthetic, exact-fixture test flow. */
    private fun openSelectedSt01Fixture(item: MediaCatalogItem) {
        if (!isSt01MoveEntryEnabled()) return
        startActivity(
            Intent().setClassName(
                packageName,
                "io.github.kurdojotaro.picadoosh.DeveloperToolsActivity",
            ).putExtra("selected_fixture_uri", item.contentUri)
                .putExtra("selected_fixture_key", item.kind.name),
        )
    }

    private fun isSt01MoveEntryEnabled(): Boolean = st01MoveEntryEnabled(
        packageName,
        applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
    )

    override fun onResume() {
        super.onResume()
        invalidateCatalogRequests()
        refreshPermissionState()
        if (automaticBackupControllerDelegate.isInitialized()) {
            automaticBackupController.refresh()
        }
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
        if (automaticBackupControllerDelegate.isInitialized()) automaticBackupController.close()
        if (automaticBackupStoreDelegate.isInitialized()) automaticBackupStore.close()
        productFilterCategoryStore.close()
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
        filteredCatalogSnapshot = null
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
        if (filterUiState.criteria.hasCombinedCriteria) {
            requestFilteredCatalog(CatalogLoadMode.START)
        } else {
            requestCatalogPage(token = null, mode = CatalogLoadMode.START)
        }
        requestCategoryCatalog()
    }

    private fun loadNextCatalogPage() {
        if (catalogLoading || catalogLoadingMore) return
        filteredCatalogSnapshot?.let { snapshot ->
            filteredCatalogSnapshot = snapshot.next(CATALOG_PAGE_SIZE)
            catalogResult = filteredCatalogSnapshot?.asResult(CATALOG_PAGE_SIZE)
            return
        }
        val nextPageToken = catalogCollection?.nextPageToken ?: return
        requestCatalogPage(token = nextPageToken, mode = CatalogLoadMode.APPEND)
    }

    private fun loadPreviousCatalogPage() {
        if (catalogLoading || catalogLoadingMore) return
        filteredCatalogSnapshot?.let { snapshot ->
            filteredCatalogSnapshot = snapshot.previous(CATALOG_PAGE_SIZE)
            catalogResult = filteredCatalogSnapshot?.asResult(CATALOG_PAGE_SIZE)
            return
        }
        val previousPageToken = catalogCollection?.previousPageToken ?: return
        requestCatalogPage(token = previousPageToken, mode = CatalogLoadMode.PREPEND)
    }

    private fun changeCatalogQuery(sort: MediaCatalogSort, filter: MediaCatalogFilter) {
        if (catalogSort == sort && catalogFilter == filter) return
        catalogRequestGate.invalidate()
        catalogSort = sort
        catalogFilter = filter
        val criteria = filterUiState.criteria.copy(mediaFilter = filter)
        productPreferences.saveActiveCriteria(criteria)
        filterUiState = filterUiState.copy(criteria = criteria, matchingCount = null, failure = null)
        catalogCollection = null
        filteredCatalogSnapshot = null
        catalogResult = null
        selectedMedia = null
        if (criteria.hasCombinedCriteria) requestFilteredCatalog(CatalogLoadMode.START)
        else requestCatalogPage(token = null, mode = CatalogLoadMode.START)
    }

    private fun jumpToCatalogStart() {
        if (catalogLoading || catalogLoadingMore) return
        filteredCatalogSnapshot?.let { snapshot ->
            filteredCatalogSnapshot = snapshot.start(CATALOG_PAGE_SIZE)
            catalogResult = filteredCatalogSnapshot?.asResult(CATALOG_PAGE_SIZE)
            catalogJump = CatalogJump.START
            catalogJumpSequence += 1
            return
        }
        requestCatalogPage(token = null, mode = CatalogLoadMode.START)
    }

    private fun jumpToCatalogEnd() {
        if (catalogLoading || catalogLoadingMore) return
        filteredCatalogSnapshot?.let { snapshot ->
            filteredCatalogSnapshot = snapshot.end(CATALOG_PAGE_SIZE)
            catalogResult = filteredCatalogSnapshot?.asResult(CATALOG_PAGE_SIZE)
            catalogJump = CatalogJump.END
            catalogJumpSequence += 1
            return
        }
        requestCatalogPage(token = null, mode = CatalogLoadMode.END)
    }

    private fun requestCatalogPage(
        token: MediaCatalogPageToken?,
        mode: CatalogLoadMode,
    ) {
        filteredCatalogSnapshot = null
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

    private fun applyGalleryFilter(criteria: GalleryFilterCriteria) {
        catalogRequestGate.invalidate()
        val normalized = criteria.copy(
            sourceKeys = criteria.sourceKeys.toSet(),
            categoryIds = criteria.categoryIds.toSet(),
        )
        catalogFilter = normalized.mediaFilter
        filterUiState = filterUiState.copy(
            criteria = normalized,
            matchingCount = null,
            failure = null,
        )
        productPreferences.saveActiveCriteria(normalized)
        catalogCollection = null
        filteredCatalogSnapshot = null
        catalogResult = null
        selectedMedia = null
        if (normalized.hasCombinedCriteria) requestFilteredCatalog(CatalogLoadMode.START)
        else requestCatalogPage(null, CatalogLoadMode.START)
    }

    private fun saveGalleryFilter(id: String?, name: String, criteria: GalleryFilterCriteria) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.length > 60) return
        val saved = SavedGalleryFilter(id ?: UUID.randomUUID().toString(), trimmed, criteria)
        val next = filterUiState.savedFilters.filterNot { it.id == saved.id } + saved
        productPreferences.saveSavedFilters(next)
        filterUiState = filterUiState.copy(savedFilters = next.sortedBy { it.name.lowercase() })
    }

    private fun deleteGalleryFilter(id: String) {
        val next = filterUiState.savedFilters.filterNot { it.id == id }
        productPreferences.saveSavedFilters(next)
        filterUiState = filterUiState.copy(savedFilters = next)
    }

    private fun updateScanScope(scope: AiScanScope) {
        val normalized = AiScanScope(scope.excludedSourceKeys.toSet())
        productPreferences.saveScanScope(normalized)
        if (localAiControllerDelegate.isInitialized()) {
            if (localAiState.busy) localAiController.cancelByUser()
            localAiController.clearSearchResultsByUser()
        }
        val sourceKeys = scanScopeState.sources.mapTo(hashSetOf()) { it.key }
        scanScopeState = scanScopeState.copy(
            scope = normalized,
            candidateCount = scanScopeState.sources
                .filter { it.key !in normalized.excludedSourceKeys }
                .sumOf { it.imageCount },
            unavailableExcludedSourceCount = normalized.excludedSourceKeys.count { it !in sourceKeys },
        )
        requestCategoryCatalog()
    }

    private fun requestFilteredCatalog(mode: CatalogLoadMode) {
        val requestGeneration = catalogRequestGate.beginRequest()
        val permissionAtStart = permissionReader.readCurrent()
        if (!permissionAtStart.canReadVisualMedia) {
            catalogResult = MediaCatalogResult.PermissionRequired
            return
        }
        catalogLoading = true
        filterUiState = filterUiState.copy(loading = true, matchingCount = null, failure = null)
        val criteria = filterUiState.criteria
        val sort = catalogSort
        backgroundExecutor.execute {
            val result = productCatalogSource.enumerate(permissionAtStart, criteria) {
                Thread.currentThread().isInterrupted || !catalogRequestGate.isCurrent(requestGeneration)
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                catalogRequestGate.publishIfCurrent(requestGeneration) {
                    when (result) {
                        is ProductCatalogInventoryResult.Complete -> {
                            val ordered = result.matchingItems.sortedWith(
                                compareBy<MediaCatalogItem> { it.modifiedEpochSeconds }
                                    .thenBy { it.mediaStoreId }
                                    .let { comparator ->
                                        if (sort == MediaCatalogSort.NEWEST_FIRST) comparator.reversed()
                                        else comparator
                                    },
                            )
                            val base = FilteredCatalogSnapshot(
                                items = ordered,
                                revisions = result.revisions,
                                sort = sort,
                                filter = criteria.mediaFilter,
                            )
                            filteredCatalogSnapshot = if (mode == CatalogLoadMode.END) {
                                base.end(CATALOG_PAGE_SIZE)
                            } else {
                                base.start(CATALOG_PAGE_SIZE)
                            }
                            catalogCollection = null
                            catalogResult = filteredCatalogSnapshot?.asResult(CATALOG_PAGE_SIZE)
                            val currentKeys = result.sources.mapTo(hashSetOf()) { it.key }
                            filterUiState = filterUiState.copy(
                                sources = result.sources,
                                loading = false,
                                matchingCount = ordered.size,
                                unavailableSourceCount = criteria.sourceKeys.count { it !in currentKeys },
                                failure = null,
                            )
                            catalogJump = if (mode == CatalogLoadMode.END) CatalogJump.END else CatalogJump.START
                            catalogJumpSequence += 1
                        }
                        ProductCatalogInventoryResult.PermissionChanged -> failFiltered(ProductFilterFailure.PERMISSION_CHANGED)
                        ProductCatalogInventoryResult.RefreshRequired -> failFiltered(ProductFilterFailure.CATALOG_CHANGED)
                        ProductCatalogInventoryResult.QueryFailed,
                        ProductCatalogInventoryResult.CategoryStoreFailed,
                        -> failFiltered(ProductFilterFailure.QUERY_FAILED)
                        ProductCatalogInventoryResult.CapacityExceeded -> failFiltered(ProductFilterFailure.CAPACITY_EXCEEDED)
                        ProductCatalogInventoryResult.Cancelled -> Unit
                    }
                    catalogLoading = false
                    publishAppStatus()
                }
            }
        }
    }

    private fun failFiltered(failure: ProductFilterFailure) {
        filteredCatalogSnapshot = null
        catalogResult = when (failure) {
            ProductFilterFailure.PERMISSION_CHANGED -> MediaCatalogResult.AccessRevokedOrMissing
            ProductFilterFailure.CATALOG_CHANGED -> MediaCatalogResult.RefreshRequired
            ProductFilterFailure.QUERY_FAILED,
            ProductFilterFailure.CAPACITY_EXCEEDED,
            -> MediaCatalogResult.QueryFailed
        }
        filterUiState = filterUiState.copy(loading = false, failure = failure)
    }

    private fun enumerateIndexCandidates(
        permissionAtStart: MediaPermissionSnapshot,
        isCancelled: () -> Boolean,
    ): IndexCandidateInventoryResult = indexCandidateSource.enumerate(
        permissionAtStart,
        scanScopeState.scope::includes,
        isCancelled,
    )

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
        scanScopeState.scope::includes,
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
                            categoryController.refresh(
                                result.items,
                                isComplete = true,
                                suggestionScope = scanScopeState.scope::includes,
                            )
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

    private fun publishCategoryState(next: CategoryUiState) {
        categoryState = next
        val sources = next.sourceFolders.map { folder ->
            SourceFolderOption(
                key = folder.key,
                displayName = folder.displayName,
                mediaCount = folder.items.size,
                imageCount = folder.items.count { it.kind == io.github.kurdojotaro.picadoosh.core.contracts.MediaKind.IMAGE },
            )
        }
        val sourceKeys = sources.mapTo(hashSetOf()) { it.key }
        filterUiState = filterUiState.copy(
            sources = sources,
            categories = next.userCategories.map { it.category.id.value to it.category.displayName },
            unavailableSourceCount = filterUiState.criteria.sourceKeys.count { it !in sourceKeys },
        )
        val scope = scanScopeState.scope
        scanScopeState = scanScopeState.copy(
            sources = sources,
            candidateCount = sources.filter { it.key !in scope.excludedSourceKeys }.sumOf { it.imageCount },
            unavailableExcludedSourceCount = scope.excludedSourceKeys.count { it !in sourceKeys },
        )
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

internal fun st01MoveEntryEnabled(packageName: String, debuggable: Boolean): Boolean =
    packageName == "io.github.kurdojotaro.picadoosh.st01" && debuggable

private fun MediaCatalogCountResult.toCatalogResult(): MediaCatalogResult = when (this) {
    is MediaCatalogCountResult.Available -> error("Available count is not a catalog failure")
    MediaCatalogCountResult.PermissionRequired -> MediaCatalogResult.PermissionRequired
    MediaCatalogCountResult.AccessRevokedOrMissing -> MediaCatalogResult.AccessRevokedOrMissing
    MediaCatalogCountResult.RefreshRequired -> MediaCatalogResult.RefreshRequired
    MediaCatalogCountResult.QueryFailed -> MediaCatalogResult.QueryFailed
}

enum class CatalogJump { NONE, START, END }
