package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyntheticMoveFixtureContractTest {
    @Test
    fun forwardPolicyExposesBothApprovedTargetsWithoutChoosingOne() {
        val policy = M0SyntheticMovePolicy.forwardPolicy(
            M0SyntheticMovePolicy.image,
            M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME,
        )

        assertEquals(setOf("ST-01-A", "ST-01-B"), policy.options.map { it.optionId.value }.toSet())
    }

    @Test
    fun fixtureGateRequiresExactOwnerHashSnapshotAndPrimaryVolume() {
        val valid = candidate().approvalFor(
            MoveOperationId("forward"),
            MoveTargetOptionId("ST-01-A"),
        )
        assertTrue(M0SyntheticMovePolicy.isAllowed(valid))
        assertFalse(
            M0SyntheticMovePolicy.isAllowed(
                valid.copy(expectedOwnerPackageName = "another.owner"),
            ),
        )
        assertNull(M0SyntheticMovePolicy.fixtureFor(valid.copy(syntheticContentSha256 = "0".repeat(64))))
    }

    @Test
    fun undoIsIndependentOperationWithOnlyOriginalSourceAsTarget() {
        val forward = candidate().approvalFor(
            MoveOperationId("forward"),
            MoveTargetOptionId("ST-01-B"),
        )
        val movedCandidate = candidate().copy(
            revision = candidate().revision.copy(relativePath = forward.request.target.relativePath),
        )
        val undo = movedCandidate.approvalFor(
            MoveOperationId("undo"),
            MoveTargetOptionId("UNDO-FIXTURE-SOURCE"),
            undoOf = forward.request.operation.operationId,
        )

        assertTrue(M0SyntheticMovePolicy.isAllowed(undo))
        assertEquals(forward.request.operation.operationId, undo.request.operation.undoOf)
        assertEquals(M0SyntheticMovePolicy.image.sourceRelativePath, undo.request.target.relativePath)
    }

    @Test
    fun videoUsesTheSameFixtureGateWithItsMediaSpecificTarget() {
        val videoCandidate = candidate(M0SyntheticMovePolicy.video)
        val forward = videoCandidate.approvalFor(
            MoveOperationId("video-forward"),
            MoveTargetOptionId("ST-01-B"),
        )

        assertTrue(M0SyntheticMovePolicy.isAllowed(forward))
        assertEquals(MediaKind.VIDEO, forward.mediaKind)
        assertEquals("Movies/Silinecekler/", forward.request.target.relativePath)

        val undo = videoCandidate.copy(
            revision = videoCandidate.revision.copy(
                relativePath = forward.request.target.relativePath,
            ),
        ).approvalFor(
            MoveOperationId("video-undo"),
            MoveTargetOptionId("UNDO-FIXTURE-SOURCE"),
            undoOf = forward.request.operation.operationId,
        )
        assertTrue(M0SyntheticMovePolicy.isAllowed(undo))
        assertEquals(M0SyntheticMovePolicy.video.sourceRelativePath, undo.request.target.relativePath)
    }

    private fun candidate(
        fixture: SyntheticMoveFixture = M0SyntheticMovePolicy.image,
    ) = SyntheticFixtureCandidate(
        fixture = fixture,
        source = MoveSourceIdentity(
            MoveItemId("external_primary:42"),
            when (fixture.mediaKind) {
                MediaKind.IMAGE -> "content://media/external_primary/images/media/42"
                MediaKind.VIDEO -> "content://media/external_primary/video/media/42"
            },
            M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME,
            42,
        ),
        revision = MoveSourceRevision(
            fixture.displayName,
            fixture.sourceRelativePath,
            fixture.sizeBytes,
            10,
            5,
        ),
        volume = MediaStoreVolumeSnapshot(
            M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME,
            "v1",
            10,
        ),
        ownerPackageName = M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID,
    )
}
