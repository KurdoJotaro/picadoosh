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
}
