package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MovePreflightEvaluatorTest {
    @Test
    fun `matching source and approved clear target are ready but do not imply write access`() {
        val source = FakeReadOnlyMoveMetadataSource()
        val result = MovePreflightEvaluator(source).evaluate(preflightContext())

        val ready = result as MovePreflightResult.Ready
        assertFalse(ready.asMovePreconditions(writeAccessStillValid = false).allSatisfied)
        assertTrue(ready.asMovePreconditions(writeAccessStillValid = true).allSatisfied)
        assertEquals(listOf("volume", "item", "target"), source.calls)
    }

    @Test
    fun `source id mismatch is rejected`() {
        val source = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.Found(observedSource.copy(mediaStoreId = 99))
        }

        assertRejected(source, MovePreflightRejectionReason.SOURCE_IDENTITY_MISMATCH)
    }

    @Test
    fun `source volume mismatch is rejected`() {
        val source = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.Found(observedSource.copy(volumeName = "other"))
        }

        assertRejected(source, MovePreflightRejectionReason.SOURCE_IDENTITY_MISMATCH)
    }

    @Test
    fun `source media kind and mime must match approval`() {
        val kindMismatch = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.Found(observedSource.copy(mediaKind = MediaKind.VIDEO))
        }
        assertRejected(kindMismatch, MovePreflightRejectionReason.SOURCE_MEDIA_TYPE_MISMATCH)

        val mimeMismatch = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.Found(observedSource.copy(mimeType = "image/png"))
        }
        assertRejected(mimeMismatch, MovePreflightRejectionReason.SOURCE_MIME_MISMATCH)
    }

    @Test
    fun `changed source revision requires rejection and new approval`() {
        val source = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.Found(observedSource.copy(sizeBytes = 129))
        }

        assertRejected(source, MovePreflightRejectionReason.SOURCE_REVISION_CHANGED)
    }

    @Test
    fun `changed MediaStore version invalidates generation comparison`() {
        val source = FakeReadOnlyMoveMetadataSource().apply {
            volumeResult = MoveVolumeReadResult.Available(currentVolume.copy(version = "v2"))
        }
        val result = MovePreflightEvaluator(source).evaluate(preflightContext())

        val indeterminate = result as MovePreflightResult.Indeterminate
        assertEquals(
            MovePreflightIndeterminateReason.MEDIASTORE_VERSION_CHANGED,
            indeterminate.reason,
        )
        assertTrue(indeterminate.requiresNewSnapshotAndApproval)
        assertEquals(listOf("volume"), source.calls)
    }

    @Test
    fun `generation reset or missing generation cannot become ready`() {
        val reset = FakeReadOnlyMoveMetadataSource().apply {
            volumeResult = MoveVolumeReadResult.Available(currentVolume.copy(generation = 4))
        }
        val resetResult = MovePreflightEvaluator(reset).evaluate(preflightContext())
            as MovePreflightResult.Indeterminate
        assertEquals(MovePreflightIndeterminateReason.GENERATION_RESET_OR_INVALID, resetResult.reason)

        val missing = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.Found(observedSource.copy(generationModified = null))
        }
        val missingResult = MovePreflightEvaluator(missing).evaluate(preflightContext())
            as MovePreflightResult.Indeterminate
        assertEquals(MovePreflightIndeterminateReason.GENERATION_UNAVAILABLE, missingResult.reason)
    }

    @Test
    fun `existing target name is rejected`() {
        val source = FakeReadOnlyMoveMetadataSource().apply {
            targetResult = MoveTargetReadResult.Available(
                listOf(observedTarget),
                MoveQueryVisibility.COMPLETE,
            )
        }

        assertRejected(source, MovePreflightRejectionReason.TARGET_NAME_CONFLICT)
    }

    @Test
    fun `target query error is not reported as a clear target`() {
        val source = FakeReadOnlyMoveMetadataSource().apply {
            targetResult = MoveTargetReadResult.Error
        }
        val result = MovePreflightEvaluator(source).evaluate(preflightContext())

        assertEquals(
            MovePreflightResult.Error(MovePreflightErrorReason.TARGET_QUERY_FAILED),
            result,
        )
    }

    @Test
    fun `restricted permission or target visibility cannot become ready`() {
        val restrictedPermission = preflightContext().copy(
            permission = MediaPermissionSnapshot(selectedVisualAccess = true),
        )
        val permissionSource = FakeReadOnlyMoveMetadataSource()
        val permissionResult = MovePreflightEvaluator(permissionSource).evaluate(restrictedPermission)
            as MovePreflightResult.Indeterminate
        assertEquals(MovePreflightIndeterminateReason.INSUFFICIENT_VISIBILITY, permissionResult.reason)
        assertTrue(permissionSource.calls.isEmpty())

        val visibilitySource = FakeReadOnlyMoveMetadataSource().apply {
            targetResult = MoveTargetReadResult.Available(
                emptyList(),
                MoveQueryVisibility.UNKNOWN,
            )
        }
        val visibilityResult = MovePreflightEvaluator(visibilitySource).evaluate(preflightContext())
            as MovePreflightResult.Indeterminate
        assertEquals(
            MovePreflightIndeterminateReason.TARGET_VISIBILITY_UNCERTAIN,
            visibilityResult.reason,
        )
    }

    @Test
    fun `cross volume request is rejected by the existing safe move contract`() {
        assertThrows(IllegalArgumentException::class.java) {
            request.copy(target = request.target.copy(volumeName = "external_secondary"))
        }
    }

    @Test
    fun `traversal and media incompatible targets are rejected`() {
        val traversalRequest = request.copy(
            target = request.target.copy(relativePath = "Pictures/../Silinecekler/"),
        )
        val traversalApproval = approval.copy(request = traversalRequest)
        val traversalPolicy = policyFor(traversalRequest)
        val traversal = MovePreflightEvaluator(FakeReadOnlyMoveMetadataSource()).evaluate(
            preflightContext(traversalApproval, traversalPolicy),
        )
        assertEquals(
            MovePreflightResult.Rejected(MovePreflightRejectionReason.INVALID_TARGET_PATH),
            traversal,
        )

        val videoDirectoryRequest = request.copy(
            target = request.target.copy(relativePath = "Movies/Silinecekler/"),
        )
        val videoDirectoryApproval = approval.copy(request = videoDirectoryRequest)
        val incompatible = MovePreflightEvaluator(FakeReadOnlyMoveMetadataSource()).evaluate(
            preflightContext(videoDirectoryApproval, policyFor(videoDirectoryRequest)),
        )
        assertEquals(
            MovePreflightResult.Rejected(
                MovePreflightRejectionReason.TARGET_MEDIA_DIRECTORY_MISMATCH,
            ),
            incompatible,
        )
    }

    @Test
    fun `target outside caller supplied A B policy is rejected`() {
        val other = request.copy(target = request.target.copy(relativePath = "Pictures/Other/"))
        val result = MovePreflightEvaluator(FakeReadOnlyMoveMetadataSource()).evaluate(
            preflightContext(approval.copy(request = other), targetPolicy),
        )

        assertEquals(
            MovePreflightResult.Rejected(MovePreflightRejectionReason.TARGET_NOT_APPROVED),
            result,
        )
    }

    @Test
    fun `missing source is indeterminate and is never interpreted as deleted`() {
        val source = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.Missing
        }
        val result = MovePreflightEvaluator(source).evaluate(preflightContext())

        assertEquals(
            MovePreflightResult.Indeterminate(
                MovePreflightIndeterminateReason.SOURCE_NOT_VISIBLE,
                requiresNewSnapshotAndApproval = false,
            ),
            result,
        )
    }

    @Test
    fun `legacy journal without approval evidence cannot become ready`() {
        val source = FakeReadOnlyMoveMetadataSource()
        val legacyRecord = preflightRecord().copy(approvalEvidence = null)

        val result = MovePreflightEvaluator(source).evaluate(
            preflightContext(selectedJournalRecord = legacyRecord),
        )

        assertEquals(
            MovePreflightResult.Indeterminate(
                MovePreflightIndeterminateReason.APPROVAL_EVIDENCE_MISSING,
                requiresNewSnapshotAndApproval = true,
            ),
            result,
        )
        assertTrue(source.calls.isEmpty())
    }

    @Test
    fun `source access loss and query failure remain distinct fail closed results`() {
        val deniedSource = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.AccessDenied
        }
        val denied = MovePreflightEvaluator(deniedSource).evaluate(preflightContext())
        assertEquals(
            MovePreflightResult.Indeterminate(
                MovePreflightIndeterminateReason.SOURCE_ACCESS_LOST,
                requiresNewSnapshotAndApproval = false,
            ),
            denied,
        )

        val errorSource = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.Error
        }
        val error = MovePreflightEvaluator(errorSource).evaluate(preflightContext())
        assertEquals(
            MovePreflightResult.Error(MovePreflightErrorReason.SOURCE_QUERY_FAILED),
            error,
        )
    }

    @Test
    fun `journal operation and approved snapshot must match`() {
        val otherOperation = MoveOperationLink(MoveOperationId("operation-other"))
        val otherRequest = request.copy(operation = otherOperation)
        val result = MovePreflightEvaluator(FakeReadOnlyMoveMetadataSource()).evaluate(
            preflightContext(
                selectedApproval = approval.copy(request = otherRequest),
                selectedPolicy = policyFor(otherRequest),
                selectedJournalRecord = preflightRecord(approval),
            ),
        )

        assertEquals(
            MovePreflightResult.Rejected(MovePreflightRejectionReason.JOURNAL_MISMATCH),
            result,
        )
    }

    @Test
    fun `ready evidence integrates with the existing state machine only after fresh write check`() {
        val ready = MovePreflightEvaluator(FakeReadOnlyMoveMetadataSource())
            .evaluate(preflightContext()) as MovePreflightResult.Ready
        var state = MoveItemState.initial(request)
        state = SafeMoveStateMachine.transition(
            state,
            MoveEvent.UserApprovalRecorded(state.scope, true),
        )
        state = SafeMoveStateMachine.transition(
            state,
            MoveEvent.WriteAuthorizationRecorded(state.scope, true),
        )

        val next = SafeMoveStateMachine.transition(
            state,
            MoveEvent.PreconditionsChecked(
                state.scope,
                ready.asMovePreconditions(writeAccessStillValid = true),
            ),
        )
        assertEquals(MoveItemPhase.AWAITING_JOURNAL, next.phase)
    }

    @Test
    fun `unknown reconciliation succeeds only with exact target evidence`() {
        val source = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.Missing
            targetResult = MoveTargetReadResult.Available(
                listOf(observedTarget),
                MoveQueryVisibility.COMPLETE,
            )
        }
        val result = UnknownMoveReconciler(source).reconcile(reconciliationContext())

        assertTrue(result is MoveReconciliationResult.Succeeded)
        assertEquals(request.scope, result.scope)
        assertTrue((result as MoveReconciliationResult.Succeeded).evidence != null)
        assertEquals(
            PostUpdateResolution.TARGET_STATE_VERIFIED,
            result.recommendedJournalResolutionFor(request.scope),
        )
    }

    @Test
    fun `source and target evidence together remain unknown`() {
        val source = FakeReadOnlyMoveMetadataSource().apply {
            targetResult = MoveTargetReadResult.Available(
                listOf(observedTarget),
                MoveQueryVisibility.COMPLETE,
            )
        }
        val result = UnknownMoveReconciler(source).reconcile(reconciliationContext())

        assertEquals(
            MoveReconciliationResult.Unknown(
                request.scope,
                MoveReconciliationUnknownReason.SOURCE_TARGET_CONFLICT,
            ),
            result,
        )
    }

    @Test
    fun `neither source nor target visible remains unknown`() {
        val source = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.Missing
        }
        val result = UnknownMoveReconciler(source).reconcile(reconciliationContext())

        assertEquals(
            MoveReconciliationResult.Unknown(
                request.scope,
                MoveReconciliationUnknownReason.SOURCE_AND_TARGET_NOT_VISIBLE,
            ),
            result,
        )
    }

    @Test
    fun `permission loss remains unknown`() {
        val source = FakeReadOnlyMoveMetadataSource()
        val result = UnknownMoveReconciler(source).reconcile(
            reconciliationContext().copy(
                permission = MediaPermissionSnapshot(selectedVisualAccess = true),
            ),
        )

        assertEquals(
            MoveReconciliationResult.Unknown(
                request.scope,
                MoveReconciliationUnknownReason.INSUFFICIENT_VISIBILITY,
            ),
            result,
        )
        assertTrue(source.calls.isEmpty())
    }

    @Test
    fun `unexpected provider rename remains unknown`() {
        val source = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.Found(
                observedTarget.copy(displayName = "synthetic (1).jpg"),
            )
        }
        val result = UnknownMoveReconciler(source).reconcile(reconciliationContext())

        assertEquals(
            MoveReconciliationResult.Unknown(
                request.scope,
                MoveReconciliationUnknownReason.UNEXPECTED_RENAME,
            ),
            result,
        )
    }

    @Test
    fun `source at original path proves no effect only with returned zero rows`() {
        val proven = UnknownMoveReconciler(FakeReadOnlyMoveMetadataSource()).reconcile(
            reconciliationContext(journalRecord = dispatchedRecord(returnedRows = 0)),
        )
        assertTrue(proven is MoveReconciliationResult.FailedNoEffect)
        assertEquals(request.scope, proven.scope)
        assertTrue((proven as MoveReconciliationResult.FailedNoEffect).evidence != null)

        val unobserved = UnknownMoveReconciler(FakeReadOnlyMoveMetadataSource()).reconcile(
            reconciliationContext(),
        )
        assertEquals(
            MoveReconciliationResult.Unknown(
                request.scope,
                MoveReconciliationUnknownReason.SOURCE_STILL_VISIBLE_BUT_NO_EFFECT_UNPROVEN,
            ),
            unobserved,
        )
    }

    @Test
    fun `version change and fingerprint mismatch remain unknown`() {
        val versionSource = FakeReadOnlyMoveMetadataSource().apply {
            volumeResult = MoveVolumeReadResult.Available(currentVolume.copy(version = "v2"))
        }
        val version = UnknownMoveReconciler(versionSource).reconcile(reconciliationContext())
        assertEquals(
            MoveReconciliationResult.Unknown(
                request.scope,
                MoveReconciliationUnknownReason.MEDIASTORE_VERSION_CHANGED,
            ),
            version,
        )

        val hash = "a".repeat(64)
        val hashApproval = approval.copy(
            syntheticContentSha256 = hash,
            syntheticFingerprintVerified = true,
        )
        val fingerprintSource = FakeReadOnlyMoveMetadataSource().apply {
            itemResult = MoveMediaReadResult.Missing
            targetResult = MoveTargetReadResult.Available(
                listOf(observedTarget.copy(syntheticContentSha256 = "b".repeat(64))),
                MoveQueryVisibility.COMPLETE,
            )
        }
        val fingerprint = UnknownMoveReconciler(fingerprintSource).reconcile(
            reconciliationContext(
                journalRecord = dispatchedRecord(approvalEvidence = hashApproval),
                approval = hashApproval,
            ),
        )
        assertEquals(
            MoveReconciliationResult.Unknown(
                request.scope,
                MoveReconciliationUnknownReason.FINGERPRINT_MISMATCH_OR_UNAVAILABLE,
            ),
            fingerprint,
        )
    }

    @Test
    fun `reconciliation result cannot be written to another operation scope`() {
        val result = MoveReconciliationResult.Succeeded(request.scope)
        val otherScope = request.scope.copy(operationId = MoveOperationId("operation-other"))

        assertNull(result.recommendedJournalResolutionFor(otherScope))
        assertEquals(
            PostUpdateResolution.TARGET_STATE_VERIFIED,
            result.recommendedJournalResolutionFor(request.scope),
        )
    }

    private fun assertRejected(
        source: FakeReadOnlyMoveMetadataSource,
        reason: MovePreflightRejectionReason,
    ) {
        assertEquals(
            MovePreflightResult.Rejected(reason),
            MovePreflightEvaluator(source).evaluate(preflightContext()),
        )
    }

    private fun preflightContext(
        selectedApproval: MoveApprovalEvidence = approval,
        selectedPolicy: ApprovedMoveTargetPolicy = targetPolicy,
        selectedJournalRecord: MoveJournalRecord = preflightRecord(selectedApproval),
    ) = MovePreflightContext(
        journalRecord = selectedJournalRecord,
        approval = selectedApproval,
        permission = MediaPermissionSnapshot(fullImageAccess = true),
        targetPolicy = selectedPolicy,
    )

    private fun reconciliationContext(
        journalRecord: MoveJournalRecord = dispatchedRecord(),
        approval: MoveApprovalEvidence = Companion.approval,
    ) = MoveReconciliationContext(
        journalRecord = journalRecord,
        approval = approval,
        permission = MediaPermissionSnapshot(fullImageAccess = true),
        targetPolicy = targetPolicy,
        checkedAtEpochMillis = 8,
    )

    private fun preflightRecord(
        selectedApproval: MoveApprovalEvidence = approval,
    ): MoveJournalRecord = MoveJournalRecord.initial(
        selectedApproval.request,
        nowEpochMillis = 1,
        processSessionId = "session-1",
        approvalEvidence = selectedApproval,
    ).copy(
        phase = MoveItemPhase.AWAITING_PRECONDITION_CHECK,
        userApproved = true,
        userApprovalAtEpochMillis = 2,
        writeAuthorized = true,
        writeAuthorizationAtEpochMillis = 3,
        updatedAtEpochMillis = 3,
        recordVersion = 2,
    )

    private fun dispatchedRecord(
        returnedRows: Int? = null,
        approvalEvidence: MoveApprovalEvidence = approval,
    ): MoveJournalRecord {
        val base = MoveJournalRecord.initial(
            approvalEvidence.request,
            1,
            "session-1",
            approvalEvidence,
        ).copy(
            phase = MoveItemPhase.UPDATE_DISPATCHED,
            userApproved = true,
            userApprovalAtEpochMillis = 2,
            writeAuthorized = true,
            writeAuthorizationAtEpochMillis = 3,
            checkedPreconditions = safePreconditions,
            preconditionsCheckedAtEpochMillis = 4,
            journalPersistedAtEpochMillis = 5,
            updateDispatchedAtEpochMillis = 6,
            updatedAtEpochMillis = 6,
            recordVersion = 5,
        )
        return if (returnedRows == null) {
            base
        } else {
            base.copy(
                updateInvocationObservation = UpdateInvocationObservation.RETURNED,
                updateAffectedRows = returnedRows,
                updateInvocationObservedAtEpochMillis = 7,
                updatedAtEpochMillis = 7,
                recordVersion = 6,
            )
        }
    }

    private fun policyFor(selectedRequest: SafeMoveRequest) = ApprovedMoveTargetPolicy(
        listOf(
            ApprovedMoveTarget(
                MoveTargetOptionId("A"),
                MediaKind.IMAGE,
                selectedRequest.target,
            ),
        ),
    )

    private companion object {
        val operation = MoveOperationLink(MoveOperationId("operation-1"))
        val itemId = MoveItemId("item-1")
        val request = SafeMoveRequest(
            operation = operation,
            source = MoveSourceIdentity(
                itemId = itemId,
                contentUri = "content://media/external_primary/images/media/1",
                volumeName = "external_primary",
                mediaStoreId = 1,
            ),
            approvedRevision = MoveSourceRevision(
                displayName = "synthetic.jpg",
                relativePath = "DCIM/TestSource/",
                sizeBytes = 128,
                modifiedEpochSeconds = 1,
                generationModified = 5,
            ),
            target = MoveTarget(
                volumeName = "external_primary",
                relativePath = "DCIM/Silinecekler/",
                displayName = "synthetic.jpg",
            ),
        )
        val currentVolume = MediaStoreVolumeSnapshot("external_primary", "v1", 10)
        val approval = MoveApprovalEvidence(
            request = request,
            approvedTargetOptionId = MoveTargetOptionId("A"),
            mediaKind = MediaKind.IMAGE,
            mimeType = "image/jpeg",
            approvedVolume = MediaStoreVolumeSnapshot("external_primary", "v1", 5),
        )
        val targetPolicy = ApprovedMoveTargetPolicy(
            listOf(ApprovedMoveTarget(MoveTargetOptionId("A"), MediaKind.IMAGE, request.target)),
        )
        val observedSource = ObservedMoveMedia(
            contentUri = request.source.contentUri,
            mediaStoreId = request.source.mediaStoreId,
            volumeName = request.source.volumeName,
            mediaKind = MediaKind.IMAGE,
            mimeType = "image/jpeg",
            displayName = request.approvedRevision.displayName,
            relativePath = request.approvedRevision.relativePath,
            sizeBytes = request.approvedRevision.sizeBytes,
            modifiedEpochSeconds = request.approvedRevision.modifiedEpochSeconds,
            generationModified = request.approvedRevision.generationModified,
        )
        val observedTarget = observedSource.copy(
            relativePath = request.target.relativePath,
            generationModified = 6,
        )
        val safePreconditions = MovePreconditions(
            writeAccessStillValid = true,
            sourceIsReadable = true,
            sourceIdentityMatches = true,
            sourceRevisionMatches = true,
            sourceAndTargetShareVolume = true,
            targetPathIsCompatible = true,
            targetNameIsAvailable = true,
        )
    }
}

