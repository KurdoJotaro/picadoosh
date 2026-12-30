package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SingleItemMoveCoordinatorTest {
    @Test
    fun closureAtDispatchBoundaryRetiresOnlyUndispatchedOperation() {
        val harness = Harness()
        harness.authorize()
        val scope = harness.approval.request.scope
        assertTrue(harness.coordinator.executeAuthorized(scope, fullPermission) { false }
            is MoveCoordinatorResult.Blocked)
        val retired = (harness.journal.read(scope) as MoveJournalLookupResult.Found).record
        assertEquals(MoveFailureReason.INTERRUPTED_BEFORE_DISPATCH, retired.failureReason)
        assertEquals(null, retired.updateDispatchedAtEpochMillis)
        assertTrue(harness.coordinator.recordSystemAuthorization(scope, true) is MoveCoordinatorResult.Blocked)
        assertTrue(harness.execute() is MoveCoordinatorResult.Blocked)
        assertEquals(0, harness.updater.calls)
        assertEquals(0, harness.backupRequests)
    }

    @Test
    fun verifiedDispatchRequestsBackupEvenWhenScreenClosesDuringUpdate() {
        val harness = Harness()
        harness.authorize()
        val scope = harness.approval.request.scope
        var screenOpen = true
        harness.updater.behavior = UpdateBehavior.MOVE
        harness.updater.afterDispatch = { screenOpen = false }
        assertTrue(harness.coordinator.executeAuthorized(scope, fullPermission) { screenOpen }
            is MoveCoordinatorResult.Succeeded)
        assertEquals(false, screenOpen)
        assertEquals(1, harness.backupRequests)
        harness.coordinator.retireOwnedUndispatched(scope)
        assertTrue(harness.execute() is MoveCoordinatorResult.Blocked)
        assertEquals(1, harness.backupRequests)
        assertEquals(1, harness.updater.calls)
    }

    @Test
    fun userAndSystemDenialsNeverDispatch() {
        val harness = Harness()
        assertTrue(harness.coordinator.recordUserDecision(harness.approval, false) is MoveCoordinatorResult.UserDeclined)
        assertEquals(0, harness.updater.calls)

        val second = Harness("denied")
        second.coordinator.recordUserDecision(second.approval, true)
        assertTrue(
            second.coordinator.recordSystemAuthorization(second.approval.request.scope, false) is
                MoveCoordinatorResult.SystemAuthorizationDenied,
        )
        assertEquals(0, second.updater.calls)
    }

    @Test
    fun systemGrantStillRequiresFreshPreflightAndExactWriteGrant() {
        val stale = Harness("stale")
        stale.authorize()
        stale.metadata.item = stale.metadata.item.copy(generationModified = 99)
        assertTrue(stale.execute() is MoveCoordinatorResult.Blocked)
        assertEquals(0, stale.updater.calls)

        val noWrite = Harness("no-write")
        noWrite.authorize()
        noWrite.writeAccess = false
        assertTrue(noWrite.execute() is MoveCoordinatorResult.FailedNoMutation)
        assertEquals(0, noWrite.updater.calls)
    }

    @Test
    fun collisionAndJournalFailureNeverDispatch() {
        val collision = Harness("collision")
        collision.authorize()
        collision.metadata.forceTargetConflict = true
        assertTrue(collision.execute() is MoveCoordinatorResult.Blocked)
        assertEquals(0, collision.updater.calls)

        val journalFailure = Harness("journal-failure")
        journalFailure.authorize()
        journalFailure.store.failAtReplaceCall = journalFailure.store.replaceCalls + 2
        assertTrue(journalFailure.execute() is MoveCoordinatorResult.Blocked)
        assertEquals(0, journalFailure.updater.calls)
    }

    @Test
    fun exactSuccessRequiresPostQueryOwnerHashAndTargetState() {
        val harness = Harness()
        harness.authorize()
        harness.updater.behavior = UpdateBehavior.MOVE

        val result = harness.execute()

        assertTrue(result is MoveCoordinatorResult.Succeeded)
        assertEquals(1, harness.updater.calls)
        val record = (result as MoveCoordinatorResult.Succeeded).record
        assertEquals(MoveItemOutcome.SUCCEEDED, record.itemOutcome)
        assertEquals(M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID, record.postflightEvidence?.observedOwnerPackageName)
    }

    @Test
    fun zeroRowsWithUnchangedSourceIsFailedWithoutMutation() {
        val harness = Harness()
        harness.authorize()
        harness.updater.behavior = UpdateBehavior.ZERO

        val result = harness.execute()

        assertTrue(result is MoveCoordinatorResult.FailedNoMutation)
        assertEquals(1, harness.updater.calls)
    }

    @Test
    fun thrownOrAmbiguousUpdateBecomesUnknownAndNeverRetries() {
        val thrown = Harness("thrown")
        thrown.authorize()
        thrown.updater.behavior = UpdateBehavior.THROW
        assertTrue(thrown.execute() is MoveCoordinatorResult.Unknown)
        assertTrue(thrown.execute() is MoveCoordinatorResult.Blocked)
        assertEquals(1, thrown.updater.calls)

        val many = Harness("many")
        many.authorize()
        many.updater.behavior = UpdateBehavior.MANY
        assertTrue(many.execute() is MoveCoordinatorResult.Unknown)
        assertEquals(1, many.updater.calls)
    }

    @Test
    fun lateAuthorizationResultCannotOpenGateAgain() {
        val harness = Harness()
        harness.coordinator.recordUserDecision(harness.approval, true)
        assertTrue(
            harness.coordinator.recordSystemAuthorization(harness.approval.request.scope, true) is
                MoveCoordinatorResult.ReadyToExecute,
        )
        assertTrue(
            harness.coordinator.recordSystemAuthorization(harness.approval.request.scope, true) is
                MoveCoordinatorResult.Blocked,
        )
        assertEquals(0, harness.updater.calls)
    }

    @Test
    fun authorizationAndDispatchFromOldProcessCannotBeReused() {
        val awaiting = Harness("awaiting-restart")
        awaiting.coordinator.recordUserDecision(awaiting.approval, true)
        val newProcessBeforeGrant = awaiting.coordinatorFor("new-process")
        assertTrue(
            newProcessBeforeGrant.recordSystemAuthorization(awaiting.approval.request.scope, true) is
                MoveCoordinatorResult.Blocked,
        )
        assertEquals(0, awaiting.updater.calls)

        val authorized = Harness("authorized-restart")
        authorized.authorize()
        val newProcessBeforeDispatch = authorized.coordinatorFor("new-process")
        assertTrue(
            newProcessBeforeDispatch.executeAuthorized(authorized.approval.request.scope, fullPermission) is
                MoveCoordinatorResult.Blocked,
        )
        assertEquals(0, authorized.updater.calls)
    }

    @Test
    fun restartAfterDispatchRequiresReadOnlyReconciliationNotAnotherUpdate() {
        val harness = Harness()
        harness.authorize()
        harness.updater.behavior = UpdateBehavior.THROW
        assertTrue(harness.execute() is MoveCoordinatorResult.Unknown)
        val restarted = harness.coordinatorFor("new-process")

        assertTrue(
            (restarted.recoveryStatus() as MoveRecoveryScanResult.Available).assessments.single()
                .disposition == MoveRecoveryDisposition.RECONCILIATION_REQUIRED,
        )
        assertTrue(restarted.reconcilePending(harness.approval.request.scope, fullPermission) is MoveCoordinatorResult.Unknown)
        assertEquals(1, harness.updater.calls)
    }

    @Test
    fun undoUsesNewOperationAndFreshUserAndSystemApprovals() {
        val harness = Harness()
        harness.authorize()
        harness.updater.behavior = UpdateBehavior.MOVE
        assertTrue(harness.execute() is MoveCoordinatorResult.Succeeded)
        val undoCandidate = harness.candidateAtCurrentLocation()
        val undoApproval = undoCandidate.approvalFor(
            MoveOperationId("undo-operation"),
            MoveTargetOptionId("UNDO-FIXTURE-SOURCE"),
            harness.approval.request.operation.operationId,
        )
        assertNotEquals(harness.approval.request.operation.operationId, undoApproval.request.operation.operationId)
        assertEquals(harness.approval.request.operation.operationId, undoApproval.request.operation.undoOf)

        assertTrue(harness.coordinator.recordUserDecision(undoApproval, true) is MoveCoordinatorResult.AwaitingSystemAuthorization)
        assertEquals(1, harness.updater.calls)
        assertTrue(harness.coordinator.recordSystemAuthorization(undoApproval.request.scope, true) is MoveCoordinatorResult.ReadyToExecute)
        harness.updater.approvalOverride = undoApproval
        assertTrue(harness.coordinator.executeAuthorized(undoApproval.request.scope, fullPermission) is MoveCoordinatorResult.Succeeded)
        assertEquals(2, harness.updater.calls)
        assertEquals(M0SyntheticMovePolicy.image.sourceRelativePath, harness.metadata.item.relativePath)
    }

    @Test
    fun undoFailsClosedWhenSourceOrTargetChangesAfterApproval() {
        val staleSource = Harness("undo-stale-source")
        staleSource.authorize()
        staleSource.updater.behavior = UpdateBehavior.MOVE
        assertTrue(staleSource.execute() is MoveCoordinatorResult.Succeeded)
        val staleApproval = staleSource.candidateAtCurrentLocation().approvalFor(
            MoveOperationId("undo-stale-source-operation"),
            MoveTargetOptionId("UNDO-FIXTURE-SOURCE"),
            staleSource.approval.request.operation.operationId,
        )
        assertTrue(
            staleSource.coordinator.recordUserDecision(staleApproval, true) is
                MoveCoordinatorResult.AwaitingSystemAuthorization,
        )
        assertTrue(
            staleSource.coordinator.recordSystemAuthorization(staleApproval.request.scope, true) is
                MoveCoordinatorResult.ReadyToExecute,
        )
        staleSource.metadata.item = staleSource.metadata.item.copy(
            generationModified = requireNotNull(staleSource.metadata.item.generationModified) + 1,
        )
        assertTrue(
            staleSource.coordinator.executeAuthorized(staleApproval.request.scope, fullPermission) is
                MoveCoordinatorResult.Blocked,
        )
        assertEquals(1, staleSource.updater.calls)

        val targetChanged = Harness("undo-target-changed")
        targetChanged.authorize()
        targetChanged.updater.behavior = UpdateBehavior.MOVE
        assertTrue(targetChanged.execute() is MoveCoordinatorResult.Succeeded)
        val targetApproval = targetChanged.candidateAtCurrentLocation().approvalFor(
            MoveOperationId("undo-target-changed-operation"),
            MoveTargetOptionId("UNDO-FIXTURE-SOURCE"),
            targetChanged.approval.request.operation.operationId,
        )
        assertTrue(
            targetChanged.coordinator.recordUserDecision(targetApproval, true) is
                MoveCoordinatorResult.AwaitingSystemAuthorization,
        )
        assertTrue(
            targetChanged.coordinator.recordSystemAuthorization(targetApproval.request.scope, true) is
                MoveCoordinatorResult.ReadyToExecute,
        )
        targetChanged.metadata.forceTargetConflict = true
        assertTrue(
            targetChanged.coordinator.executeAuthorized(targetApproval.request.scope, fullPermission) is
                MoveCoordinatorResult.Blocked,
        )
        assertEquals(1, targetChanged.updater.calls)
    }

    private class Harness(operationSuffix: String = "forward") {
        val store = CoordinatorJournalStore()
        val journal = MoveJournalService(store)
        val metadata = CoordinatorMetadata()
        val updater = CoordinatorUpdater(metadata)
        var writeAccess = true
        var backupRequests = 0
        private var tick = 100L
        val candidate = SyntheticFixtureCandidate(
            fixture = M0SyntheticMovePolicy.image,
            source = MoveSourceIdentity(
                MoveItemId("external_primary:42"),
                metadata.item.contentUri,
                metadata.item.volumeName,
                metadata.item.mediaStoreId,
            ),
            revision = MoveSourceRevision(
                metadata.item.displayName,
                metadata.item.relativePath,
                metadata.item.sizeBytes,
                metadata.item.modifiedEpochSeconds,
                metadata.item.generationModified,
            ),
            volume = metadata.volume,
            ownerPackageName = requireNotNull(metadata.item.ownerPackageName),
        )
        val approval = candidate.approvalFor(
            MoveOperationId("operation-$operationSuffix"),
            MoveTargetOptionId("ST-01-A"),
        )
        val coordinator = coordinatorFor("process-1")

        fun coordinatorFor(session: String) = SingleItemMoveCoordinator(
            journal,
            metadata,
            MoveWriteAccessChecker { writeAccess },
            updater,
            nowEpochMillis = { tick++ },
            processSessionId = session,
            onVerifiedMutation = { backupRequests++ },
        )

        fun authorize() {
            assertTrue(coordinator.recordUserDecision(approval, true) is MoveCoordinatorResult.AwaitingSystemAuthorization)
            assertTrue(coordinator.recordSystemAuthorization(approval.request.scope, true) is MoveCoordinatorResult.ReadyToExecute)
        }

        fun execute(): MoveCoordinatorResult = coordinator.executeAuthorized(approval.request.scope, fullPermission)

        fun candidateAtCurrentLocation() = SyntheticFixtureCandidate(
            fixture = M0SyntheticMovePolicy.image,
            source = approval.request.source,
            revision = approval.request.approvedRevision.copy(
                relativePath = metadata.item.relativePath,
                modifiedEpochSeconds = metadata.item.modifiedEpochSeconds,
                generationModified = metadata.item.generationModified,
            ),
            volume = metadata.volume,
            ownerPackageName = requireNotNull(metadata.item.ownerPackageName),
        )
    }

    private companion object {
        val fullPermission = MediaPermissionSnapshot(fullImageAccess = true, fullVideoAccess = true)
    }
}

