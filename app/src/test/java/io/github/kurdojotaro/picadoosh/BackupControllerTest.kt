package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryStore
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryWriteResult
import io.github.kurdojotaro.picadoosh.core.storage.UserCategoryRestoreApplyResult
import io.github.kurdojotaro.picadoosh.core.storage.UserCategoryRestorePlan
import io.github.kurdojotaro.picadoosh.core.storage.UserCategoryRestoreTarget
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupControllerTest {
    @Test
    fun `export verifies multiple categories and decisions despite creation order`() {
        val original = snapshot()
        val earlier = original.categories.single().copy(id = UserCategoryId("z-first"))
        val later = original.categories.single().copy(
            id = UserCategoryId("a-second"), createdAtEpochMillis = 11, updatedAtEpochMillis = 11,
            displayName = "Dogs", normalizedName = "dogs",
        )
        val data = UserCategorySnapshot(
            listOf(earlier, later),
            listOf(
                original.decisions.single().copy(categoryId = earlier.id),
                original.decisions.single().copy(categoryId = later.id),
            ),
        )
        val store = MutableBackupStore(data)
        val documents = MemoryDocumentStore()
        var state = BackupUiState()
        controller(store, documents) { state = it }.run {
            assertTrue(prepareExport(password(), password()))
            exportTo("backup")
        }
        assertEquals(BackupPhase.EXPORT_SUCCEEDED, state.phase)
        assertEquals(2, state.exportSummary?.categoryCount)
        assertEquals(2, state.exportSummary?.decisionCount)
        assertEquals(data, store.snapshot)
    }

    @Test
    fun `export writes verified encrypted document without media bytes or index`() {
        val store = MutableBackupStore(snapshot())
        val documents = MemoryDocumentStore()
        var state = BackupUiState()
        val controller = controller(store, documents) { state = it }

        assertTrue(controller.prepareExport(password(), password()))
        controller.exportTo("backup")

        assertEquals(BackupPhase.EXPORT_SUCCEEDED, state.phase)
        assertEquals(1, state.exportSummary?.categoryCount)
        assertEquals(1, state.exportSummary?.decisionCount)
        assertEquals(1, state.exportSummary?.verifiedDecisionCount)
        assertNotNull(documents.bytes)
        assertFalse(documents.bytes!!.toString(Charsets.UTF_8).contains("Kediler"))
    }

    @Test
    fun `export keeps one snapshot when categories change during proof collection`() {
        val original = snapshot()
        val source = MutableBackupStore(original)
        val documents = MemoryDocumentStore()
        val resolver = object : BackupMediaIdentityResolver by VerifiedMediaResolver {
            override fun createProofs(decisions: List<CategoryDecision>): BackupMediaProofResult {
                source.snapshot = emptySnapshot()
                return VerifiedMediaResolver.createProofs(decisions)
            }
        }
        var state = BackupUiState()
        controller(source, documents, resolver) { state = it }.run {
            assertTrue(prepareExport(password(), password()))
            exportTo("backup")
        }

        assertEquals(BackupPhase.EXPORT_SUCCEEDED, state.phase)
        assertEquals(BackupExportSummary(1, 1, 1, 0), state.exportSummary)
        assertEquals(emptySnapshot(), source.snapshot)

        val target = MutableBackupStore(emptySnapshot())
        controller(target, documents) { state = it }.run {
            assertTrue(prepareRestore(password()))
            previewRestore("backup")
            assertEquals(BackupPhase.PREVIEW_READY, state.phase)
            confirmRestore()
        }
        assertEquals(BackupPhase.RESTORE_SUCCEEDED, state.phase)
        assertEquals(original, target.snapshot)
    }

    @Test
    fun `restore previews before mutation and applies exact verified decision once`() {
        val source = MutableBackupStore(snapshot())
        val documents = MemoryDocumentStore()
        var exportState = BackupUiState()
        controller(source, documents) { exportState = it }.run {
            prepareExport(password(), password())
            exportTo("backup")
        }
        assertEquals(BackupPhase.EXPORT_SUCCEEDED, exportState.phase)

        val target = MutableBackupStore(emptySnapshot())
        var restoreState = BackupUiState()
        val controller = controller(target, documents) { restoreState = it }
        assertTrue(controller.prepareRestore(password()))
        controller.previewRestore("backup")

        assertEquals(BackupPhase.PREVIEW_READY, restoreState.phase)
        assertEquals(emptySnapshot(), target.snapshot)
        assertEquals(1, restoreState.restorePreview?.categoriesToAdd)
        assertEquals(1, restoreState.restorePreview?.decisionsToAdd)

        controller.confirmRestore()
        assertEquals(BackupPhase.RESTORE_SUCCEEDED, restoreState.phase)
        assertEquals(snapshot(), target.snapshot)
        assertEquals(1, restoreState.restoreSummary?.appliedCategoryCount)
        assertEquals(1, restoreState.restoreSummary?.appliedDecisionCount)
    }

    @Test
    fun `wrong password and tampered backup fail closed`() {
        val documents = MemoryDocumentStore()
        val source = MutableBackupStore(snapshot())
        controller(source, documents) {}.run {
            prepareExport(password(), password())
            exportTo("backup")
        }
        val target = MutableBackupStore(emptySnapshot())
        var state = BackupUiState()
        val controller = controller(target, documents) { state = it }

        controller.prepareRestore("wrong password phrase".toCharArray())
        controller.previewRestore("backup")
        assertEquals(BackupFailure.AUTHENTICATION_FAILED, state.failure)
        assertEquals(emptySnapshot(), target.snapshot)

        documents.bytes = documents.bytes!!.copyOf().also { bytes ->
            bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        }
        controller.prepareRestore(password())
        controller.previewRestore("backup")
        assertEquals(BackupFailure.AUTHENTICATION_FAILED, state.failure)
        assertEquals(emptySnapshot(), target.snapshot)
    }

    @Test
    fun `unverified media decision stays review needed while category can restore`() {
        val source = MutableBackupStore(snapshot())
        val documents = MemoryDocumentStore()
        var state = BackupUiState()
        val noProofs = object : BackupMediaIdentityResolver {
            override fun createProofs(decisions: List<CategoryDecision>) =
                BackupMediaProofResult.Success(emptyMap())

            override fun verify(
                decisions: List<CategoryDecision>,
                sha256ByDecisionEntityId: Map<String, String>,
            ) = BackupMediaVerificationResult.Success(emptySet())
        }
        controller(source, documents, noProofs) {}.run {
            prepareExport(password(), password())
            exportTo("backup")
        }
        val target = MutableBackupStore(emptySnapshot())
        val restore = controller(target, documents, noProofs) { state = it }
        restore.prepareRestore(password())
        restore.previewRestore("backup")

        assertEquals(1, state.restorePreview?.categoriesToAdd)
        assertEquals(0, state.restorePreview?.decisionsToAdd)
        assertEquals(1, state.restorePreview?.reviewNeededCount)
        restore.confirmRestore()
        assertEquals(1, target.snapshot.categories.size)
        assertTrue(target.snapshot.decisions.isEmpty())
        assertEquals(1, state.restoreSummary?.skippedCount)
    }

    @Test
    fun `password validation rejects mismatch before document picker`() {
        val store = MutableBackupStore(snapshot())
        var state = BackupUiState()
        val controller = controller(store, MemoryDocumentStore()) { state = it }

        assertFalse(controller.prepareExport(password(), "different password".toCharArray()))
        assertEquals(BackupFailure.PASSWORDS_DO_NOT_MATCH, state.failure)
        assertFalse(controller.prepareRestore("short".toCharArray()))
        assertEquals(BackupFailure.PASSWORD_INVALID, state.failure)
    }

    @Test
    fun `empty user data exports and restores as an idempotent no-op`() {
        val documents = MemoryDocumentStore()
        var state = BackupUiState()
        controller(MutableBackupStore(emptySnapshot()), documents) { state = it }.run {
            assertTrue(prepareExport(password(), password()))
            exportTo("backup")
        }

        assertEquals(BackupPhase.EXPORT_SUCCEEDED, state.phase)
        assertEquals(0, state.exportSummary?.categoryCount)
        val target = MutableBackupStore(emptySnapshot())
        val restore = controller(target, documents) { state = it }
        assertTrue(restore.prepareRestore(password()))
        restore.previewRestore("backup")

        assertEquals(BackupPhase.PREVIEW_READY, state.phase)
        assertFalse(state.restorePreview?.hasApplicableChanges ?: true)
        assertEquals(emptySnapshot(), target.snapshot)
    }

    @Test
    fun `oversized document and storage failure never mutate current data`() {
        val target = MutableBackupStore(snapshot())
        var state = BackupUiState()
        val tooLargeDocuments = object : BackupDocumentStore {
            override fun write(documentId: String, bytes: ByteArray) = false

            override fun read(documentId: String) = BackupDocumentReadResult.TooLarge
        }
        val controller = BackupController(
            store = target,
            restoreTarget = target,
            documentStore = tooLargeDocuments,
            mediaIdentityResolver = VerifiedMediaResolver,
            installationIdProvider = { "install-a" },
            publishState = { state = it },
            onRestoreApplied = {},
            now = { 99 },
            executor = Executor { it.run() },
        )

        assertTrue(controller.prepareRestore(password()))
        controller.previewRestore("backup")

        assertEquals(BackupFailure.MALFORMED_BACKUP, state.failure)
        assertEquals(snapshot(), target.snapshot)
    }

    @Test
    fun `cancelled queued export never reads or writes backup data`() {
        val queued = QueuedExecutor()
        val documents = MemoryDocumentStore()
        var state = BackupUiState()
        val controller = BackupController(
            store = MutableBackupStore(snapshot()),
            restoreTarget = MutableBackupStore(emptySnapshot()),
            documentStore = documents,
            mediaIdentityResolver = VerifiedMediaResolver,
            installationIdProvider = { "install-a" },
            publishState = { state = it },
            onRestoreApplied = {},
            now = { 99 },
            executor = queued,
        )

        assertTrue(controller.prepareExport(password(), password()))
        controller.exportTo("backup")
        controller.cancelPendingAction()
        queued.runNext()

        assertEquals(BackupFailure.DOCUMENT_CANCELLED, state.failure)
        assertEquals(null, documents.bytes)
    }

    private fun controller(
        store: MutableBackupStore,
        documents: MemoryDocumentStore,
        resolver: BackupMediaIdentityResolver = VerifiedMediaResolver,
        publish: (BackupUiState) -> Unit,
    ) = BackupController(
        store = store,
        restoreTarget = store,
        documentStore = documents,
        mediaIdentityResolver = resolver,
        installationIdProvider = { "install-a" },
        publishState = publish,
        onRestoreApplied = {},
        now = { 99 },
        executor = Executor { it.run() },
    )

    private fun password() = "correct horse battery".toCharArray()

    private fun snapshot(): UserCategorySnapshot {
        val category = UserCategory(
            id = UserCategoryId("category"),
            displayName = "Kediler",
            createdAtEpochMillis = 10,
        )
        val decision = CategoryDecision(
            categoryId = category.id,
            media = CategoryMediaIdentity(
                volumeName = "external_primary",
                mediaStoreId = 42,
                contentUri = "content://media/external_primary/images/media/42",
                kind = MediaKind.IMAGE,
                modifiedEpochSeconds = 123,
                sizeBytes = 456,
            ),
            kind = CategoryDecisionKind.POSITIVE_EXAMPLE,
            evidenceVectorSpaceId = "space-v1",
            createdAtEpochMillis = 20,
        )
        return UserCategorySnapshot(listOf(category), listOf(decision))
    }

    private fun emptySnapshot() = UserCategorySnapshot(emptyList(), emptyList())

}

