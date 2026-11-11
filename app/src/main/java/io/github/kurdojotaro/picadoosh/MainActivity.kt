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
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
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
                    onSelectItem = { selectedMedia = it },
                    onCloseViewer = { selectedMedia = null },
                    localAiState = localAiState,
                    onVerifyLocalAiModel = { localAiController.verifyModelByUser() },
                    onStartLocalAiIndex = {
                        localAiController.startIndexingByUser(currentCatalogItems())
                    },
                    onPauseLocalAiIndex = { localAiController.pauseByUser() },
                    onResumeLocalAiIndex = { localAiController.resumeByUser() },
                    onCancelLocalAiWork = { localAiController.cancelByUser() },
                    onClearLocalAiResults = { localAiController.clearSearchResultsByUser() },
                    onLocalAiSearch = { query ->
                        localAiController.searchByUser(query, currentCatalogItems())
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
        requestCatalogPage(after = null, append = false)
    }

    private fun loadNextCatalogPage() {
        if (catalogLoading || catalogLoadingMore) return
        val current = catalogResult as? MediaCatalogResult.Available ?: return
        val nextPageToken = current.nextPageToken ?: return
        requestCatalogPage(after = nextPageToken, append = true)
    }

    private fun requestCatalogPage(
        after: MediaCatalogPageToken?,
        append: Boolean,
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
        if (append) catalogLoadingMore = true else catalogLoading = true
        backgroundExecutor.execute {
            val result = mediaCatalog.readVisibleMedia(
                permission = permissionAtStart,
                limit = CATALOG_PAGE_SIZE,
                after = after,
            )
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                catalogRequestGate.publishIfCurrent(requestGeneration) {
                    val permissionAfterQuery = permissionReader.readCurrent()
                    if (permissionAfterQuery != permissionAtStart) {
                        permissionChange = permissionAfterQuery.changeFrom(permissionAtStart)
                        permission = permissionAfterQuery
                        catalogResult = MediaCatalogResult.AccessRevokedOrMissing
                    } else if (append && result == MediaCatalogResult.QueryFailed) {
                        catalogPageFailed = true
                    } else if (append && result is MediaCatalogResult.Available) {
                        val current = catalogResult as? MediaCatalogResult.Available
                        catalogResult = if (current == null) {
                            MediaCatalogResult.RefreshRequired
                        } else {
                            CatalogPageAccumulator.append(current, result)
                        }
                    } else {
                        catalogResult = result
                    }
                    catalogLoading = false
                    catalogLoadingMore = false
                    refreshCategoriesIfAvailable()
                }
            }
        }
    }

    private fun currentCatalogItems(): List<MediaCatalogItem> =
        (catalogResult as? MediaCatalogResult.Available)?.items.orEmpty()

    private fun refreshCategoriesIfAvailable() {
        val available = catalogResult as? MediaCatalogResult.Available ?: return
        categoryController.refresh(
            items = available.items,
            isComplete = available.nextPageToken == null,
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
    }
}