private enum class UpdateBehavior { ZERO, MOVE, MANY, THROW }

private class CoordinatorUpdater(
    private val metadata: CoordinatorMetadata,
) : ExactRelativePathUpdater {
    var calls = 0
    var behavior = UpdateBehavior.ZERO
    var approvalOverride: MoveApprovalEvidence? = null
    var afterDispatch: () -> Unit = {}

    override fun update(approval: MoveApprovalEvidence): ExactUpdateResult {
        calls++
        afterDispatch()
        val effectiveApproval = approvalOverride ?: approval
        return when (behavior) {
            UpdateBehavior.ZERO -> ExactUpdateResult.Returned(0)
            UpdateBehavior.MOVE -> {
                metadata.item = metadata.item.copy(
                    relativePath = effectiveApproval.request.target.relativePath,
                    generationModified = requireNotNull(metadata.item.generationModified) + 1,
                )
                ExactUpdateResult.Returned(1)
            }
            UpdateBehavior.MANY -> ExactUpdateResult.Returned(2)
            UpdateBehavior.THROW -> error("injected updater failure")
        }
    }
}

private class CoordinatorMetadata : ReadOnlyMoveMetadataSource {
    val volume = MediaStoreVolumeSnapshot(M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME, "v1", 10)
    var item = ObservedMoveMedia(
        contentUri = "content://media/external_primary/images/media/42",
        mediaStoreId = 42,
        volumeName = M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME,
        mediaKind = MediaKind.IMAGE,
        mimeType = M0SyntheticMovePolicy.image.mimeType,
        displayName = M0SyntheticMovePolicy.image.displayName,
        relativePath = M0SyntheticMovePolicy.image.sourceRelativePath,
        sizeBytes = M0SyntheticMovePolicy.image.sizeBytes,
        modifiedEpochSeconds = 10,
        generationModified = 5,
        syntheticContentSha256 = M0SyntheticMovePolicy.image.sha256,
        ownerPackageName = M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID,
    )
    var forceTargetConflict = false

