package io.github.kurdojotaro.picadoosh

import android.app.Activity
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.kurdojotaro.picadoosh.core.contracts.M0SyntheticMovePolicy
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MoveScope
import io.github.kurdojotaro.picadoosh.core.contracts.ProductionMovePolicy
import io.github.kurdojotaro.picadoosh.core.storage.AndroidMediaPermissionReader
import io.github.kurdojotaro.picadoosh.ui.ProductionMoveScreen
import io.github.kurdojotaro.picadoosh.ui.theme.PicadooshTheme
import java.util.concurrent.Executors

/** Not declared in release manifest. Uses ProductionMoveController with exact test-only binding. */
class St01ProductionMoveActivity : ComponentActivity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var controller: ProductionMoveController
    private var state by mutableStateOf(ProductionMoveUiState())
    private var awaitingScope: MoveScope? = null

    private val authorizationLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val exactScope = awaitingScope
        awaitingScope = null
        if (exactScope != null && ::controller.isInitialized) {
            controller.onSystemAuthorizationResult(
                exactScope, result.resultCode == Activity.RESULT_OK,
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (packageName != "io.github.kurdojotaro.picadoosh.st01" ||
            applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) {
            finish()
            return
        }
        val fixtureOwnerUid = try {
            packageManager.getPackageUid(M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID, 0)
        } catch (_: RuntimeException) {
            finish()
            return
        }
        if (fixtureOwnerUid == Process.myUid()) { finish(); return }
        val selected = selectedFixtureOrNull() ?: run { finish(); return }
        controller = ProductionMoveController(
            context = this,
            permissionProvider = AndroidMediaPermissionReader(this)::readCurrent,
            executor = executor,
            postToMain = { action -> runOnUiThread { if (!isDestroyed) action() } },
            publishState = { state = it },
            launchWriteAuthorization = { scope, pendingIntent ->
                awaitingScope = scope
                authorizationLauncher.launch(
                    IntentSenderRequest.Builder(pendingIntent.intentSender).build(),
                )
            },
            onVerifiedMove = { setResult(Activity.RESULT_OK) },
            acceptanceRuntime = St01MoveAcceptanceRuntime(this),
        )
        controller.refreshRecoveryStatus()
        if (selected.relativePath != ProductionMovePolicy.TARGET_PATH) {
            controller.prepareForward(selected)
        }
        setContent {
            PicadooshTheme {
                ProductionMoveScreen(
                    state = state,
                    onBack = ::finish,
                    onConfirm = controller::confirmPreview,
                    onDecline = controller::declinePreview,
                    onUndo = controller::prepareUndo,
                    onReconcile = controller::reconcileOnly,
                )
            }
        }
    }

    private fun selectedFixtureOrNull(): MediaCatalogItem? {
        val kind = intent.getStringExtra("selected_kind")
            ?.let { name -> MediaKind.entries.firstOrNull { it.name == name } } ?: return null
        val name = intent.getStringExtra("selected_name") ?: return null
        val mime = intent.getStringExtra("selected_mime") ?: return null
        val path = intent.getStringExtra("selected_path") ?: return null
        val fixture = M0SyntheticMovePolicy.all.singleOrNull {
            it.mediaKind == kind && it.displayName == name && it.mimeType == mime &&
                it.sizeBytes == intent.getLongExtra("selected_size", -1)
        } ?: return null
        if (path !in setOf(fixture.sourceRelativePath, ProductionMovePolicy.TARGET_PATH)) return null
        val id = intent.getLongExtra("selected_id", -1)
        if (id <= 0) return null
        val uri = intent.getStringExtra("selected_uri") ?: return null
        val collection = if (kind == MediaKind.IMAGE) "images" else "video"
        if (uri != "content://media/external_primary/$collection/media/$id") return null
        return MediaCatalogItem(
            id, M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME, uri, kind, name, mime,
            fixture.sizeBytes, intent.getLongExtra("selected_modified", -1), path,
        ).takeIf { it.modifiedEpochSeconds >= 0 }
    }

    override fun onDestroy() {
        if (::controller.isInitialized) controller.close()
        executor.shutdown()
        super.onDestroy()
    }
}
