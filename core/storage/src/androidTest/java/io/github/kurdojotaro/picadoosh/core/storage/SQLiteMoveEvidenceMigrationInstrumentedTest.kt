package io.github.kurdojotaro.picadoosh.core.storage

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaStoreVolumeSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreListResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveCheckEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveEvidenceOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveEvent
import io.github.kurdojotaro.picadoosh.core.contracts.MoveFingerprintVerification
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalLookupResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalMutationResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalService
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationLink
import io.github.kurdojotaro.picadoosh.core.contracts.MovePreconditions
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetOptionId
import io.github.kurdojotaro.picadoosh.core.contracts.PostUpdateResolution
import io.github.kurdojotaro.picadoosh.core.contracts.SafeMoveRequest
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SQLiteMoveEvidenceMigrationInstrumentedTest {
    private lateinit var context: Context
    private lateinit var databaseName: String
    private var store: SQLiteMoveJournalStore? = null

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        databaseName = SQLiteMoveJournalStore.TEST_DATABASE_PREFIX +
            UUID.randomUUID().toString().replace("-", "") + ".db"
    }

    @After
    fun tearDown() {
        store?.close()
        require(databaseName.startsWith(SQLiteMoveJournalStore.TEST_DATABASE_PREFIX))
        require(databaseName != SQLiteMoveJournalStore.DATABASE_NAME)
        context.deleteDatabase(databaseName)
    }

    @Test
    fun strongApprovalPreflightAndPostflightEvidenceSurviveReopen() {
        var service = MoveJournalService(openStore())
        var record = service.create(request, 1, "session-1", approval).applied()
        record = service.apply(record, MoveEvent.UserApprovalRecorded(record.scope, true), 2)
        record = service.apply(record, MoveEvent.WriteAuthorizationRecorded(record.scope, true), 3)
        record = service.apply(
            record,
            MoveEvent.PreconditionsChecked(record.scope, safePreconditions, preflightEvidence),
            4,
        )
        record = service.apply(record, MoveEvent.JournalPersisted(record.scope), 5)
        record = service.apply(record, MoveEvent.UpdateDispatched(record.scope), 6)
        record = service.apply(
            record,
            MoveEvent.PostUpdateResolved(
                record.scope,
                PostUpdateResolution.TARGET_STATE_VERIFIED,
                targetEvidence,
            ),
            7,
        )
        closeStore()

        service = MoveJournalService(openStore())
        val persisted = (service.read(record.scope) as MoveJournalLookupResult.Found).record
        assertEquals(approval, persisted.approvalEvidence)
        assertEquals(preflightEvidence, persisted.preflightEvidence)
        assertEquals(targetEvidence, persisted.postflightEvidence)
    }

    @Test
    fun versionOneRecordMigratesWithoutInventedEvidence() {
        createVersionOneDatabase(insertLegacyRecord = true)

        val service = MoveJournalService(openStore())
        val record = (service.read(request.scope) as MoveJournalLookupResult.Found).record
        assertNull(record.approvalEvidence)
        assertNull(record.preflightEvidence)
        assertNull(record.postflightEvidence)
        closeStore()

        openRaw(readOnly = true).use { database ->
            assertEquals(3, database.version)
            assertTrue("approved_target_option_id" in database.itemColumns())
            assertTrue("approved_owner_package" in database.itemColumns())
        }
    }

    @Test
    fun versionTwoRecordMigratesWithoutInventingOwnerEvidence() {
        createVersionOneDatabase(insertLegacyRecord = true)
        SQLiteMoveJournalStore.createForTest(context, databaseName, 2).use { versionTwoStore ->
            // Opening through the helper performs the v1 -> v2 schema step. The current v3
            // reader deliberately cannot interpret that intermediate schema because its strong
            // owner-evidence columns do not exist until v3.
            assertEquals(JournalStoreListResult.Failure, versionTwoStore.readAll())
        }
        openRaw(readOnly = true).use { database ->
            assertEquals(2, database.version)
            assertTrue("approved_target_option_id" in database.itemColumns())
            assertFalse("approved_owner_package" in database.itemColumns())
        }

        val record = (MoveJournalService(openStore()).read(request.scope) as MoveJournalLookupResult.Found).record
        assertNull(record.approvalEvidence)
        closeStore()
        openRaw(readOnly = true).use { database ->
            assertEquals(3, database.version)
            assertTrue("approved_owner_package" in database.itemColumns())
        }
    }

    @Test
    fun failedMigrationRollsBackAllEarlierAlterStatements() {
        createVersionOneDatabase(
            insertLegacyRecord = false,
            precreateSecondMigrationColumn = true,
        )

        val result = MoveJournalService(openStore()).read(request.scope)
        closeStore()
        assertEquals(MoveJournalLookupResult.StorageFailure, result)

        openRaw(readOnly = true).use { database ->
            assertEquals(1, database.version)
            val columns = database.itemColumns()
            assertFalse("approved_target_option_id" in columns)
            assertTrue("approved_media_kind" in columns)
        }
    }

    private fun openStore(): SQLiteMoveJournalStore {
        closeStore()
        return SQLiteMoveJournalStore.createForTest(context, databaseName).also { store = it }
    }

    private fun closeStore() {
        store?.close()
        store = null
    }

    private fun openRaw(readOnly: Boolean): SQLiteDatabase {
        closeStore()
        val flags = if (readOnly) SQLiteDatabase.OPEN_READONLY else SQLiteDatabase.OPEN_READWRITE
        return SQLiteDatabase.openDatabase(context.getDatabasePath(databaseName).path, null, flags)
    }

    private fun SQLiteDatabase.itemColumns(): Set<String> =
        rawQuery("PRAGMA table_info(move_item)", null).use { cursor ->
            buildSet {
                val nameColumn = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) add(cursor.getString(nameColumn))
            }
        }

    private fun createVersionOneDatabase(
        insertLegacyRecord: Boolean,
        precreateSecondMigrationColumn: Boolean = false,
    ) {
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(databaseName), null).use { db ->
            db.execSQL(V1_OPERATION_TABLE)
            db.execSQL(V1_ITEM_TABLE)
            if (precreateSecondMigrationColumn) {
                db.execSQL("ALTER TABLE move_item ADD COLUMN approved_media_kind TEXT")
            }
            if (insertLegacyRecord) {
                db.execSQL(
                    "INSERT INTO move_operation(operation_id, operation_outcome, created_at, " +
                        "updated_at, last_process_session) VALUES ('operation-1','PENDING',1,1,'legacy')",
                )
                db.execSQL(
                    "INSERT INTO move_item(operation_id,item_id,phase,item_outcome,source_uri," +
                        "source_volume,source_media_store_id,source_display_name," +
                        "source_relative_path,source_size_bytes,source_modified_seconds," +
                        "source_generation,target_volume,target_relative_path,target_display_name," +
                        "created_at,updated_at,last_process_session,record_version) VALUES " +
                        "('operation-1','item-1','AWAITING_USER_APPROVAL','PENDING'," +
                        "'content://synthetic/item-1','external_primary',1,'synthetic.jpg'," +
                        "'DCIM/TestSource/',128,1,1,'external_primary','DCIM/Silinecekler/'," +
                        "'synthetic.jpg',1,1,'legacy',0)",
                )
            }
            db.version = 1
        }
    }

    private fun MoveJournalService.apply(
        current: io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecord,
        event: MoveEvent,
        now: Long,
    ) = transition(current.scope, current.recordVersion, event, now, "session-1").applied()

    private fun MoveJournalMutationResult.applied() =
        (this as MoveJournalMutationResult.Applied).record

    private companion object {
        val request = SafeMoveRequest(
            MoveOperationLink(MoveOperationId("operation-1")),
            MoveSourceIdentity(
                MoveItemId("item-1"),
                "content://synthetic/item-1",
                "external_primary",
                1,
            ),
            MoveSourceRevision("synthetic.jpg", "DCIM/TestSource/", 128, 1, 1),
            MoveTarget("external_primary", "DCIM/Silinecekler/", "synthetic.jpg"),
        )
        val approval = MoveApprovalEvidence(
            request,
            MoveTargetOptionId("A"),
            MediaKind.IMAGE,
            "image/jpeg",
            MediaStoreVolumeSnapshot("external_primary", "v1", 5),
            syntheticContentSha256 = "a".repeat(64),
            syntheticFingerprintVerified = true,
            expectedOwnerPackageName = "fixture.owner",
        )
        val safePreconditions = MovePreconditions(true, true, true, true, true, true, true)
        val preflightEvidence = MoveCheckEvidence(
            request.scope,
            MoveEvidenceOutcome.MATCHED_PRE_UPDATE,
            MediaStoreVolumeSnapshot("external_primary", "v1", 6),
            1,
            MoveQueryVisibility.COMPLETE,
            0,
            MoveFingerprintVerification.MATCHED,
            "a".repeat(64),
            "DCIM/TestSource/",
            "synthetic.jpg",
            4,
            observedOwnerPackageName = "fixture.owner",
        )
        val targetEvidence = preflightEvidence.copy(
            outcome = MoveEvidenceOutcome.TARGET_VERIFIED,
            itemGenerationModified = 2,
            targetCandidateCount = 1,
            observedRelativePath = "DCIM/Silinecekler/",
            checkedAtEpochMillis = 7,
        )

        const val V1_OPERATION_TABLE = """
            CREATE TABLE move_operation (operation_id TEXT PRIMARY KEY NOT NULL,
            undo_of TEXT REFERENCES move_operation(operation_id), operation_outcome TEXT NOT NULL,
            created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
            last_process_session TEXT NOT NULL)
        """
        const val V1_ITEM_TABLE = """
            CREATE TABLE move_item (operation_id TEXT NOT NULL REFERENCES move_operation(operation_id),
            item_id TEXT NOT NULL, phase TEXT NOT NULL, item_outcome TEXT NOT NULL,
            source_uri TEXT NOT NULL, source_volume TEXT NOT NULL,
            source_media_store_id INTEGER NOT NULL, source_display_name TEXT NOT NULL,
            source_relative_path TEXT NOT NULL, source_size_bytes INTEGER NOT NULL,
            source_modified_seconds INTEGER NOT NULL, source_generation INTEGER,
            target_volume TEXT NOT NULL, target_relative_path TEXT NOT NULL,
            target_display_name TEXT NOT NULL, user_approved INTEGER, user_approval_at INTEGER,
            write_authorized INTEGER, write_authorization_at INTEGER,
            pre_write_access_valid INTEGER, pre_source_readable INTEGER,
            pre_identity_matches INTEGER, pre_revision_matches INTEGER, pre_same_volume INTEGER,
            pre_target_compatible INTEGER, pre_target_name_available INTEGER,
            preconditions_checked_at INTEGER, journal_persisted_at INTEGER,
            journal_persistence_failed_at INTEGER, update_dispatched_at INTEGER,
            update_observation TEXT, update_affected_rows INTEGER, update_observed_at INTEGER,
            post_resolution TEXT, post_resolved_at INTEGER, failure_reason TEXT,
            unknown_reason TEXT, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
            last_process_session TEXT NOT NULL, record_version INTEGER NOT NULL,
            PRIMARY KEY (operation_id, item_id))
        """
    }
}
