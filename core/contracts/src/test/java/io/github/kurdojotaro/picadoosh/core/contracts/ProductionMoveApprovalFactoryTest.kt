package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ProductionMoveApprovalFactoryTest {
    private val selected = MediaCatalogItem(
        mediaStoreId = 7,
        volumeName = "external_primary",
        contentUri = "content://media/external_primary/images/media/7",
        kind = MediaKind.IMAGE,
        displayName = "photo.jpg",
        mimeType = "image/jpeg",
        sizeBytes = 120,
        modifiedEpochSeconds = 12,
        relativePath = "Pictures/Source/",
    )
    private val observed = ObservedMoveMedia(
        contentUri = selected.contentUri,
        mediaStoreId = selected.mediaStoreId,
        volumeName = selected.volumeName,
        mediaKind = selected.kind,
        mimeType = selected.mimeType,
        displayName = selected.displayName,
        relativePath = requireNotNull(selected.relativePath),
        sizeBytes = selected.sizeBytes,
        modifiedEpochSeconds = selected.modifiedEpochSeconds,
        generationModified = 5,
        ownerPackageName = "owner.app",
    )
    private val volume = MediaStoreVolumeSnapshot("external_primary", "version", 12)

    @Test
    fun selectedAndObservedExactSnapshotBuildsOnlyA() {
        val approval = ProductionMoveApprovalFactory.prepare(
            selected, observed, volume, MoveOperationId("op"),
        )
        assertNotNull(approval)
        assertEquals(ProductionMovePolicy.TARGET_PATH, approval?.request?.target?.relativePath)
    }

    @Test
    fun staleSelectionAndUnknownOwnerFailClosed() {
        assertNull(ProductionMoveApprovalFactory.prepare(
            selected, observed.copy(mediaStoreId = 8), volume, MoveOperationId("op"),
        ))
        assertNull(ProductionMoveApprovalFactory.prepare(
            selected, observed.copy(generationModified = null), volume, MoveOperationId("op"),
        ))
        assertNull(ProductionMoveApprovalFactory.prepare(
            selected, observed.copy(ownerPackageName = null), volume, MoveOperationId("op"),
        ))
        assertNull(ProductionMoveApprovalFactory.prepare(
            selected.copy(relativePath = "Pictures/Other/"), observed, volume, MoveOperationId("op"),
        ))
    }
}
