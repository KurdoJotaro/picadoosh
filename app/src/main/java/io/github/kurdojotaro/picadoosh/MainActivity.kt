package io.github.kurdojotaro.picadoosh

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.kurdojotaro.picadoosh.core.contracts.AppLaunchContract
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
    private val catalogRequestGate = CatalogRequestGate()
    private val permissionReader by lazy { AndroidMediaPermissionReader(this) }
    private val mediaCatalog by lazy { AndroidReadOnlyMediaCatalog(this, contentResolver) }
    private val indexCandidateSource by lazy {
        MediaCatalogIndexCandidateSource(mediaCatalog, permissionReader::readCurrent)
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
        )
    }
    private val categoryController by categoryControllerDelegate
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
    private var catalogWindow: CatalogWindow? = null
    private var selectedMedia by mutableStateOf<MediaCatalogItem?>(null)
    private var localAiState by mutableStateOf(LocalAiSearchUiState())
    private var categoryState by mutableStateOf(CategoryUiState())

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        invalidateCatalogRequests()
        refreshPermissionState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                    selectedItem = GalleryPresentation.retainSelection(
                        selectedMedia,
                        permission,
                        catalogResult,
                    ),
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
                    onCloseViewer = { selectedMedia = null },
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
                        localAiController.searchByUser(query, ::enumerateIndexCandidates)
                    },
                    categoryState = categoryState,
                    onCreateCategory = categoryController::createCategory,
                    onAcceptCategorySuggestion = categoryController::accept,
                    onRejectCategorySuggestion = categoryController::reject,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        invalidateCatalogRequests()
        refreshPermissionState()
    }

    override fun onDestroy() {
        catalogRequestGate.invalidate()
        backgroundExecutor.shutdownNow()
        if (thumbnailLoaderDelegate.isInitialized()) thumbnailLoader.close()
        if (localAiControllerDelegate.isInitialized()) localAiController.close()
        if (categoryControllerDelegate.isInitialized()) categoryController.close()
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
        catalogLoading = false
        catalogLoadingMore = false
        catalogPageFailed = false
        catalogWindow = null
        selectedMedia = null
        if (thumbnailLoaderDelegate.isInitialized()) thumbnailLoader.invalidate()
        if (localAiControllerDelegate.isInitialized()) localAiController.invalidateCatalog()
        if (categoryControllerDelegate.isInitialized()) categoryController.invalidateCatalog()
        if (catalogResult is MediaCatalogResult.Available) {
            catalogResult = MediaCatalogResult.RefreshRequired
        }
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
    }

    private fun refreshCatalog() {
        requestCatalogPage(token = null, mode = CatalogLoadMode.START)
    }

    private fun loadNextCatalogPage() {
        if (catalogLoading || catalogLoadingMore) return
        val nextPageToken = catalogWindow?.nextPageToken ?: return
        requestCatalogPage(token = nextPageToken, mode = CatalogLoadMode.APPEND)
    }

    private fun loadPreviousCatalogPage() {
        if (catalogLoading || catalogLoadingMore) return
        val previousPageToken = catalogWindow?.previousPageToken ?: return
        requestCatalogPage(token = previousPageToken, mode = CatalogLoadMode.PREPEND)
    }

    private fun changeCatalogQuery(sort: MediaCatalogSort, filter: MediaCatalogFilter) {
        if (catalogSort == sort && catalogFilter == filter) return
        catalogRequestGate.invalidate()
        catalogSort = sort
        catalogFilter = filter
        catalogWindow = null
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
            return
        }

        catalogPageFailed = false
        if (mode == CatalogLoadMode.APPEND || mode == CatalogLoadMode.PREPEND) {
            catalogLoadingMore = true
        } else {
            catalogLoading = true
        }
        val requestedSort = when (mode) {
            CatalogLoadMode.END -> catalogSort.opposite()
            CatalogLoadMode.PREPEND -> catalogSort.opposite()
            else -> catalogSort
        }
        val requestedFilter = catalogFilter
        backgroundExecutor.execute {
            val result = mediaCatalog.readVisibleMedia(
                permission = permissionAtStart,
                limit = CATALOG_PAGE_SIZE,
                after = token,
                sort = requestedSort,
                filter = requestedFilter,
            )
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
                        val nextWindow = when (mode) {
                            CatalogLoadMode.START -> CatalogWindow.fromStart(
                                result,
                                catalogSort,
                                catalogFilter,
                            )
                            CatalogLoadMode.END -> CatalogWindow.fromEnd(
                                result,
                                catalogSort,
                                catalogFilter,
                            )
                            CatalogLoadMode.APPEND -> {
                                val current = catalogWindow
                                if (current == null || token == null) null else current.append(token, result)
                            }
                            CatalogLoadMode.PREPEND -> {
                                val current = catalogWindow
                                if (current == null || token == null) null else current.prepend(token, result)
                            }
                        }
                        if (nextWindow == null) {
                            catalogResult = MediaCatalogResult.RefreshRequired
                        } else {
                            catalogWindow = nextWindow
                            catalogResult = nextWindow.asResult(CATALOG_PAGE_SIZE)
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
                            catalogWindow = null
                        }
                        catalogResult = result
                    }
                    catalogLoading = false
                    catalogLoadingMore = false
                    refreshCategoriesIfAvailable()
                }
            }
        }
    }

    private fun enumerateIndexCandidates(
        permissionAtStart: MediaPermissionSnapshot,
        isCancelled: () -> Boolean,
    ): IndexCandidateInventoryResult = indexCandidateSource.enumerate(permissionAtStart, isCancelled)

    private fun refreshCategoriesIfAvailable() {
        val available = catalogResult as? MediaCatalogResult.Available ?: return
        categoryController.refresh(
            items = available.items,
            isComplete = available.nextPageToken == null && available.previousPageToken == null,
        )
    }

    private fun publishLocalAiState(next: LocalAiSearchUiState) {
        val indexChanged = next.indexedCount != localAiState.indexedCount
        val completedIndexing = next.taskStatus == LocalAiTaskStatus.COMPLETED &&
            localAiState.taskStatus != LocalAiTaskStatus.COMPLETED
        localAiState = next
        if (indexChanged || completedIndexing) refreshCategoriesIfAvailable()
    }

    private companion object {
        const val CATALOG_PAGE_SIZE = 200
        const val STATE_CATALOG_SORT = "catalog.sort"
        const val STATE_CATALOG_FILTER = "catalog.filter"
    }

    private enum class CatalogLoadMode { START, END, APPEND, PREPEND }
}

enum class CatalogJump { NONE, START, END }
