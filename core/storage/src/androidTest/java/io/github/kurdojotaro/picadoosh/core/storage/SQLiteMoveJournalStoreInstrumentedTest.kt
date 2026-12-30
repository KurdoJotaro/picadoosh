package io.github.kurdojotaro.picadoosh.core.storage

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaStoreVolumeSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveCheckEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveEvidenceOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveFingerprintVerification
import io.github.kurdojotaro.picadoosh.core.contracts.MoveEvent
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemPhase
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalLookupResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalMutationResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalService
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationLink
import io.github.kurdojotaro.picadoosh.core.contracts.MovePreconditions
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MoveRecoveryDisposition
import io.github.kurdojotaro.picadoosh.core.contracts.MoveRecoveryScanResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetOptionId
import io.github.kurdojotaro.picadoosh.core.contracts.PostUpdateResolution
import io.github.kurdojotaro.picadoosh.core.contracts.SafeMoveRequest
import java.io.FileOutputStream
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SQLiteMoveJournalStoreInstrumentedTest {
    private lateinit var context: Context
    private lateinit var databaseName: String
    private var openStore: SQLiteMoveJournalStore? = null

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        databaseName = SQLiteMoveJournalStore.TEST_DATABASE_PREFIX +
            UUID.randomUUID().toString().replace("-", "") + ".db"
        assertNotEquals(SQLiteMoveJournalStore.DATABASE_NAME, databaseName)
        assertFalse(context.getDatabasePath(databaseName).exists())
    }

    @After
    fun tearDown() {
        openStore?.close()
        require(databaseName.startsWith(SQLiteMoveJournalStore.TEST_DATABASE_PREFIX))
        require(databaseName != SQLiteMoveJournalStore.DATABASE_NAME)
        context.deleteDatabase(databaseName)
        assertFalse(context.getDatabasePath(databaseName).exists())
    }

    @Test
    fun databaseAndExpectedTablesAreCreatedInIsolatedTestStorage() {
        initializeSchema()

        openRawDatabase(readOnly = true).use { database ->
            val tables = database.rawQuery(
                "SELECT name FROM sqlite_master WHERE type = 'table' " +
                    "AND name IN ('move_operation', 'move_item') ORDER BY name",
                null,
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }
            assertEquals(listOf("move_item", "move_operation"), tables)
        }
        assertFalse(context.getDatabasePath(SQLiteMoveJournalStore.DATABASE_NAME).exists())
    }

    @Test
    fun testFactoryRejectsProductionDatabaseNameWithoutOpeningIt() {
        assertThrows(IllegalArgumentException::class.java) {
            SQLiteMoveJournalStore.createForTest(
                context,
                SQLiteMoveJournalStore.DATABASE_NAME,
            )
        }
        assertFalse(context.getDatabasePath(SQLiteMoveJournalStore.DATABASE_NAME).exists())
    }

    @Test
    fun operationAndItemCanBeInsertedAndReadBack() {
        val service = MoveJournalService(newStore())
        val created = service.create(request, 1, "session-1", approval).appliedRecord()

        val read = service.read(created.scope) as MoveJournalLookupResult.Found
        assertEquals(created, read.record)
        assertEquals(approval, read.record.approvalEvidence)
    }

    @Test
    fun duplicateOperationIdIsRejectedByRealConstraint() {
        val service = MoveJournalService(newStore())
        service.create(request, 1, "session-1").appliedRecord()

        val duplicate = service.create(
            requestFor(MoveItemId("item-2")),
            2,
            "session-1",
        )
        assertEquals(MoveJournalMutationResult.Conflict, duplicate)
    }

    @Test
    fun failedItemInsertRollsBackOperationInsert() {
        initializeSchema()
        openRawDatabase().use { database ->
            database.execSQL(
                "CREATE TRIGGER fail_test_item_insert BEFORE INSERT ON move_item " +
                    "BEGIN SELECT RAISE(ABORT, 'intentional test rollback'); END",
            )
        }

        val result = MoveJournalService(newStore()).create(request, 1, "session-1")
        assertEquals(MoveJournalMutationResult.Conflict, result)
        closeStore()

        openRawDatabase(readOnly = true).use { database ->
            val count = database.rawQuery(
                "SELECT COUNT(*) FROM move_operation WHERE operation_id = ?",
                arrayOf(operation.operationId.value),
            ).use { cursor ->
                cursor.moveToFirst()
                cursor.getInt(0)
            }
            assertEquals(0, count)
        }
    }

    @Test
    fun invalidTransitionIsRejectedWithoutChangingDatabase() {
        val service = MoveJournalService(newStore())
        val created = service.create(request, 1, "session-1").appliedRecord()

        val rejected = service.transition(
            created.scope,
            created.recordVersion,
            MoveEvent.UpdateDispatched(created.scope),
            2,
            "session-1",
        )
        assertEquals(MoveJournalMutationResult.Rejected, rejected)
        assertEquals(created, (service.read(created.scope) as MoveJournalLookupResult.Found).record)
    }

    @Test
    fun failedJournalWriteDoesNotOpenDispatchGate() {
        var service = MoveJournalService(newStore())
        var record = service.create(request, 1, "session-1", approval).appliedRecord()
        record = service.apply(record, MoveEvent.UserApprovalRecorded(record.scope, true), 2)
        record = service.apply(record, MoveEvent.WriteAuthorizationRecorded(record.scope, true), 3)
        record = service.apply(
            record,
            MoveEvent.PreconditionsChecked(record.scope, safePreconditions, preflightEvidence),
            4,
        )
        closeStore()
        openRawDatabase().use { database ->
            database.execSQL(
                "CREATE TRIGGER fail_test_item_update BEFORE UPDATE ON move_item " +
                    "BEGIN SELECT RAISE(ABORT, 'intentional journal failure'); END",
            )
        }

        service = MoveJournalService(newStore())
        val journalFailure = service.transition(
            record.scope,
            record.recordVersion,
            MoveEvent.JournalPersisted(record.scope),
            5,
            "session-1",
        )
        assertEquals(MoveJournalMutationResult.StorageFailure, journalFailure)
        val unchanged = (service.read(record.scope) as MoveJournalLookupResult.Found).record
        assertEquals(MoveItemPhase.AWAITING_JOURNAL, unchanged.phase)

        val dispatch = service.transition(
            unchanged.scope,
            unchanged.recordVersion,
            MoveEvent.UpdateDispatched(unchanged.scope),
            6,
            "session-1",
        )
        assertEquals(MoveJournalMutationResult.Rejected, dispatch)
    }

    @Test
    fun closeAndNewHelperPreserveJournalRecord() {
        var service = MoveJournalService(newStore())
        var record = service.create(request, 1, "old-session", approval).appliedRecord()
        record = service.apply(record, MoveEvent.UserApprovalRecorded(record.scope, true), 2)
        closeStore()

        service = MoveJournalService(newStore())
        assertEquals(record, (service.read(record.scope) as MoveJournalLookupResult.Found).record)
    }

    @Test
    fun terminateTestProcessAfterPersistingBothDispatchBoundaries() {
        val (before, after) = processDeathDatabases() ?: return
        require(listOf(before, after).none { context.getDatabasePath(it).exists() })
        val beforeStore = SQLiteMoveJournalStore.createForTest(context, before)
        val beforeService = MoveJournalService(beforeStore)
        val record = beforeService.create(request, 1, "session-1", approval).appliedRecord()
        beforeService.apply(record, MoveEvent.UserApprovalRecorded(record.scope, true), 2)
        val afterStore = SQLiteMoveJournalStore.createForTest(context, after)
        MoveJournalService(afterStore).advanceToDispatched()
        // The host starts a new runner after observing this intentional process kill.
        android.os.Process.killProcess(android.os.Process.myPid())
    }

    @Test
    fun verifyBothDispatchBoundariesAfterTestProcessDeath() {
        val (before, after) = processDeathDatabases() ?: return
        try {
            require(listOf(before, after).all { context.getDatabasePath(it).exists() })
            SQLiteMoveJournalStore.createForTest(context, before).use { store ->
                val scan = MoveJournalService(store).finalizeInterruptedBeforeDispatch("new-session", 10)
                    as MoveRecoveryScanResult.Available
                assertEquals(MoveRecoveryDisposition.TERMINAL, scan.assessments.single().disposition)
                assertEquals(MoveItemOutcome.FAILED, scan.assessments.single().safeOutcome)
            }
            SQLiteMoveJournalStore.createForTest(context, after).use { store ->
                val scan = MoveJournalService(store).finalizeInterruptedBeforeDispatch("new-session", 10)
                    as MoveRecoveryScanResult.Available
                assertEquals(MoveRecoveryDisposition.RECONCILIATION_REQUIRED, scan.assessments.single().disposition)
                assertEquals(MoveItemOutcome.UNKNOWN, scan.assessments.single().safeOutcome)
            }
        } finally {
            context.deleteDatabase(before)
            context.deleteDatabase(after)
        }
    }

    private fun processDeathDatabases(): Pair<String, String>? {
        val token = InstrumentationRegistry.getArguments().getString("moveRecoveryToken")
        assumeTrue("Run as a host-driven two-process test", token != null)
        if (token == null) return null
        require(token.matches(Regex("[a-f0-9]{32}")))
        val prefix = SQLiteMoveJournalStore.TEST_DATABASE_PREFIX + token
        return "${prefix}_before.db" to "${prefix}_after.db"
    }

    @Test
    fun restartRetiresUndispatchedConsentAndReleasesTheExactItem() {
        var service = MoveJournalService(newStore())
        var row = service.create(request, 1, "old-session", approval).appliedRecord()
        row = service.apply(row, MoveEvent.UserApprovalRecorded(row.scope, true), 2)
        val next = request.copy(operation = MoveOperationLink(MoveOperationId("fresh-after-restart")))
        assertEquals(MoveJournalMutationResult.Conflict,
            service.create(next, 3, "old-session", approval.copy(request = next)))
        closeStore()

        service = MoveJournalService(newStore())
        val scan = service.finalizeInterruptedBeforeDispatch("new-session", 4)
            as MoveRecoveryScanResult.Available
        assertEquals(MoveRecoveryDisposition.TERMINAL, scan.assessments.single().disposition)
        val retired = (service.read(row.scope) as MoveJournalLookupResult.Found).record
        assertEquals(MoveItemOutcome.FAILED, retired.itemOutcome)
        assertEquals(null, retired.updateDispatchedAtEpochMillis)
        assertEquals(MoveJournalMutationResult.Conflict,
            service.transition(row.scope, row.recordVersion,
                MoveEvent.WriteAuthorizationRecorded(row.scope, true), 5, "old-session"))
        assertTrue(service.create(next, 6, "new-session", approval.copy(request = next))
            is MoveJournalMutationResult.Applied)
    }

    @Test
    fun dispatchedRecordReopensAsUnknownReconciliationRequired() {
        val dispatched = MoveJournalService(newStore()).advanceToDispatched()
        closeStore()

        val scan = MoveJournalService(newStore()).finalizeInterruptedBeforeDispatch("new-session", 10)
            as MoveRecoveryScanResult.Available
        val assessment = scan.assessments.single()
        assertEquals(MoveItemPhase.UPDATE_DISPATCHED, dispatched.phase)
        assertEquals(MoveRecoveryDisposition.RECONCILIATION_REQUIRED, assessment.disposition)
        assertEquals(MoveItemOutcome.UNKNOWN, assessment.safeOutcome)
    }

    @Test
    fun terminalResultSurvivesCloseAndReopen() {
        val service = MoveJournalService(newStore())
        var record = service.advanceToDispatched()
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

        val reopened = MoveJournalService(newStore())
        val persisted = (reopened.read(record.scope) as MoveJournalLookupResult.Found).record
        val scan = reopened.classifyRecovery("new-session") as MoveRecoveryScanResult.Available
        assertEquals(MoveItemOutcome.SUCCEEDED, persisted.itemOutcome)
        assertEquals(MoveRecoveryDisposition.TERMINAL, scan.assessments.single().disposition)
    }

    @Test
    fun corruptTestDatabaseIsNotSilentlyDeletedOrReset() {
        initializeSchema()
        val databaseFile = context.getDatabasePath(databaseName)
        val corruptionMarker = "PICADOOSH_INTENTIONAL_TEST_CORRUPTION".encodeToByteArray()
        FileOutputStream(databaseFile, false).use { it.write(corruptionMarker) }

        val result = MoveJournalService(newStore()).read(request.scope)
        closeStore()
        assertEquals(MoveJournalLookupResult.StorageFailure, result)
        assertTrue(databaseFile.exists())
        assertArrayEquals(corruptionMarker, databaseFile.readBytes())
    }

    @Test
    fun unknownSchemaVersionIsRejectedWithoutResettingData() {
        val databaseFile = context.getDatabasePath(databaseName)
        SQLiteDatabase.openOrCreateDatabase(databaseFile, null).use { database ->
            database.execSQL("CREATE TABLE test_marker (value TEXT NOT NULL)")
            database.execSQL("INSERT INTO test_marker(value) VALUES ('preserve-me')")
            database.version = SQLiteMoveJournalStore.DATABASE_VERSION + 1
        }

        val result = MoveJournalService(newStore()).read(request.scope)
        closeStore()
        assertEquals(MoveJournalLookupResult.StorageFailure, result)

        openRawDatabase(readOnly = true).use { database ->
            val marker = database.rawQuery("SELECT value FROM test_marker", null).use { cursor ->
                cursor.moveToFirst()
                cursor.getString(0)
            }
            assertEquals("preserve-me", marker)
            assertEquals(SQLiteMoveJournalStore.DATABASE_VERSION + 1, database.version)
        }
    }

    @Test
    fun undoLinkPersistsAcrossHelperReopen() {
        var service = MoveJournalService(newStore())
        val original = service.create(request, 1, "session-1").appliedRecord()
        val undoOperation = MoveOperationLink(
            MoveOperationId("operation-undo"),
            undoOf = original.scope.operationId,
        )
        val undo = service.create(
            requestFor(itemId, undoOperation),
            2,
            "session-1",
        ).appliedRecord()
        closeStore()

        service = MoveJournalService(newStore())
        val persisted = (service.read(undo.scope) as MoveJournalLookupResult.Found).record
        assertEquals(original.scope.operationId, persisted.request.operation.undoOf)
        assertEquals(MoveItemPhase.AWAITING_USER_APPROVAL, persisted.phase)
    }

    private fun initializeSchema() {
        val store = newStore()
        assertEquals(JournalStoreReadResult.Missing, store.read(request.scope))
        closeStore()
    }

    private fun newStore(): SQLiteMoveJournalStore {
        closeStore()
        return SQLiteMoveJournalStore.createForTest(context, databaseName).also { openStore = it }
    }

    private fun closeStore() {
        openStore?.close()
        openStore = null
    }

    private fun openRawDatabase(readOnly: Boolean = false): SQLiteDatabase {
        closeStore()
        val flags = if (readOnly) SQLiteDatabase.OPEN_READONLY else SQLiteDatabase.OPEN_READWRITE
        return SQLiteDatabase.openDatabase(context.getDatabasePath(databaseName).path, null, flags)
    }

    private fun MoveJournalService.advanceToDispatched(): MoveJournalRecord {
        var record = create(request, 1, "old-session", approval).appliedRecord()
        record = apply(record, MoveEvent.UserApprovalRecorded(record.scope, true), 2)
        record = apply(record, MoveEvent.WriteAuthorizationRecorded(record.scope, true), 3)
        record = apply(
            record,
            MoveEvent.PreconditionsChecked(record.scope, safePreconditions, preflightEvidence),
            4,
        )
        record = apply(record, MoveEvent.JournalPersisted(record.scope), 5)
        return apply(record, MoveEvent.UpdateDispatched(record.scope), 6)
    }

    private fun MoveJournalService.apply(
        record: MoveJournalRecord,
        event: MoveEvent,
        now: Long,
    ): MoveJournalRecord = transition(
        record.scope,
        record.recordVersion,
        event,
        now,
        "session-1",
    ).appliedRecord()

    private fun MoveJournalMutationResult.appliedRecord(): MoveJournalRecord =
        (this as MoveJournalMutationResult.Applied).record

    private companion object {
        val operation = MoveOperationLink(MoveOperationId("operation-1"))
        val itemId = MoveItemId("item-1")
        val request = requestFor(itemId)
        val safePreconditions = MovePreconditions(
            writeAccessStillValid = true,
            sourceIsReadable = true,
            sourceIdentityMatches = true,
            sourceRevisionMatches = true,
            sourceAndTargetShareVolume = true,
            targetPathIsCompatible = true,
            targetNameIsAvailable = true,
        )
        val approval = MoveApprovalEvidence(
            request = request,
            approvedTargetOptionId = MoveTargetOptionId("A"),
            mediaKind = MediaKind.IMAGE,
            mimeType = "image/jpeg",
            approvedVolume = MediaStoreVolumeSnapshot("external_primary", "v1", 5),
        )
        val preflightEvidence = MoveCheckEvidence(
            scope = request.scope,
            outcome = MoveEvidenceOutcome.MATCHED_PRE_UPDATE,
            volume = MediaStoreVolumeSnapshot("external_primary", "v1", 6),
            itemGenerationModified = 1,
            targetVisibility = MoveQueryVisibility.COMPLETE,
            targetCandidateCount = 0,
            fingerprintVerification = MoveFingerprintVerification.NOT_REQUESTED,
            syntheticContentSha256 = null,
            observedRelativePath = "DCIM/TestSource/",
            observedDisplayName = "synthetic.jpg",
            checkedAtEpochMillis = 4,
        )
        val targetEvidence = preflightEvidence.copy(
            outcome = MoveEvidenceOutcome.TARGET_VERIFIED,
            itemGenerationModified = 2,
            targetCandidateCount = 1,
            observedRelativePath = "DCIM/Silinecekler/",
            checkedAtEpochMillis = 7,
        )

        fun requestFor(
            itemId: MoveItemId,
            selectedOperation: MoveOperationLink = operation,
        ) = SafeMoveRequest(
            operation = selectedOperation,
            source = MoveSourceIdentity(
                itemId = itemId,
                contentUri = "content://synthetic/${itemId.value}",
                volumeName = "external_primary",
                mediaStoreId = 1,
            ),
            approvedRevision = MoveSourceRevision(
                displayName = "synthetic.jpg",
                relativePath = "DCIM/TestSource/",
                sizeBytes = 128,
                modifiedEpochSeconds = 1,
                generationModified = 1,
            ),
            target = MoveTarget(
                volumeName = "external_primary",
                relativePath = "DCIM/Silinecekler/",
                displayName = "synthetic.jpg",
            ),
        )
    }
}