private class FakeReadOnlyMoveMetadataSource : ReadOnlyMoveMetadataSource {
    val calls = mutableListOf<String>()
    var volumeResult: MoveVolumeReadResult = MoveVolumeReadResult.Available(
        MediaStoreVolumeSnapshot("external_primary", "v1", 10),
    )
    var itemResult: MoveMediaReadResult = MoveMediaReadResult.Found(
        ObservedMoveMedia(
            contentUri = "content://media/external_primary/images/media/1",
            mediaStoreId = 1,
            volumeName = "external_primary",
            mediaKind = MediaKind.IMAGE,
            mimeType = "image/jpeg",
            displayName = "synthetic.jpg",
            relativePath = "DCIM/TestSource/",
            sizeBytes = 128,
            modifiedEpochSeconds = 1,
            generationModified = 5,
        ),
    )
    var targetResult: MoveTargetReadResult = MoveTargetReadResult.Available(
        emptyList(),
        MoveQueryVisibility.COMPLETE,
    )

    override fun readVolume(volumeName: String): MoveVolumeReadResult {
        calls += "volume"
        return volumeResult
    }

    override fun readItem(contentUri: String): MoveMediaReadResult {
        calls += "item"
        return itemResult
    }

    override fun readTarget(query: MoveTargetQuery): MoveTargetReadResult {
        calls += "target"
        return targetResult
    }
}
