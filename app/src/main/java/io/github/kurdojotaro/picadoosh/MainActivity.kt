package io.github.kurdojotaro.picadoosh

import android.Manifest
import android.app.Activity
import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.kurdojotaro.picadoosh.core.contracts.AppDestination
import io.github.kurdojotaro.picadoosh.core.contracts.AppLaunchContract
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionChange
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.SyntheticFixtureKey
import io.github.kurdojotaro.picadoosh.core.storage.AndroidMediaPermissionReader
import io.github.kurdojotaro.picadoosh.core.storage.AndroidReadOnlyMediaCatalog
import io.github.kurdojotaro.picadoosh.ui.GalleryScreen
import io.github.kurdojotaro.picadoosh.ui.theme.PicadooshTheme
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val backgroundExecutor = Executors.newSingleThreadExecutor()
    private val catalogRequestGate = CatalogRequestGate()
    private val permissionReader by lazy { AndroidMediaPermissionReader(this) }
    private val mediaCatalog by lazy { AndroidReadOnlyMediaCatalog(contentResolver) }
    private val thumbnailLoaderDelegate = lazy { MediaThumbnailLoader(contentResolver) }
    private val thumbnailLoader by thumbnailLoaderDelegate
    private val localAiControllerDelegate = lazy {
        LocalAiSearchController(
            context = this,
            contentResolver = contentResolver,
            permissionProvider = permissionReader::readCurrent,
            readabilityProvider = mediaCatalog::checkReadability,
            postToMain = { action -> runOnUiThread { if (!isDestroyed) action() } },
            publishState = { localAiState = it },
        )
    }
    private val localAiController by localAiControllerDelegate
    private val moveControllerDelegate: Lazy<SyntheticMoveExperimentController> = lazy {
        SyntheticMoveExperimentController(
            context = this,
            permissionProvider = permissionReader::readCurrent,
            executor = backgroundExecutor,
            postToMain = { action -> runOnUiThread { if (!isDestroyed) action() } },
            publishState = { moveExperiment = it },
            launchWriteAuthorization = { pendingIntent ->
                writeAuthorizationLauncher.launch(
                    IntentSenderRequest.Builder(pendingIntent.intentSender).build(),
                )
            },
        )
    }
    private val moveController: SyntheticMoveExperimentController by moveControllerDelegate

    private var permissionInitialized = false
    private var permission by mutableStateOf(MediaPermissionSnapshot())
    private var permissionChange by mutableStateOf(MediaPermissionChange.INITIAL)
    private var catalogResult by mutableStateOf<MediaCatalogResult?>(null)
    private var catalogLoading by mutableStateOf(false)
    private var selectedMedia by mutableStateOf<MediaCatalogItem?>(null)
    private var moveExperiment by mutableStateOf(MoveExperimentUiState())
    private var localAiState by mutableStateOf(LocalAiSearchUiState())

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        invalidateCatalogRequests()
        refreshPermissionState()
    }

    private val writeAuthorizationLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        moveController.onSystemAuthorizationResult(result.resultCode == Activity.RESULT_OK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshPermissionState()
        if (isDebuggableBuild) moveController.refreshRecoveryStatus()
        setContent {
            PicadooshTheme {
                when (AppLaunchContract.initialDestination) {
                    AppDestination.GALLERY -> GalleryScreen(
                        permission = permission,
                        permissionChange = permissionChange,
                        catalogResult = catalogResult,
                        catalogLoading = catalogLoading,
                        selectedItem = GalleryPresentation.retainSelection(
                            selectedMedia,
                            permission,
                            catalogResult,
                        ),
                        thumbnailLoader = thumbnailLoader,
                        catalogLimit = CATALOG_LIMIT,
                        onRequestPermission = ::requestMediaPermission,
                        onRefreshCatalog = ::refreshCatalog,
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
                        showSyntheticMoveExperiment = isDebuggableBuild,
                        moveExperiment = moveExperiment,
                        onDiscoverFixtureImage = {
                            moveController.discover(SyntheticFixtureKey.IMAGE)
                        },
                        onDiscoverFixtureVideo = {
                            moveController.discover(SyntheticFixtureKey.VIDEO)
                        },
                        onSelectMoveTarget = { option -> moveController.selectTarget(option) },
                        onConfirmMove = { moveController.confirmPreparedMove() },
                        onPrepareUndo = { moveController.prepareUndo() },
                        onReconcileMove = { moveController.reconcile() },
                    )
                }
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
        if (moveControllerDelegate.isInitialized()) moveController.close()
        if (localAiControllerDelegate.isInitialized()) localAiController.close()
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
        selectedMedia = null
        if (thumbnailLoaderDelegate.isInitialized()) thumbnailLoader.invalidate()
        if (localAiControllerDelegate.isInitialized()) localAiController.invalidateCatalog()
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
        val requestGeneration = catalogRequestGate.beginRequest()
        val permissionAtStart = permissionReader.readCurrent()
        permission = permissionAtStart
        if (!permissionAtStart.canReadVisualMedia) {
            catalogLoading = false
            catalogResult = MediaCatalogResult.PermissionRequired
            return
        }

        catalogLoading = true
        backgroundExecutor.execute {
            val result = mediaCatalog.readVisibleMedia(permissionAtStart, CATALOG_LIMIT)
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                catalogRequestGate.publishIfCurrent(requestGeneration) {
                    val permissionAfterQuery = permissionReader.readCurrent()
                    if (permissionAfterQuery != permissionAtStart) {
                        permissionChange = permissionAfterQuery.changeFrom(permissionAtStart)
                        permission = permissionAfterQuery
                        catalogResult = MediaCatalogResult.AccessRevokedOrMissing
                    } else {
                        catalogResult = result
                    }
                    catalogLoading = false
                }
            }
        }
    }

    private val isDebuggableBuild: Boolean
        get() = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    private fun currentCatalogItems(): List<MediaCatalogItem> =
        (catalogResult as? MediaCatalogResult.Available)?.items.orEmpty()

    private companion object {
        const val CATALOG_LIMIT = 500
    }
}