private object VerifiedMediaResolver : BackupMediaIdentityResolver {
    override fun createProofs(decisions: List<CategoryDecision>) = BackupMediaProofResult.Success(
        decisions.associate { it.media.stableKey to BACKUP_TEST_HASH },
    )

    override fun verify(
        decisions: List<CategoryDecision>,
        sha256ByDecisionEntityId: Map<String, String>,
    ) = BackupMediaVerificationResult.Success(sha256ByDecisionEntityId.keys)
}

private const val BACKUP_TEST_HASH =
    "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"

private class MemoryDocumentStore : BackupDocumentStore {
    var bytes: ByteArray? = null

    override fun write(documentId: String, bytes: ByteArray): Boolean {
        this.bytes = bytes.copyOf()
        return true
    }

    override fun read(documentId: String): BackupDocumentReadResult = bytes?.let {
        BackupDocumentReadResult.Success(it.copyOf())
    } ?: BackupDocumentReadResult.MissingOrUnreadable
}

private class QueuedExecutor : Executor {
    private var pending: Runnable? = null

    override fun execute(command: Runnable) {
        check(pending == null)
        pending = command
    }

    fun runNext() {
        pending.also { pending = null }?.run()
    }
}

private class MutableBackupStore(
    var snapshot: UserCategorySnapshot,
) : UserCategoryStore, UserCategoryRestoreTarget {
    override fun readAll() = UserCategoryReadResult.Success(snapshot)

    override fun createWithPositiveExample(
        category: UserCategory,
        positiveExample: CategoryDecision,
    ) = UserCategoryWriteResult.Failure

    override fun recordDecision(decision: CategoryDecision) = UserCategoryWriteResult.Failure

    override fun recordDecisions(decisions: List<CategoryDecision>) =
        UserCategoryWriteResult.Failure

    override fun applyRestorePlan(plan: UserCategoryRestorePlan): UserCategoryRestoreApplyResult {
        if (snapshot != plan.expectedCurrent) return UserCategoryRestoreApplyResult.Conflict
        snapshot = UserCategorySnapshot(
            categories = snapshot.categories + plan.categoriesToAdd,
            decisions = snapshot.decisions + plan.decisionsToAdd,
        )
        return if (plan.appliedCount == 0) {
            UserCategoryRestoreApplyResult.NoChanges
        } else {
            UserCategoryRestoreApplyResult.Applied(
                plan.categoriesToAdd.size,
                plan.decisionsToAdd.size,
            )
        }
    }

    override fun close() = Unit
}
