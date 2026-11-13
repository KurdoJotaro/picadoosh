package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GalleryPresentationTest {
    @Test
    fun `visible viewport reports stable one-based global positions and ignores controls`() {
        val items = (1L..200L).map { id -> item(id, MediaKind.IMAGE, id) }
        val positions = GalleryPresentation.globalPositionByStableKey(
            items = items,
            loadedStartIndex = 400,
        )

        assertEquals(
            421..423,
            GalleryPresentation.visibleGlobalRange(
                visibleKeys = listOf(
                    "catalog-previous-page",
                    items[20].catalogStableKey(),
                    items[21].catalogStableKey(),
                    items[22].catalogStableKey(),
                ),
                globalPositionByStableKey = positions,
            ),
        )
        assertNull(
            GalleryPresentation.visibleGlobalRange(
                visibleKeys = listOf("catalog-next-page"),
                globalPositionByStableKey = positions,
            ),
        )
    }

    @Test
    fun `grid keys retain volume and media identity even if a provider uri collides`() {
        val primary = item(7, MediaKind.IMAGE, 10)
        val secondary = primary.copy(volumeName = "secondary")

        val positions = GalleryPresentation.globalPositionByStableKey(
            listOf(primary, secondary),
            loadedStartIndex = 0,
        )

        assertEquals(2, positions.size)
        assertEquals(0, positions[primary.catalogStableKey()])
        assertEquals(1, positions[secondary.catalogStableKey()])
    }

    @Test
    fun `empty filter remains distinct from a truly empty catalog`() {
        assertEquals(
            GalleryEmptyState.FILTER_EMPTY,
            GalleryPresentation.emptyState(
                items = emptyList(),
                hasPreviousPage = false,
                hasNextPage = false,
                filter = MediaCatalogFilter.VIDEOS,
            ),
        )
        assertEquals(
            GalleryEmptyState.FILTER_EMPTY,
            GalleryPresentation.emptyState(
                items = emptyList(),
                hasPreviousPage = false,
                hasNextPage = false,
                filter = MediaCatalogFilter.IMAGES,
            ),
        )
        assertEquals(
            GalleryEmptyState.CATALOG_EMPTY,
            GalleryPresentation.emptyState(
                items = emptyList(),
                hasPreviousPage = false,
                hasNextPage = false,
                filter = MediaCatalogFilter.ALL,
            ),
        )
    }

    @Test
    fun `paging state is never presented as an empty catalog`() {
        assertEquals(
            GalleryEmptyState.NONE,
            GalleryPresentation.emptyState(
                items = emptyList(),
                hasPreviousPage = false,
                hasNextPage = true,
                filter = MediaCatalogFilter.VIDEOS,
            ),
        )
    }

    @Test
    fun `filter and date ordering are deterministic`() {
        val oldestImage = item(1, MediaKind.IMAGE, 10)
        val video = item(2, MediaKind.VIDEO, 20)
        val newestImage = item(3, MediaKind.IMAGE, 30)
        val items = listOf(video, oldestImage, newestImage)

        assertEquals(
            listOf(newestImage, oldestImage),
            GalleryPresentation.visibleItems(
                items,
                GalleryFilter.IMAGES,
                GallerySort.NEWEST_FIRST,
            ),
        )
        assertEquals(
            listOf(oldestImage, video, newestImage),
            GalleryPresentation.visibleItems(items, GalleryFilter.ALL, GallerySort.OLDEST_FIRST),
        )
    }

    @Test
    fun `permission or catalog invalidation clears selected content`() {
        val selected = item(1, MediaKind.IMAGE, 10)
        val permission = MediaPermissionSnapshot(fullImageAccess = true)

        assertEquals(
            selected,
            GalleryPresentation.retainSelection(
                selected,
                permission,
                MediaCatalogResult.Available(listOf(selected)),
            ),
        )
        assertNull(
            GalleryPresentation.retainSelection(
                selected,
                permission,
                MediaCatalogResult.RefreshRequired,
            ),
        )
        assertNull(
            GalleryPresentation.retainSelection(
                selected,
                MediaPermissionSnapshot(),
                MediaCatalogResult.Available(listOf(selected)),
            ),
        )
    }

    @Test
    fun `selection is not rebound to a different item`() {
        val selected = item(1, MediaKind.IMAGE, 10)
        val replacement = item(2, MediaKind.IMAGE, 10)

        assertNull(
            GalleryPresentation.retainSelection(
                selected,
                MediaPermissionSnapshot(fullImageAccess = true),
                MediaCatalogResult.Available(listOf(replacement)),
            ),
        )
    }

    @Test
    fun `same display name never replaces volume id and uri identity`() {
        val selected = item(17, MediaKind.IMAGE, 10).copy(displayName = "foto_17.jpg")
        val sameNameCopy = item(18, MediaKind.IMAGE, 10).copy(displayName = "foto_17.jpg")

        assertNull(
            GalleryPresentation.retainSelection(
                selected,
                MediaPermissionSnapshot(fullImageAccess = true),
                MediaCatalogResult.Available(listOf(sameNameCopy)),
            ),
        )
    }

    @Test
    fun `selection requires matching volume id and uri together`() {
        val selected = item(17, MediaKind.IMAGE, 10)
        val inconsistentCatalogItem = selected.copy(
            mediaStoreId = 18,
            volumeName = "external_secondary",
        )

        assertNull(
            GalleryPresentation.retainSelection(
                selected,
                MediaPermissionSnapshot(fullImageAccess = true),
                MediaCatalogResult.Available(listOf(inconsistentCatalogItem)),
            ),
        )
    }

    private fun item(id: Long, kind: MediaKind, modified: Long) = MediaCatalogItem(
        mediaStoreId = id,
        volumeName = "external_primary",
        contentUri = "content://media/$kind/$id",
        kind = kind,
        displayName = "item-$id",
        mimeType = if (kind == MediaKind.IMAGE) "image/jpeg" else "video/mp4",
        sizeBytes = 100,
        modifiedEpochSeconds = modified,
    )
}
