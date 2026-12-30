package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveJournalServiceTest {
    @Test
    fun `strong approval and preflight evidence are required before dispatch`() {
        var record = service.create(request, 1, "session-1", approval).appliedRecord()
        record = service.apply(record, MoveEvent.UserApprovalRecorded(record.scope, true), 2)
        record = service.apply(record, MoveEvent.WriteAuthorizationRecorded(record.scope, true), 3)

        val missing = service.transition(
            record.scope,
            record.recordVersion,
            MoveEvent.PreconditionsChecked(record.scope, safePreconditions),
            4,
            "session-1",
        )
        assertEquals(MoveJournalMutationResult.Rejected, missing)

        val mismatched = service.transition(
            record.scope,
            record.recordVersion,
            MoveEvent.PreconditionsChecked(
                record.scope,
                safePreconditions,
                preflightEvidence.copy(targetCandidateCount = 1),
            ),
            4,
            "session-1",
        )
        assertEquals(MoveJournalMutationResult.Rejected, mismatched)
    }

    @Test
    fun `definite terminal outcome requires matching postflight evidence`() {
        val dispatched = service.advanceToDispatched()

        val missing = service.transition(
            dispatched.scope,
            dispatched.recordVersion,
            MoveEvent.PostUpdateResolved(
                dispatched.scope,
                PostUpdateResolution.TARGET_STATE_VERIFIED,
            ),
            7,
            "session-1",
        )
        assertEquals(MoveJournalMutationResult.Rejected, missing)

        val applied = service.transition(
            dispatched.scope,
            dispatched.recordVersion,
            MoveEvent.PostUpdateResolved(
                dispatched.scope,
                PostUpdateResolution.TARGET_STATE_VERIFIED,
                targetEvidence,
            ),
            7,
            "session-1",
        )
        assertTrue(applied is MoveJournalMutationResult.Applied)
    }

    @Test
    fun `journal creates and reads the same durable snapshot`() {
        val created = service.create(request, nowEpochMillis = 1, processSessionId = "session-1")
            .appliedRecord()

        val read = service.read(created.scope) as MoveJournalLookupResult.Found
        assertEquals(request, read.record.request)
        assertEquals(MoveItemPhase.AWAITING_USER_APPROVAL, read.record.phase)
        assertEquals(0, read.record.recordVersion)
    }

    @Test
    fun `operation id collision is rejected even for another item`() {
        service.create(request, 1, "session-1").appliedRecord()
        val collision = service.create(
            requestFor(MoveItemId("item-2")),
            nowEpochMillis = 2,
            processSessionId = "session-1",
        )

        assertEquals(MoveJournalMutationResult.Conflict, collision)
    }

    @Test
    fun `valid transitions persist atomically with monotonically increasing versions`() {
        var record = service.create(request, 1, "session-1", approval).appliedRecord()
        record = service.apply(record, MoveEvent.UserApprovalRecorded(record.scope, true), 2)
        record = service.apply(record, MoveEvent.WriteAuthorizationRecorded(record.scope, true), 3)
        record = service.apply(
            record,
            MoveEvent.PreconditionsChecked(record.scope, safePreconditions, preflightEvidence),
            4,
        )
        record = service.apply(record, MoveEvent.JournalPersisted(record.scope), 5)

        assertEquals(4, record.recordVersion)
        assertEquals(MoveItemPhase.PRE_UPDATE_JOURNALED, record.phase)
        assertEquals(5L, record.journalPersistedAtEpochMillis)
    }

    @Test
    fun `invalid transition is rejected without changing the record`() {
        val created = service.create(request, 1, "session-1").appliedRecord()

        val rejected = service.transition(
            scope = created.scope,
            expectedVersion = created.recordVersion,
            event = MoveEvent.UpdateDispatched(created.scope),
            nowEpochMillis = 2,
            processSessionId = "session-1",
        )

        assertEquals(MoveJournalMutationResult.Rejected, rejected)
        assertEquals(created, (service.read(created.scope) as MoveJournalLookupResult.Found).record)
    }

    @Test
    fun `transaction failure leaves prior state intact`() {
        val created = service.create(request, 1, "session-1").appliedRecord()
        store.failNextReplace = true

        val result = service.transition(
            scope = created.scope,
            expectedVersion = 0,
            event = MoveEvent.UserApprovalRecorded(created.scope, true),
            nowEpochMillis = 2,
            processSessionId = "session-1",
        )

        assertEquals(MoveJournalMutationResult.StorageFailure, result)
        assertEquals(created, (service.read(created.scope) as MoveJournalLookupResult.Found).record)
    }

    @Test
    fun `stale record version cannot overwrite a committed transition`() {
        val created = service.create(request, 1, "session-1").appliedRecord()
        val approved = service.apply(
            created,
            MoveEvent.UserApprovalRecorded(created.scope, true),
            2,
        )

        val staleWrite = service.transition(
            scope = created.scope,
            expectedVersion = created.recordVersion,
            event = MoveEvent.UserApprovalRecorded(created.scope, false),
            nowEpochMillis = 3,
            processSessionId = "session-1",
        )

        assertEquals(MoveJournalMutationResult.Conflict, staleWrite)
        assertEquals(
            approved,
            (service.read(created.scope) as MoveJournalLookupResult.Found).record,
        )
    }

    @Test
    fun `dispatch is impossible until journal persistence is committed`() {
        var record = service.create(request, 1, "session-1", approval).appliedRecord()
        record = service.apply(record, MoveEvent.UserApprovalRecorded(record.scope, true), 2)
        record = service.apply(record, MoveEvent.WriteAuthorizationRecorded(record.scope, true), 3)
        record = service.apply(
            record,
            MoveEvent.PreconditionsChecked(record.scope, safePreconditions, preflightEvidence),
            4,
        )

        val rejected = service.transition(
            record.scope,
            record.recordVersion,
            MoveEvent.UpdateDispatched(record.scope),
            5,
            "session-1",
        )
        assertEquals(MoveJournalMutationResult.Rejected, rejected)

        store.failNextReplace = true
        val failedJournalWrite = service.transition(
            record.scope,
            record.recordVersion,
            MoveEvent.JournalPersisted(record.scope),
            5,
            "session-1",
        )
        assertEquals(MoveJournalMutationResult.StorageFailure, failedJournalWrite)
        assertEquals(
            MoveItemPhase.AWAITING_JOURNAL,
            (service.read(record.scope) as MoveJournalLookupResult.Found).record.phase,
        )
    }

    @Test
    fun `restart before dispatch requires explicit resume and performs no transition`() {
        val record = service.create(request, 1, "old-session").appliedRecord()
        val restartedService = MoveJournalService(store)

        val scan = restartedService.classifyRecovery("new-session")
            as MoveRecoveryScanResult.Available
        assertEquals(MoveRecoveryDisposition.EXPLICIT_RESUME_REQUIRED, scan.assessments.single().disposition)
        assertTrue(scan.assessments.single().fromPreviousProcessSession)
        assertEquals(record, (restartedService.read(record.scope) as MoveJournalLookupResult.Found).record)
    }

    @Test
    fun `restart closes only replay verified undispatched rows and rejects stale dispatch`() {
        var row = service.create(request, 1, "session-1").appliedRecord()
        row = service.apply(row, MoveEvent.UserApprovalRecorded(row.scope, true), 2)
        row = service.apply(row, MoveEvent.WriteAuthorizationRecorded(row.scope, true), 3)
        val liveScan = service.finalizeInterruptedBeforeDispatch("session-1", 4)
            as MoveRecoveryScanResult.Available
        assertEquals(MoveItemOutcome.PENDING, liveScan.assessments.single().safeOutcome)
        val restarted = MoveJournalService(store)
        val scan = restarted.finalizeInterruptedBeforeDispatch("next-session", 4)
            as MoveRecoveryScanResult.Available
        assertEquals(MoveRecoveryDisposition.TERMINAL, scan.assessments.single().disposition)
        val recovered = (restarted.read(row.scope) as MoveJournalLookupResult.Found).record
        assertEquals(MoveFailureReason.INTERRUPTED_BEFORE_DISPATCH, recovered.failureReason)
        assertEquals(null, recovered.updateDispatchedAtEpochMillis)
        assertEquals(MoveJournalMutationResult.Conflict,
            service.transition(row.scope, row.recordVersion, MoveEvent.UpdateDispatched(row.scope),
                5, "session-1"))
        assertEquals(scan, restarted.finalizeInterruptedBeforeDispatch("next-session", 6))
    }

    @Test
    fun `dispatch marker after restart is classified unknown and requires reconciliation`() {
        val dispatched = service.advanceToDispatched()
        val scan = MoveJournalService(store).finalizeInterruptedBeforeDispatch("new-session", 10)
            as MoveRecoveryScanResult.Available
        val assessment = scan.assessments.single()

        assertEquals(MoveItemPhase.UPDATE_DISPATCHED, dispatched.phase)
        assertEquals(MoveRecoveryDisposition.RECONCILIATION_REQUIRED, assessment.disposition)
        assertEquals(MoveItemOutcome.UNKNOWN, assessment.safeOutcome)
        assertEquals(dispatched,
            (service.read(dispatched.scope) as MoveJournalLookupResult.Found).record)
    }

    @Test
    fun `returned update without post query still requires reconciliation`() {
        var record = service.advanceToDispatched()
        record = service.apply(
            record,
            MoveEvent.UpdateInvocationObserved(
                record.scope,
                UpdateInvocationObservation.RETURNED,
                affectedRows = 1,
            ),
            7,
        )

        val scan = MoveJournalService(store).classifyRecovery("new-session")
            as MoveRecoveryScanResult.Available
        assertEquals(MoveItemOutcome.PENDING, record.itemOutcome)
        assertEquals(MoveRecoveryDisposition.RECONCILIATION_REQUIRED, scan.assessments.single().disposition)
    }

    @Test
    fun `failed terminal write after post query remains reconciliation required`() {
        val record = service.advanceToDispatched()
        store.failNextReplace = true

        val result = service.transition(
            record.scope,
            record.recordVersion,
            MoveEvent.PostUpdateResolved(
                record.scope,
                PostUpdateResolution.TARGET_STATE_VERIFIED,
                targetEvidence,
            ),
            7,
            "session-1",
        )

        assertEquals(MoveJournalMutationResult.StorageFailure, result)
        val scan = service.classifyRecovery("new-session") as MoveRecoveryScanResult.Available
        assertEquals(MoveRecoveryDisposition.RECONCILIATION_REQUIRED, scan.assessments.single().disposition)
    }

    @Test
    fun `terminal results cannot be overwritten`() {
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

        val rejected = service.transition(
            record.scope,
            record.recordVersion,
            MoveEvent.PostUpdateResolved(record.scope, PostUpdateResolution.AMBIGUOUS),
            8,
            "session-1",
        )
        assertEquals(MoveJournalMutationResult.Rejected, rejected)
        assertEquals(
            MoveItemOutcome.SUCCEEDED,
            (service.read(record.scope) as MoveJournalLookupResult.Found).record.itemOutcome,
        )
    }

    @Test
    fun `unknown has no retry transition`() {
        var record = service.advanceToDispatched()
        record = service.apply(
            record,
            MoveEvent.PostUpdateResolved(record.scope, PostUpdateResolution.AMBIGUOUS),
            7,
        )

        val retry = service.transition(
            record.scope,
            record.recordVersion,
            MoveEvent.UpdateDispatched(record.scope),
            8,
            "session-1",
        )
        assertEquals(MoveItemOutcome.UNKNOWN, record.itemOutcome)
        assertEquals(MoveJournalMutationResult.Rejected, retry)
    }

    @Test
    fun `undo creates an independent linked operation with fresh approval state`() {
        val original = service.create(request, 1, "session-1").appliedRecord()
        val undoOperation = MoveOperationLink(
            operationId = MoveOperationId("operation-undo"),
            undoOf = original.scope.operationId,
        )
        val undo = service.create(
            requestFor(itemId, undoOperation),
            nowEpochMillis = 2,
            processSessionId = "session-1",
        ).appliedRecord()

        assertEquals(original.scope.operationId, undo.request.operation.undoOf)
        assertEquals(MoveItemPhase.AWAITING_USER_APPROVAL, undo.phase)
        assertEquals(null, undo.userApproved)
    }

    @Test
    fun `missing undo target and malformed history fail closed`() {
        val missingUndo = service.create(
            requestFor(
                itemId,
                MoveOperationLink(
                    MoveOperationId("operation-undo-missing"),
                    undoOf = MoveOperationId("not-present"),
                ),
            ),
            1,
            "session-1",
        )
        assertEquals(MoveJournalMutationResult.MissingUndoTarget, missingUndo)

        val created = service.create(request, 2, "session-1").appliedRecord()
        store.forceRecord(created.copy(phase = MoveItemPhase.UPDATE_DISPATCHED))
        assertEquals(MoveJournalLookupResult.Corrupt, service.read(created.scope))
        assertEquals(
            MoveRecoveryScanResult.Corrupt(created.scope),
            service.classifyRecovery("new-session"),
        )
    }

    private val store = FakeMoveJournalStore()
    private val service = MoveJournalService(store)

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
        scope = record.scope,
        expectedVersion = record.recordVersion,
        event = event,
        nowEpochMillis = now,
        processSessionId = "session-1",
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
                contentUri = "content://synthetic/$itemId",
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

private class FakeMoveJournalStore : MoveJournalStore {
    private val records = linkedMapOf<MoveScope, MoveJournalRecord>()
    var failNextReplace: Boolean = false

    override fun insert(record: MoveJournalRecord): JournalStoreWriteResult {
        if (records.values.any { it.scope.operationId == record.scope.operationId }) {
            return JournalStoreWriteResult.Conflict
        }
        val undoOf = record.request.operation.undoOf
        if (undoOf != null && records.values.none { it.scope.operationId == undoOf }) {
            return JournalStoreWriteResult.MissingUndoTarget
        }
        records[record.scope] = record
        return JournalStoreWriteResult.Applied
    }

    override fun read(scope: MoveScope): JournalStoreReadResult = records[scope]?.let {
        JournalStoreReadResult.Found(it)
    } ?: JournalStoreReadResult.Missing

    override fun replace(
        record: MoveJournalRecord,
        expectedVersion: Long,
    ): JournalStoreWriteResult {
        if (failNextReplace) {
            failNextReplace = false
            return JournalStoreWriteResult.Failure
        }
        val current = records[record.scope] ?: return JournalStoreWriteResult.Conflict
        if (current.recordVersion != expectedVersion || record.recordVersion != expectedVersion + 1) {
            return JournalStoreWriteResult.Conflict
        }
        records[record.scope] = record
        return JournalStoreWriteResult.Applied
    }

    override fun readAll(): JournalStoreListResult =
        JournalStoreListResult.Found(records.values.toList())

    fun forceRecord(record: MoveJournalRecord) {
        records[record.scope] = record
    }
}
