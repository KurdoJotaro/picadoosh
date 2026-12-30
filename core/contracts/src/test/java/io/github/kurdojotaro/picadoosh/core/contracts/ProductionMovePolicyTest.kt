package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ProductionMovePolicyTest {
    private val policy = ProductionMovePolicy { null }

    @Test
    fun exactSelectedImageCanOnlyTargetSt01A() {
        val approval = imageApproval()
        assertNotNull(policy.policyFor(approval))
        assertNull(policy.policyFor(approval.copy(request = approval.request.copy(
            target = approval.request.target.copy(relativePath = "Pictures/Silinecekler/"),
        ))))
        assertNull(policy.policyFor(approval.copy(
            approvedTargetOptionId = MoveTargetOptionId("ST-01-B"),
        )))
    }

    @Test
    fun ownerRevisionAndExactIdentityAreMandatory() {
        val approval = imageApproval()
        assertNull(policy.policyFor(approval.copy(expectedOwnerPackageName = null)))
        assertNull(policy.policyFor(approval.copy(
            expectedOwnerPackageName = M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID,
        )))
        assertNull(policy.policyFor(approval.copy(request = approval.request.copy(
            approvedRevision = approval.request.approvedRevision.copy(generationModified = null),
        ))))
        assertNull(policy.policyFor(approval.copy(request = approval.request.copy(
            source = approval.request.source.copy(contentUri =
                "content://media/external_primary/images/media/8"),
        ))))
        assertNull(policy.policyFor(approval.copy(request = approval.request.copy(
            source = approval.request.source.copy(itemId = MoveItemId("wrong")),
        ))))
    }

    @Test
    fun syntheticEvidenceWrongCollectionAndVolumeCannotEnterProductionPolicy() {
        val approval = imageApproval()
        assertNull(policy.policyFor(approval.copy(
            syntheticContentSha256 = "A".repeat(64),
            syntheticFingerprintVerified = true,
        )))
        assertNull(policy.policyFor(approval.copy(request = approval.request.copy(
            source = approval.request.source.copy(contentUri =
                "content://media/external_primary/video/media/7"),
        ))))
        assertNull(policy.policyFor(approval.copy(request = approval.request.copy(
            source = approval.request.source.copy(volumeName = "external_other"),
            target = approval.request.target.copy(volumeName = "external_other"),
        ), approvedVolume = MediaStoreVolumeSnapshot("external_other", "v1", 10))))
    }

    @Test
    fun undoWithoutSuccessfulLinkedMoveIsDenied() {
        val approval = imageApproval()
        val undo = approval.copy(
            request = approval.request.copy(
                operation = MoveOperationLink(MoveOperationId("undo"), MoveOperationId("first")),
                approvedRevision = approval.request.approvedRevision.copy(
                    relativePath = ProductionMovePolicy.TARGET_PATH,
                ),
                target = approval.request.target.copy(relativePath = "Pictures/Original/"),
            ),
            approvedTargetOptionId = MoveTargetOptionId(ProductionMovePolicy.UNDO_OPTION),
        )
        assertNull(policy.policyFor(undo))
    }

    @Test
    fun undoRequiresTheSameItemAndTheExactOriginalPath() {
        val forward = imageApproval()
        val succeeded = succeededForward(forward)
        val linkedPolicy = ProductionMovePolicy { id ->
            succeeded.takeIf { id == forward.request.operation.operationId }
        }
        val undo = forward.copy(
            request = forward.request.copy(
                operation = MoveOperationLink(MoveOperationId("undo"), MoveOperationId("first")),
                approvedRevision = forward.request.approvedRevision.copy(
                    relativePath = ProductionMovePolicy.TARGET_PATH,
                    generationModified = 5,
                ),
                target = forward.request.target.copy(relativePath = "Pictures/Original/"),
            ),
            approvedTargetOptionId = MoveTargetOptionId(ProductionMovePolicy.UNDO_OPTION),
        )
        assertEquals("a".repeat(64), linkedPolicy.policyFor(undo)?.expectedUndoSha256)
        val before = requireNotNull(succeeded.preflightEvidence)
        val after = requireNotNull(succeeded.postflightEvidence)
        assertNull(ProductionMovePolicy {
            succeeded.copy(postflightEvidence = after.copy(syntheticContentSha256 = "b".repeat(64)))
        }.policyFor(undo))
        assertNull(ProductionMovePolicy {
            succeeded.copy(
                preflightEvidence = before.copy(fingerprintVerification = MoveFingerprintVerification.NOT_REQUESTED,
                    syntheticContentSha256 = null),
                postflightEvidence = after.copy(fingerprintVerification = MoveFingerprintVerification.NOT_REQUESTED,
                    syntheticContentSha256 = null),
            )
        }.policyFor(undo))
        assertNull(linkedPolicy.policyFor(undo.copy(request = undo.request.copy(
            target = undo.request.target.copy(relativePath = "Pictures/Other/"),
        ))))
        assertNull(linkedPolicy.policyFor(undo.copy(request = undo.request.copy(
            source = undo.request.source.copy(itemId = MoveItemId("external_primary:8")),
        ))))
        assertNull(linkedPolicy.policyFor(undo.copy(request = undo.request.copy(
            approvedRevision = undo.request.approvedRevision.copy(generationModified = 6),
        ))))
        assertNull(linkedPolicy.policyFor(undo.copy(
            approvedVolume = undo.approvedVolume.copy(version = "rebuilt-volume"),
        )))
        assertNull(linkedPolicy.policyFor(undo.copy(
            approvedVolume = undo.approvedVolume.copy(generation = 9),
        )))
        assertNull(ProductionMovePolicy { succeeded.copy(postflightEvidence = null) }.policyFor(undo))
        assertNull(ProductionMovePolicy { succeeded.copy(itemOutcome = MoveItemOutcome.PENDING) }.policyFor(undo))
        val syntheticPrior = succeeded.copy(
            approvalEvidence = forward.copy(
                syntheticContentSha256 = "A".repeat(64),
                syntheticFingerprintVerified = true,
            ),
            preflightEvidence = succeeded.preflightEvidence?.copy(
                fingerprintVerification = MoveFingerprintVerification.MATCHED,
                syntheticContentSha256 = "A".repeat(64),
            ),
            postflightEvidence = succeeded.postflightEvidence?.copy(
                fingerprintVerification = MoveFingerprintVerification.MATCHED,
                syntheticContentSha256 = "A".repeat(64),
            ),
        )
        MoveJournalRecordValidator.validate(syntheticPrior)
        assertNull(ProductionMovePolicy { syntheticPrior }.policyFor(undo))
    }

    private fun imageApproval(): MoveApprovalEvidence {
        val source = MoveSourceIdentity(
            MoveItemId("external_primary:7"),
            "content://media/external_primary/images/media/7",
            "external_primary",
            7,
        )
        val revision = MoveSourceRevision("sample.jpg", "Pictures/Original/", 120, 12, 4)
        val request = SafeMoveRequest(
            MoveOperationLink(MoveOperationId("first")),
            source,
            revision,
            MoveTarget("external_primary", ProductionMovePolicy.TARGET_PATH, "sample.jpg"),
        )
        return MoveApprovalEvidence(
            request,
            MoveTargetOptionId(ProductionMovePolicy.FORWARD_OPTION),
            MediaKind.IMAGE,
            "image/jpeg",
            MediaStoreVolumeSnapshot("external_primary", "v1", 10),
            expectedOwnerPackageName = "other.owner",
        )
    }

    private fun succeededForward(approval: MoveApprovalEvidence): MoveJournalRecord {
        val scope = approval.request.scope
        val preflight = MoveCheckEvidence(
            scope = scope,
            outcome = MoveEvidenceOutcome.MATCHED_PRE_UPDATE,
            volume = approval.approvedVolume,
            itemGenerationModified = approval.request.approvedRevision.generationModified,
            targetVisibility = MoveQueryVisibility.COMPLETE,
            targetCandidateCount = 0,
            fingerprintVerification = MoveFingerprintVerification.SELECTED_CONTENT_MATCHED,
            syntheticContentSha256 = "a".repeat(64),
            observedRelativePath = approval.request.approvedRevision.relativePath,
            observedDisplayName = approval.request.approvedRevision.displayName,
            checkedAtEpochMillis = 4,
            observedOwnerPackageName = approval.expectedOwnerPackageName,
        )
        val postflight = preflight.copy(
            outcome = MoveEvidenceOutcome.TARGET_VERIFIED,
            itemGenerationModified = 5,
            targetCandidateCount = 1,
            observedRelativePath = approval.request.target.relativePath,
            checkedAtEpochMillis = 7,
        )
        return MoveJournalRecord.initial(approval.request, 1, "process", approval).copy(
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
    }
}
