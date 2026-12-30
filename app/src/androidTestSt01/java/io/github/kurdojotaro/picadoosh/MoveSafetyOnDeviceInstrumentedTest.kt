package io.github.kurdojotaro.picadoosh

import android.os.SystemClock
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.*
import io.github.kurdojotaro.picadoosh.core.storage.*
import java.io.File
import java.util.UUID
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MoveSafetyOnDeviceInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun selectedUriHashMeasuresOnlyTheTwoKnownFixtures() {
        val reader = AndroidSelectedMoveContentReader(context.contentResolver)
        val entries = listOf(
            M0SyntheticMovePolicy.image to MoveSourceIdentity(MoveItemId("external_primary:1000000019"),
                "content://media/external_primary/images/media/1000000019", "external_primary", 1000000019L),
            M0SyntheticMovePolicy.video to MoveSourceIdentity(MoveItemId("external_primary:1000000023"),
                "content://media/external_primary/video/media/1000000023", "external_primary", 1000000023L),
        )
        entries.forEach { (fixture, source) ->
            val samples = List(9) {
                val start = SystemClock.elapsedRealtimeNanos()
                val pre = reader.sha256(source, fixture.sizeBytes)
                val post = reader.sha256(source, fixture.sizeBytes)
                val duration = SystemClock.elapsedRealtimeNanos() - start
                assertEquals(fixture.sha256.lowercase(), pre)
                assertEquals(pre, post)
                duration
            }.sorted()
            Log.i("MoveSafetyEvidence", "Hash pair ${fixture.mediaKind}: ${fixture.sizeBytes} B, median=${samples[4]} ns, max=${samples.last()} ns")
            assertNull(reader.sha256(source, fixture.sizeBytes - 1))
        }
    }

    @Test fun importantBackupWritesAnAuthenticatedFileAndHistoryRemainsInactive() {
        val id = UUID.randomUUID().toString()
        val directory = File(context.cacheDir, "move-safety-$id")
        check(directory.mkdir())
        val stateStore = AndroidAutomaticBackupStateStore(context, "move-safety/$id/state.bin")
        val vault = AndroidLocalBackupKeyVault("picadoosh.test.move-safety.$id")
        val codec = EncryptedMetadataSnapshotCodec()
        val password = "disposable move safety phrase".toCharArray()
        val setup = codec.createHybridSetup(password)
        try {
            val activeMoveStore = SQLiteMoveJournalStore(context)
            val verified = activeMoveStore.use { store ->
                val rows = (store.readAll() as JournalStoreListResult.Found).records
                    .filter { it.scope.operationId.value.startsWith("product-st01-") && it.itemOutcome == MoveItemOutcome.SUCCEEDED }
                assertEquals(setOf(1000000019L, 1000000023L), rows.map { it.request.source.mediaStoreId }.toSet())
                val eligible = rows.map { "${it.scope.operationId.value}/${it.scope.itemId.value}" }.toSet()
                val snapshot = (MoveJournalSnapshotService(store).createSnapshot(1, id)
                    as MoveJournalSnapshotResult.Success).snapshot
                snapshot.copy(records = snapshot.records.filter { it.entityId in eligible }).let {
                    it.copy(records = it.canonicalRecords())
                }
            }
            val tree = PrivateFileTree(directory)
            assertTrue(stateStore.save(AutomaticBackupProfileState(
                treeUri = tree.uri, recoveryMaterial = setup.recoveryMaterial,
                sealedLocalMasterKey = requireNotNull(vault.seal(setup.masterKey)),
                status = AutomaticBackupStatusSnapshot(enabled = true, runState = AutomaticBackupRunState.PENDING),
            )))
            val engine = AutomaticBackupEngine(stateStore, vault, tree, {
                BackupSnapshotAssemblyResult.Success(verified, BackupExportSummary(0, 0, 0, 0))
            })
            val task = FutureTask { engine.run(AutomaticBackupTrigger.IMPORTANT_OPERATION) }
            val scheduler = context.getSystemService(JobScheduler::class.java)!!
            val jobId = St01BackupProbeJobService.JOB_ID
            assertNull(scheduler.getPendingJob(jobId))
            assertTrue(St01BackupProbeJobService.nextTask.compareAndSet(null, task))
            val result = try {
                assertEquals(JobScheduler.RESULT_SUCCESS, scheduler.schedule(
                    JobInfo.Builder(jobId, ComponentName(context, St01BackupProbeJobService::class.java))
                        .setOverrideDeadline(0L)
                        .build(),
                ))
                task.get(45, TimeUnit.SECONDS) as AutomaticBackupRunResult.Success
            } finally {
                scheduler.cancel(jobId)
                St01BackupProbeJobService.nextTask.compareAndSet(task, null)
            }
            val document = result.state.verifiedBackups.single()
            val actual = (tree.read(document.documentUri) as BackupDocumentReadResult.Success).bytes
            assertEquals(verified, (codec.decrypt(actual, password) as MetadataSnapshotReadResult.Success).snapshot)
            assertEquals(setOf(BackupCheckpointKind.IMPORTANT_OPERATION), document.kinds)
            assertEquals(1, directory.listFiles()!!.size)
            val archived = (UserCategoryBackupDecoder.decode(verified) as UserCategoryBackupDecodeResult.Success)
            assertEquals(verified.records.size, archived.moveHistory.size)
            assertTrue(archived.snapshot.decisions.isEmpty())
        } finally {
            password.fill('\u0000')
            setup.masterKey.fill(0)
            stateStore.clear()
            vault.delete()
            directory.listFiles()?.forEach { it.delete() }
            directory.delete()
        }
    }

    private class PrivateFileTree(private val directory: File) : AutomaticBackupTreeStore {
        val uri = "content://picadoosh.test/move-safety/"
        private fun file(document: String): File? = document.removePrefix(uri)
            .takeIf { document.startsWith(uri) && it.matches(Regex("picadoosh-auto-[a-f0-9]+\\.(partial|picadoosh)")) }
            ?.let { File(directory, it) }
        override fun hasPersistedWritePermission(treeUri: String) = treeUri == uri
        override fun isWithinTree(treeUri: String, documentUri: String) = treeUri == uri && file(documentUri) != null
        override fun createPartial(treeUri: String, displayName: String) =
            (uri + displayName).takeIf { hasPersistedWritePermission(treeUri) && file(it)?.createNewFile() == true }
        override fun write(documentUri: String, bytes: ByteArray) = file(documentUri)?.let {
            it.writeBytes(bytes)
            true
        } ?: false
        override fun read(documentUri: String): BackupDocumentReadResult =
            file(documentUri)?.takeIf(File::isFile)?.let { BackupDocumentReadResult.Success(it.readBytes()) }
                ?: BackupDocumentReadResult.MissingOrUnreadable
        override fun rename(documentUri: String, displayName: String): String? =
            (uri + displayName).takeIf { name ->
                val destination = file(name) ?: return@takeIf false
                !destination.exists() && file(documentUri)?.renameTo(destination) == true
            }
        override fun delete(documentUri: String) = file(documentUri)?.delete() == true
    }
}
