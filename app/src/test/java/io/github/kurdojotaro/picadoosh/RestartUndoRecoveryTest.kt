package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.M0SyntheticMovePolicy
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaStoreVolumeSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetOptionId
import io.github.kurdojotaro.picadoosh.core.contracts.SyntheticFixtureCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RestartUndoRecoveryTest {
    @Test
    fun successfulForwardWithoutUndoIsRecoverableAfterRestart() {
        val forward = candidate().approvalFor(
            MoveOperationId("forward"),
            MoveTargetOptionId("ST-01-B"),
        )

        assertEquals(listOf(forward), unreversedSuccessfulForwards(listOf(forward)))
    }

    @Test
    fun successfulUndoClosesItsForwardRecoveryCandidate() {
        val forward = candidate().approvalFor(
            MoveOperationId("forward"),
            MoveTargetOptionId("ST-01-B"),
        )
        val undo = candidate().copy(
            revision = candidate().revision.copy(relativePath = forward.request.target.relativePath),
        ).approvalFor(
            MoveOperationId("undo"),
            MoveTargetOptionId("UNDO-FIXTURE-SOURCE"),
            undoOf = forward.request.operation.operationId,
        )

        assertTrue(unreversedSuccessfulForwards(listOf(forward, undo)).isEmpty())
    }

    @Test
    fun multipleUnreversedForwardsRemainAmbiguousForTheController() {
        val image = candidate().approvalFor(
            MoveOperationId("image-forward"),
            MoveTargetOptionId("ST-01-A"),
        )
        val video = candidate(MediaKind.VIDEO).approvalFor(
            MoveOperationId("video-forward"),
            MoveTargetOptionId("ST-01-B"),
        )

        assertEquals(2, unreversedSuccessfulForwards(listOf(image, video)).size)
    }

    private fun candidate(kind: MediaKind = MediaKind.IMAGE): SyntheticFixtureCandidate {
        val fixture = when (kind) {
            MediaKind.IMAGE -> M0SyntheticMovePolicy.image
            MediaKind.VIDEO -> M0SyntheticMovePolicy.video
        }
        return SyntheticFixtureCandidate(
            fixture = fixture,
            source = MoveSourceIdentity(
                itemId = MoveItemId("external_primary:42"),
                contentUri = when (kind) {
                    MediaKind.IMAGE -> "content://media/external_primary/images/media/42"
                    MediaKind.VIDEO -> "content://media/external_primary/video/media/42"
                },
                volumeName = M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME,
                mediaStoreId = 42,
            ),
            revision = MoveSourceRevision(
                displayName = fixture.displayName,
                relativePath = fixture.sourceRelativePath,
                sizeBytes = fixture.sizeBytes,
                modifiedEpochSeconds = 10,
                generationModified = 5,
            ),
            volume = MediaStoreVolumeSnapshot(
                volumeName = M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME,
                version = "v1",
                generation = 10,
            ),
            ownerPackageName = M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID,
        )
    }
}
