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
    private val permission = MediaPermissionSnapshot(fullImageAccess = true)

    @Test
    fun selectedAndObservedExactSnapshotBuildsOnlyA() {
        val approval = ProductionMoveApprovalFactory.prepare(
            selected, observed, volume, permission, MoveOperationId("op"),
        )
        assertNotNull(approval)
        assertEquals(ProductionMovePolicy.TARGET_PATH, approval?.request?.target?.relativePath)
    }

    @Test
    fun videoUsesSameAPathAndRequiresVideoVisibility() {
        val video = selected.copy(
            contentUri = "content://media/external_primary/video/media/7",
            kind = MediaKind.VIDEO,
            displayName = "clip.mp4",
            mimeType = "video/mp4",
        )
        val actual = observed.copy(
            contentUri = video.contentUri,
            mediaKind = video.kind,
            displayName = video.displayName,
            mimeType = video.mimeType,
        )
        assertNull(ProductionMoveApprovalFactory.prepare(
            video, actual, volume, permission, MoveOperationId("no-video-permission"),
        ))
        val approval = ProductionMoveApprovalFactory.prepare(
            video, actual, volume, MediaPermissionSnapshot(fullVideoAccess = true), MoveOperationId("video"),
        )
        assertEquals(ProductionMovePolicy.TARGET_PATH, approval?.request?.target?.relativePath)
    }

    @Test
    fun staleSelectionAndUnknownOwnerFailClosed() {
        assertNull(ProductionMoveApprovalFactory.prepare(
            selected, observed.copy(mediaStoreId = 8), volume, permission, MoveOperationId("op"),
        ))
        assertNull(ProductionMoveApprovalFactory.prepare(
            selected, observed.copy(generationModified = null), volume, permission, MoveOperationId("op"),
        ))
        assertNull(ProductionMoveApprovalFactory.prepare(
            selected, observed.copy(ownerPackageName = null), volume, permission, MoveOperationId("op"),
        ))
        assertNull(ProductionMoveApprovalFactory.prepare(
            selected, observed.copy(ownerPackageName = M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID),
            volume, permission, MoveOperationId("fixture-owner"),
        ))
        assertNull(ProductionMoveApprovalFactory.prepare(
            selected, observed.copy(syntheticContentSha256 = "A".repeat(64)),
            volume, permission, MoveOperationId("fixture-hash"),
        ))
        assertNull(ProductionMoveApprovalFactory.prepare(
            selected.copy(relativePath = "Pictures/Other/"), observed, volume, permission, MoveOperationId("op"),
        ))
        assertNull(ProductionMoveApprovalFactory.prepare(
            selected, observed, volume, MediaPermissionSnapshot(selectedVisualAccess = true), MoveOperationId("op"),
        ))
    }
}
