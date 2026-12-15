package io.github.kurdojotaro.picadoosh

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
import io.github.kurdojotaro.picadoosh.core.contracts.SyntheticFixtureKey
import io.github.kurdojotaro.picadoosh.core.storage.AndroidMediaPermissionReader
import io.github.kurdojotaro.picadoosh.ui.DeveloperToolsScreen
import io.github.kurdojotaro.picadoosh.ui.theme.PicadooshTheme
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Debug-only launcher for the explicitly synthetic DEV-04A acceptance flow. */
class DeveloperToolsActivity : ComponentActivity() {
    private val backgroundExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val permissionReader by lazy { AndroidMediaPermissionReader(this) }
    private lateinit var moveController: SyntheticMoveExperimentController
    private var moveExperiment by mutableStateOf(MoveExperimentUiState())

    private val writeAuthorizationLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        moveController.onSystemAuthorizationResult(result.resultCode == Activity.RESULT_OK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val isDebuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (!isDebuggable) {
            finish()
            return
        }
        moveController = SyntheticMoveExperimentController(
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
        val selectedUri = intent.getStringExtra(EXTRA_SELECTED_FIXTURE_URI)
        val selectedKey = intent.getStringExtra(EXTRA_SELECTED_FIXTURE_KEY)
            ?.let { value -> SyntheticFixtureKey.entries.firstOrNull { it.name == value } }
        val selectedFixtureMode = packageName == ST01_APPLICATION_ID &&
            !selectedUri.isNullOrBlank() && selectedKey != null
        moveController.refreshRecoveryStatus(selectedUri.takeIf { selectedFixtureMode })
        setContent {
            PicadooshTheme {
                DeveloperToolsScreen(
                    state = moveExperiment,
                    onBack = ::finish,
                    onDiscoverFixtureImage = {
                        moveController.discover(SyntheticFixtureKey.IMAGE)
                    },
                    onDiscoverFixtureVideo = {
                        moveController.discover(SyntheticFixtureKey.VIDEO)
                    },
                    onSelectMoveTarget = moveController::selectTarget,
                    onConfirmMove = moveController::confirmPreparedMove,
                    onDeclineMove = moveController::declinePreparedMove,
                    onPrepareUndo = moveController::prepareUndo,
                    onReconcileMove = moveController::reconcile,
                    selectedFixtureMode = selectedFixtureMode,
                    onDiscoverSelectedFixture = {
                        if (selectedFixtureMode) {
                            moveController.discover(requireNotNull(selectedKey), requireNotNull(selectedUri))
                        }
                    },
                )
            }
        }
    }

    override fun onDestroy() {
        if (::moveController.isInitialized) moveController.close()
        backgroundExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_SELECTED_FIXTURE_URI = "selected_fixture_uri"
        const val EXTRA_SELECTED_FIXTURE_KEY = "selected_fixture_key"
        private const val ST01_APPLICATION_ID = "io.github.kurdojotaro.picadoosh.st01"
    }
}
