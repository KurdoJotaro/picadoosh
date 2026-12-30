package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductionMovePreparationTest {
    private val selected = MediaCatalogItem(
        7, "external_primary", "content://media/external_primary/images/media/7",
        MediaKind.IMAGE, "photo.jpg", "image/jpeg", 120, 12, "Pictures/Source/",
    )
    private val observed = ObservedMoveMedia(
        selected.contentUri, 7, "external_primary", MediaKind.IMAGE, "image/jpeg",
        "photo.jpg", "Pictures/Source/", 120, 12, 5,
        ownerPackageName = "owner.app",
    )
    private val permission = MediaPermissionSnapshot(fullImageAccess = true)
    private val metadata = FakeMetadata(observed)
    private val journalStore = EmptyJournalStore()
    private val preparation = ProductionMovePreparation(
        metadata, MoveJournalService(journalStore), journalStore,
    )

    @Test
    fun forwardPreviewChecksExactSourceAndEmptyTargetWithoutMutation() {
        val result = preparation.forward(selected, permission, MoveOperationId("op"))
        assertTrue(result is ProductionMovePreparationResult.Ready)
        assertEquals(
            ProductionMovePolicy.TARGET_PATH,
            (result as ProductionMovePreparationResult.Ready).approval.request.target.relativePath,
        )
        assertEquals(1, metadata.targetReads)
    }

    @Test
    fun partialVisibilityStaleSelectionAndCollisionStayClosed() {
        val partial = preparation.forward(
            selected, MediaPermissionSnapshot(selectedVisualAccess = true), MoveOperationId("partial"),
        )
        assertEquals(
            ProductionMovePreparationResult.Blocked(
                ProductionMovePreparationResult.Reason.INSUFFICIENT_VISIBILITY,
            ),
            partial,
        )
        assertEquals(0, metadata.targetReads)

        val stale = preparation.forward(
            selected.copy(sizeBytes = 121), permission, MoveOperationId("stale"),
        )
        assertEquals(
            ProductionMovePreparationResult.Blocked(
                ProductionMovePreparationResult.Reason.SOURCE_UNAVAILABLE_OR_CHANGED,
            ),
            stale,
        )
        assertEquals(0, metadata.targetReads)

        metadata.collision = true
        val collision = preparation.forward(selected, permission, MoveOperationId("collision"))
        assertEquals(
            ProductionMovePreparationResult.Blocked(
                ProductionMovePreparationResult.Reason.TARGET_CONFLICT_OR_UNVERIFIED,
            ),
            collision,
        )
    }

    @Test
    fun unresolvedOperationForExactMediaBlocksFreshForwardPreparation() {
        val approval = ProductionMoveApprovalFactory.prepare(
            selected, observed, MediaStoreVolumeSnapshot("external_primary", "v1", 10),
            permission, MoveOperationId("first"),
        )!!
        val pending = MoveJournalRecord.initial(approval.request, 1, "prior", approval)
        val store = FixedJournalStore(listOf(pending))
        val blocked = ProductionMovePreparation(metadata, MoveJournalService(store), store)
            .forward(selected, permission, MoveOperationId("second"))
        assertEquals(
            ProductionMovePreparationResult.Blocked(
                ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE,
            ), blocked,
        )
        assertEquals(0, metadata.targetReads)

        val unknown = pending.copy(
            phase = MoveItemPhase.UPDATE_DISPATCHED,
            itemOutcome = MoveItemOutcome.UNKNOWN,
            operationOutcome = MoveOperationOutcome.UNKNOWN,
            userApproved = true,
            userApprovalAtEpochMillis = 2,
            writeAuthorized = true,
            writeAuthorizationAtEpochMillis = 3,
            checkedPreconditions = MovePreconditions(true, true, true, true, true, true, true),
            preconditionsCheckedAtEpochMillis = 4,
            journalPersistedAtEpochMillis = 5,
            updateDispatchedAtEpochMillis = 6,
            postUpdateResolution = PostUpdateResolution.AMBIGUOUS,
            postUpdateResolvedAtEpochMillis = 7,
            unknownReason = MoveUnknownReason.POST_UPDATE_STATE_AMBIGUOUS,
            updatedAtEpochMillis = 7,
            recordVersion = 6,
        )
        MoveJournalRecordValidator.validate(unknown)
        val unknownStore = FixedJournalStore(listOf(unknown))
        assertEquals(
            ProductionMovePreparationResult.Blocked(
                ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE,
            ),
            ProductionMovePreparation(metadata, MoveJournalService(unknownStore), unknownStore)
                .forward(selected, permission, MoveOperationId("third")),
        )

        val other = pending.copy(request = pending.request.copy(
            source = pending.request.source.copy(
                itemId = MoveItemId("external_primary:8"),
                contentUri = "content://media/external_primary/images/media/8",
                mediaStoreId = 8,
            ),
        ), approvalEvidence = null)
        MoveJournalRecordValidator.validate(other)
        val unrelatedStore = FixedJournalStore(listOf(other))
        assertTrue(
            ProductionMovePreparation(metadata, MoveJournalService(unrelatedStore), unrelatedStore)
                .forward(selected, permission, MoveOperationId("second"))
                is ProductionMovePreparationResult.Ready,
        )
    }

    @Test
    fun onlyExplicitNoWriteUndoDenialsPermitAnotherFreshAttempt() {
        val request = SafeMoveRequest(
            MoveOperationLink(MoveOperationId("undo-1"), MoveOperationId("move-1")),
            MoveSourceIdentity(
                MoveItemId("external_primary:7"), selected.contentUri, "external_primary", 7,
            ),
            MoveSourceRevision("photo.jpg", ProductionMovePolicy.TARGET_PATH, 120, 12, 6),
            MoveTarget("external_primary", "Pictures/Source/", "photo.jpg"),
        )
        val initial = MoveJournalRecord.initial(request, 1, "process")
        val userDeclined = initial.copy(
            phase = MoveItemPhase.TERMINAL_NO_MUTATION,
            itemOutcome = MoveItemOutcome.FAILED,
            operationOutcome = MoveOperationOutcome.FAILED,
            userApproved = false,
            userApprovalAtEpochMillis = 2,
            failureReason = MoveFailureReason.USER_DECLINED,
            updatedAtEpochMillis = 2,
            recordVersion = 1,
        )
        MoveJournalRecordValidator.validate(userDeclined)
        assertTrue(userDeclined.isConclusiveUndispatchedUndoDenial())

        val systemDenied = initial.copy(
            phase = MoveItemPhase.TERMINAL_NO_MUTATION,
            itemOutcome = MoveItemOutcome.FAILED,
            operationOutcome = MoveOperationOutcome.FAILED,
            userApproved = true,
            userApprovalAtEpochMillis = 2,
            writeAuthorized = false,
            writeAuthorizationAtEpochMillis = 3,
            failureReason = MoveFailureReason.WRITE_AUTHORIZATION_DENIED,
            updatedAtEpochMillis = 3,
            recordVersion = 2,
        )
        MoveJournalRecordValidator.validate(systemDenied)
        assertTrue(systemDenied.isConclusiveUndispatchedUndoDenial())
        assertTrue(!initial.isConclusiveUndispatchedUndoDenial())
        assertTrue(!userDeclined.copy(updateDispatchedAtEpochMillis = 3).isConclusiveUndispatchedUndoDenial())
        assertTrue(!systemDenied.copy(itemOutcome = MoveItemOutcome.UNKNOWN).isConclusiveUndispatchedUndoDenial())
    }

    @Test
    fun deniedUndoCanBePreparedAgainButPendingUndoCannot() {
        val volume = MediaStoreVolumeSnapshot("external_primary", "v1", 10)
        val forward = ProductionMoveApprovalFactory.prepare(
            selected, observed, volume, permission, MoveOperationId("forward"),
        )!!
        val scope = forward.request.scope
        val preflight = MoveCheckEvidence(
            scope, MoveEvidenceOutcome.MATCHED_PRE_UPDATE, volume, 5,
            MoveQueryVisibility.COMPLETE, 0, MoveFingerprintVerification.SELECTED_CONTENT_MATCHED,
            "a".repeat(64), selected.relativePath, selected.displayName, 4,
            observedOwnerPackageName = observed.ownerPackageName,
        )
        val postflight = preflight.copy(
            outcome = MoveEvidenceOutcome.TARGET_VERIFIED,
            itemGenerationModified = 6,
            targetCandidateCount = 1,
            observedRelativePath = ProductionMovePolicy.TARGET_PATH,
            checkedAtEpochMillis = 7,
        )
        val prior = MoveJournalRecord.initial(forward.request, 1, "process", forward).copy(
            preflightEvidence = preflight,
            postflightEvidence = postflight,
            phase = MoveItemPhase.POST_UPDATE_VERIFIED,
            itemOutcome = MoveItemOutcome.SUCCEEDED,
            operationOutcome = MoveOperationOutcome.SUCCEEDED,
            userApproved = true,
            userApprovalAtEpochMillis = 2,
            writeAuthorized = true,
            writeAuthorizationAtEpochMillis = 3,
            checkedPreconditions = MovePreconditions(true, true, true, true, true, true, true),
            preconditionsCheckedAtEpochMillis = 4,
            journalPersistedAtEpochMillis = 5,
            updateDispatchedAtEpochMillis = 6,
            postUpdateResolution = PostUpdateResolution.TARGET_STATE_VERIFIED,
            postUpdateResolvedAtEpochMillis = 7,
            updatedAtEpochMillis = 7,
            recordVersion = 6,
        )
        MoveJournalRecordValidator.validate(prior)
        val oldUndoRequest = SafeMoveRequest(
            MoveOperationLink(MoveOperationId("old-undo"), MoveOperationId("forward")),
            forward.request.source,
            forward.request.approvedRevision.copy(
                relativePath = ProductionMovePolicy.TARGET_PATH,
                generationModified = 6,
            ),
            MoveTarget("external_primary", selected.relativePath!!, selected.displayName),
        )
        val pendingUndo = MoveJournalRecord.initial(oldUndoRequest, 8, "process")
        val deniedUndo = pendingUndo.copy(
            phase = MoveItemPhase.TERMINAL_NO_MUTATION,
            itemOutcome = MoveItemOutcome.FAILED,
            operationOutcome = MoveOperationOutcome.FAILED,
            userApproved = false,
            userApprovalAtEpochMillis = 9,
            failureReason = MoveFailureReason.USER_DECLINED,
            updatedAtEpochMillis = 9,
            recordVersion = 1,
        )
        val metadata = FakeMetadata(observed.copy(
            relativePath = ProductionMovePolicy.TARGET_PATH,
            generationModified = 6,
        ))
        fun attempt(other: MoveJournalRecord): ProductionMovePreparationResult {
            val store = FixedJournalStore(listOf(prior, other))
            return ProductionMovePreparation(metadata, MoveJournalService(store), store).undo(
                scope, permission, MoveOperationId("fresh-undo"),
            )
        }

        assertTrue(attempt(deniedUndo) is ProductionMovePreparationResult.Ready)
        assertEquals(
            ProductionMovePreparationResult.Blocked(
                ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE,
            ),
            attempt(pendingUndo),
        )
    }

    private class FakeMetadata(private val item: ObservedMoveMedia) : ReadOnlyMoveMetadataSource {
        var collision = false
        var targetReads = 0

        override fun readVolume(volumeName: String) = MoveVolumeReadResult.Available(
            MediaStoreVolumeSnapshot(volumeName, "v1", 10),
        )

        override fun readItem(contentUri: String) = MoveMediaReadResult.Found(item)

        override fun readTarget(query: MoveTargetQuery): MoveTargetReadResult {
            targetReads++
            return MoveTargetReadResult.Available(
                if (collision) listOf(item.copy(relativePath = query.target.relativePath)) else emptyList(),
                MoveQueryVisibility.COMPLETE,
            )
        }
    }

    private class EmptyJournalStore : MoveJournalStore {
        override fun insert(record: MoveJournalRecord) = JournalStoreWriteResult.Failure
        override fun read(scope: MoveScope) = JournalStoreReadResult.Missing
        override fun replace(record: MoveJournalRecord, expectedVersion: Long) = JournalStoreWriteResult.Failure
        override fun readAll() = JournalStoreListResult.Found(emptyList())
    }

    private class FixedJournalStore(private val records: List<MoveJournalRecord>) : MoveJournalStore {
        override fun insert(record: MoveJournalRecord) = JournalStoreWriteResult.Failure
        override fun read(scope: MoveScope): JournalStoreReadResult = records
            .firstOrNull { it.scope == scope }
            ?.let(JournalStoreReadResult::Found) ?: JournalStoreReadResult.Missing
        override fun replace(record: MoveJournalRecord, expectedVersion: Long) =
            JournalStoreWriteResult.Failure
        override fun readAll() = JournalStoreListResult.Found(records)
    }
}
