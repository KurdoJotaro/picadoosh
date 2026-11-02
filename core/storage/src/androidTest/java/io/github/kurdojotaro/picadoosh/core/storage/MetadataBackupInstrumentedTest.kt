package io.github.kurdojotaro.picadoosh.core.storage

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreListResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaStoreVolumeSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataEntityType
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalAtomicRestoreResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationLink
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetOptionId
import io.github.kurdojotaro.picadoosh.core.contracts.SafeMoveRequest
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MetadataBackupInstrumentedTest {
    private lateinit var context: Context
    private lateinit var databaseName: String
    private var openStore: SQLiteMoveJournalStore? = null

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        databaseName = SQLiteMoveJournalStore.TEST_DATABASE_PREFIX +
            "m0_03_" + UUID.randomUUID().toString().replace("-", "") + ".db"
        assertFalse(context.getDatabasePath(databaseName).exists())
    }

    @After
    fun tearDown() {
        closeStore()
        require(databaseName.startsWith(SQLiteMoveJournalStore.TEST_DATABASE_PREFIX))
        require(databaseName != SQLiteMoveJournalStore.DATABASE_NAME)
        context.deleteDatabase(databaseName)
        assertFalse(context.getDatabasePath(databaseName).exists())
    }

    @Test
    fun productionCryptoPolicyRoundTripsOnAndroidJcaProvider() {
        val snapshot = MetadataSnapshot(
            schemaVersion = 1,
            createdAtEpochMillis = 123,
            sourceInstallationId = "synthetic-installation",
            records = listOf(
                MetadataBackupRecord(
                    entityType = MetadataEntityType.SETTING,
                    entityId = "synthetic-setting",
                    revision = 1,
                    payload = "synthetic-value",
                ),
            ),
        )
        val password = "correct horse battery staple".toCharArray()

        val encrypted = EncryptedMetadataSnapshotCodec().encrypt(snapshot, password)
        val restored = EncryptedMetadataSnapshotCodec().decrypt(encrypted, password)

        assertEquals(MetadataSnapshotReadResult.Success(snapshot), restored)
        password.fill('\u0000')
    }

    @Test
    fun atomicRestoreSurvivesHelperCloseAndReopen() {
        val record = record("original-operation", "original-item")

        assertEquals(
            MoveJournalAtomicRestoreResult.Applied,
            newStore().restoreAllAtomically(emptyList(), listOf(record)),
        )
        closeStore()

        val records = newStore().readAll() as JournalStoreListResult.Found
        assertEquals(listOf(record), records.records)
    }

    @Test
    fun conflictDoesNotReplaceExistingRecords() {
        val existing = record("existing-operation", "existing-item")
        val incoming = record("incoming-operation", "incoming-item")
        val store = newStore()
        assertEquals(
            MoveJournalAtomicRestoreResult.Applied,
            store.restoreAllAtomically(emptyList(), listOf(existing)),
        )

        assertEquals(
            MoveJournalAtomicRestoreResult.Conflict,
            store.restoreAllAtomically(emptyList(), listOf(incoming)),
        )
        assertEquals(listOf(existing), (store.readAll() as JournalStoreListResult.Found).records)
    }

    @Test
    fun undoDependencyRestoresBeforeDependentRecordEvenWhenInputIsReversed() {
        val original = record("original-operation", "original-item")
        val undo = record(
            operationId = "undo-operation",
            itemId = "undo-item",
            undoOf = original.scope.operationId,
        )

        assertEquals(
            MoveJournalAtomicRestoreResult.Applied,
            newStore().restoreAllAtomically(emptyList(), listOf(undo, original)),
        )
        closeStore()

        assertEquals(
            setOf(original, undo),
            (newStore().readAll() as JournalStoreListResult.Found).records.toSet(),
        )
    }

    private fun newStore(): SQLiteMoveJournalStore {
        closeStore()
        return SQLiteMoveJournalStore.createForTest(context, databaseName).also { openStore = it }
    }

    private fun closeStore() {
        openStore?.close()
        openStore = null
    }

    private fun record(
        operationId: String,
        itemId: String,
        undoOf: MoveOperationId? = null,
    ): MoveJournalRecord {
        val request = SafeMoveRequest(
            operation = MoveOperationLink(MoveOperationId(operationId), undoOf),
            source = MoveSourceIdentity(
                itemId = MoveItemId(itemId),
                contentUri = "content://synthetic/$itemId",
                volumeName = "external_primary",
                mediaStoreId = itemId.hashCode().toLong().and(Long.MAX_VALUE),
            ),
            approvedRevision = MoveSourceRevision(
                displayName = "$itemId.jpg",
                relativePath = "Pictures/PicadooshSynthetic/",
                sizeBytes = 128,
                modifiedEpochSeconds = 1,
                generationModified = 1,
            ),
            target = MoveTarget(
                volumeName = "external_primary",
                relativePath = "Pictures/PicadooshSyntheticTarget/",
                displayName = "$itemId.jpg",
            ),
        )
        return MoveJournalRecord.initial(
            request = request,
            nowEpochMillis = 1,
            processSessionId = "synthetic-session",
            approvalEvidence = MoveApprovalEvidence(
                request = request,
                approvedTargetOptionId = MoveTargetOptionId("ST-01-B"),
                mediaKind = MediaKind.IMAGE,
                mimeType = "image/jpeg",
                approvedVolume = MediaStoreVolumeSnapshot("external_primary", "synthetic", 1),
            ),
        )
    }
}
