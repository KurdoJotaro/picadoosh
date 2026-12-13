package io.github.kurdojotaro.picadoosh.core.contracts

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
        val succeeded = MoveJournalRecord.initial(forward.request, 1, "process", forward)
            .copy(itemOutcome = MoveItemOutcome.SUCCEEDED)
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
        assertNotNull(linkedPolicy.policyFor(undo))
        assertNull(linkedPolicy.policyFor(undo.copy(request = undo.request.copy(
            target = undo.request.target.copy(relativePath = "Pictures/Other/"),
        ))))
        assertNull(linkedPolicy.policyFor(undo.copy(request = undo.request.copy(
            source = undo.request.source.copy(itemId = MoveItemId("external_primary:8")),
        ))))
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
}