    override fun readVolume(volumeName: String) = MoveVolumeReadResult.Available(volume)

    override fun readItem(contentUri: String): MoveMediaReadResult = MoveMediaReadResult.Found(item)

    override fun readTarget(query: MoveTargetQuery): MoveTargetReadResult {
        val items = when {
            forceTargetConflict -> listOf(item.copy(relativePath = query.target.relativePath))
            item.relativePath == query.target.relativePath -> listOf(item)
            else -> emptyList()
        }
        return MoveTargetReadResult.Available(items, MoveQueryVisibility.COMPLETE)
    }
}

private class CoordinatorJournalStore : MoveJournalStore {
    private val records = linkedMapOf<MoveScope, MoveJournalRecord>()
    var replaceCalls = 0
    var failAtReplaceCall: Int? = null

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

    override fun replace(record: MoveJournalRecord, expectedVersion: Long): JournalStoreWriteResult {
        replaceCalls++
        if (replaceCalls == failAtReplaceCall) return JournalStoreWriteResult.Failure
        val current = records[record.scope] ?: return JournalStoreWriteResult.Conflict
        if (current.recordVersion != expectedVersion || record.recordVersion != expectedVersion + 1) {
            return JournalStoreWriteResult.Conflict
        }
        records[record.scope] = record
        return JournalStoreWriteResult.Applied
    }

    override fun readAll(): JournalStoreListResult = JournalStoreListResult.Found(records.values.toList())
}
