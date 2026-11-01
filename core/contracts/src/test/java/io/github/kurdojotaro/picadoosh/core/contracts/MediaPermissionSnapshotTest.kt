package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaPermissionSnapshotTest {
    @Test
    fun `scope distinguishes denied selected type-specific mixed and full access`() {
        assertEquals(MediaPermissionScope.NONE, MediaPermissionSnapshot().scope)
        assertEquals(
            MediaPermissionScope.SELECTED,
            MediaPermissionSnapshot(selectedVisualAccess = true).scope,
        )
        assertEquals(
            MediaPermissionScope.IMAGES_ONLY,
            MediaPermissionSnapshot(fullImageAccess = true).scope,
        )
        assertEquals(
            MediaPermissionScope.VIDEOS_ONLY,
            MediaPermissionSnapshot(fullVideoAccess = true).scope,
        )
        assertEquals(
            MediaPermissionScope.MIXED,
            MediaPermissionSnapshot(
                fullImageAccess = true,
                selectedVisualAccess = true,
            ).scope,
        )
        assertEquals(
            MediaPermissionScope.FULL,
            MediaPermissionSnapshot(
                fullImageAccess = true,
                fullVideoAccess = true,
            ).scope,
        )
    }

    @Test
    fun `change distinguishes grant revocation and scope change`() {
        val denied = MediaPermissionSnapshot()
        val selected = MediaPermissionSnapshot(selectedVisualAccess = true)
        val full = MediaPermissionSnapshot(
            fullImageAccess = true,
            fullVideoAccess = true,
        )

        assertEquals(MediaPermissionChange.INITIAL, denied.changeFrom(null))
        assertEquals(MediaPermissionChange.UNCHANGED, denied.changeFrom(denied))
        assertEquals(MediaPermissionChange.GRANTED, selected.changeFrom(denied))
        assertEquals(MediaPermissionChange.SCOPE_CHANGED, full.changeFrom(selected))
        assertEquals(MediaPermissionChange.REVOKED, denied.changeFrom(full))
    }
}
