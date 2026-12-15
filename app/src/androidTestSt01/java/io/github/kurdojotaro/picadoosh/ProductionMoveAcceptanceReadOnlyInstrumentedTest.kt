package io.github.kurdojotaro.picadoosh

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.*
import io.github.kurdojotaro.picadoosh.core.storage.AndroidMediaPermissionReader
import io.github.kurdojotaro.picadoosh.core.storage.SQLiteMoveJournalStore
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** No createWriteRequest, updater, or MediaStore mutation. Uses the actual .st01 package. */
@RunWith(AndroidJUnit4::class)
class ProductionMoveAcceptanceReadOnlyInstrumentedTest {
    @Test fun isolatedProductScreenShowsExactPreviewWithoutLaunchingSystemConsent() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val uri = "content://media/external_primary/images/media/1000000019"
        val metadata = St01MoveAcceptanceRuntime(context).metadata
        val item = (metadata.readItem(uri) as MoveMediaReadResult.Found).item
        val intent = Intent(context, St01ProductionMoveActivity::class.java)
            .putExtra("selected_uri", item.contentUri)
            .putExtra("selected_kind", item.mediaKind.name)
            .putExtra("selected_id", item.mediaStoreId)
            .putExtra("selected_name", item.displayName)
            .putExtra("selected_mime", item.mimeType)
            .putExtra("selected_size", item.sizeBytes)
            .putExtra("selected_modified", item.modifiedEpochSeconds)
            .putExtra("selected_path", item.relativePath)
        val scenario = ActivityScenario.launch<St01ProductionMoveActivity>(intent)
        try {
            repeat(100) {
                var ready = false
                scenario.onActivity { activity ->
                    val root = findComposeRoot(activity.window.decorView)
                    ready = root?.semanticsOwner?.getAllSemanticsNodes(mergingEnabled = false)
                        ?.any { node ->
                            node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                                .any { text -> text.text.contains("Bu öğeyi açıkça onayla") }
                        } == true
                }
                if (ready) return
                Thread.sleep(50)
            }
            throw AssertionError("Exact production move preview was not shown")
        } finally { scenario.close() }
    }

    private fun findComposeRoot(view: View): RootForTest? {
        if (view is RootForTest) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findComposeRoot(view.getChildAt(index))?.let { return it }
            }
        }
        return null
    }

    @Test fun productControllerDeniedSystemConsentPersistsNoDispatchAndPreservesFixture() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val runtime = St01MoveAcceptanceRuntime(context)
        val permission = AndroidMediaPermissionReader(context).readCurrent()
        assertTrue(permission.fullImageAccess && permission.fullVideoAccess)
        val uri = "content://media/external_primary/images/media/1000000019"
        val before = (runtime.metadata.readItem(uri) as MoveMediaReadResult.Found).item
        assertEquals(M0SyntheticMovePolicy.image.sourceRelativePath, before.relativePath)
        val selected = MediaCatalogItem(
            before.mediaStoreId, before.volumeName, before.contentUri, before.mediaKind,
            before.displayName, before.mimeType, before.sizeBytes,
            before.modifiedEpochSeconds, before.relativePath,
        )
        val state = AtomicReference(ProductionMoveUiState())
        val pendingScope = AtomicReference<MoveScope?>()
        val verifiedMoves = AtomicInteger(0)
        val executor = Executors.newSingleThreadExecutor()
        val controller = ProductionMoveController(
            context = context,
            permissionProvider = { permission },
            executor = executor,
            postToMain = { it() },
            publishState = state::set,
            launchWriteAuthorization = { scope, _ -> pendingScope.set(scope) },
            onVerifiedMove = { verifiedMoves.incrementAndGet() },
            acceptanceRuntime = runtime,
        )
        try {
            controller.prepareForward(selected)
            await { state.get().phase == ProductionMovePhase.PREVIEW }
            controller.confirmPreview()
            await { pendingScope.get() != null }
            val scope = requireNotNull(pendingScope.get())
            controller.onSystemAuthorizationResult(scope, granted = false)
            await { state.get().phase == ProductionMovePhase.FAILED }
            controller.onSystemAuthorizationResult(scope, granted = true)
            executor.submit { }.get()
            val journal = SQLiteMoveJournalStore(context)
            val record = try {
                (journal.read(scope) as JournalStoreReadResult.Found).record
            } finally { journal.close() }
            assertEquals(MoveItemOutcome.FAILED, record.itemOutcome)
            assertEquals(MoveFailureReason.WRITE_AUTHORIZATION_DENIED, record.failureReason)
            assertNull(record.updateDispatchedAtEpochMillis)
            assertEquals(0, verifiedMoves.get())
            val after = (runtime.metadata.readItem(uri) as MoveMediaReadResult.Found).item
            assertEquals(before.relativePath, after.relativePath)
            assertEquals(before.syntheticContentSha256, after.syntheticContentSha256)
        } finally {
            controller.close()
            executor.shutdown()
        }
    }

    private fun await(condition: () -> Boolean) {
        repeat(100) {
            if (condition()) return
            Thread.sleep(50)
        }
        throw AssertionError("Product move state did not reach the expected phase")
    }

    @Test fun exactFixtureReachesProductPreparationAndReleasePolicyStaysClosed() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("io.github.kurdojotaro.picadoosh.st01", context.packageName)
        val permission = AndroidMediaPermissionReader(context).readCurrent()
        assertTrue(permission.fullImageAccess && permission.fullVideoAccess)
        val runtime = St01MoveAcceptanceRuntime(context)
        val store = EmptyStore()
        runtime.targetPolicyFor(store)
        listOf(
            M0SyntheticMovePolicy.image to
                "content://media/external_primary/images/media/1000000019",
            M0SyntheticMovePolicy.video to
                "content://media/external_primary/video/media/1000000023",
        ).forEach { (fixture, uri) ->
            val observed = (runtime.metadata.readItem(uri) as MoveMediaReadResult.Found).item
            val selected = MediaCatalogItem(
                observed.mediaStoreId, observed.volumeName, observed.contentUri, observed.mediaKind,
                observed.displayName, observed.mimeType, observed.sizeBytes,
                observed.modifiedEpochSeconds, observed.relativePath,
            )
            assertEquals(fixture.sha256, observed.syntheticContentSha256)
            val prepared = runtime.preparation(MoveJournalService(store), store).forward(
                selected, permission, MoveOperationId("product-st01-read-only"),
            ) as ProductionMovePreparationResult.Ready
            assertEquals(ProductionMovePolicy.TARGET_PATH,
                prepared.approval.request.target.relativePath)
            assertTrue(runtime.targetPolicyFor(store)(prepared.approval) != null)
            assertNull(ProductionMovePolicy { null }.policyFor(prepared.approval))
            assertTrue(runtime.preparation(MoveJournalService(store), store).forward(
                selected.copy(mediaStoreId = 44), permission,
                MoveOperationId("product-st01-wrong-id"),
            ) is ProductionMovePreparationResult.Blocked)
        }
    }

    private class EmptyStore : MoveJournalStore {
        override fun insert(record: MoveJournalRecord) = JournalStoreWriteResult.Failure
        override fun read(scope: MoveScope) = JournalStoreReadResult.Missing
        override fun replace(record: MoveJournalRecord, expectedVersion: Long) =
            JournalStoreWriteResult.Failure
        override fun readAll() = JournalStoreListResult.Found(emptyList())
    }
}
