package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogCountResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMediaCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaCatalogCategorySourceTest {
    @Test
    fun `category inventory enumerates all media independent from gallery query`() {
        val permission = MediaPermissionSnapshot(fullImageAccess = true, fullVideoAccess = true)
        val items = (1L..611L).map(::image) + video(700)
        val catalog = PagedCatalog(items)

        val result = MediaCatalogCategorySource(catalog, { permission })
            .enumerate(permission)

        val complete = result as CategoryCatalogInventoryResult.Complete
        assertEquals(612, complete.items.size)
        assertEquals(611L, complete.items[610].mediaStoreId)
        assertEquals(700L, complete.items.last().mediaStoreId)
        assertEquals(4, catalog.queryCount)
        assertTrue(catalog.requests.all { it.first == MediaCatalogSort.NEWEST_FIRST })
        assertTrue(catalog.requests.all { it.second == MediaCatalogFilter.ALL })
    }

    @Test
    fun `twelve thousand metadata are accepted and excess is explicit`() {
        val permission = MediaPermissionSnapshot(fullImageAccess = true)
        val exact = MediaCatalogCategorySource(
            PagedCatalog((1L..12_000L).map(::image)),
            { permission },
        ).enumerate(permission)
        val excess = MediaCatalogCategorySource(
            PagedCatalog((1L..12_001L).map(::image)),
            { permission },
        ).enumerate(permission)

        assertEquals(12_000, (exact as CategoryCatalogInventoryResult.Complete).items.size)
        assertEquals(CategoryCatalogInventoryResult.CapacityExceeded, excess)
    }

    @Test
    fun `permission change and incomplete snapshot fail closed`() {
        val permission = MediaPermissionSnapshot(fullImageAccess = true)
        var permissionReads = 0
        val changed = MediaCatalogCategorySource(
            PagedCatalog((1L..611L).map(::image)),
            currentPermission = {
                permissionReads += 1
                if (permissionReads < 3) permission else MediaPermissionSnapshot()
            },
        ).enumerate(permission)
        val incomplete = MediaCatalogCategorySource(
            PagedCatalog((1L..611L).map(::image), reportedCount = 612),
            { permission },
        ).enumerate(permission)

        assertEquals(CategoryCatalogInventoryResult.PermissionChanged, changed)
        assertEquals(CategoryCatalogInventoryResult.RefreshRequired, incomplete)
    }

    @Test
    fun `same-size catalog revision change fails closed`() {
        val permission = MediaPermissionSnapshot(fullImageAccess = true)
        val catalog = PagedCatalog((1L..611L).map(::image), changeRevisionAfterFirstCount = true)

        val result = MediaCatalogCategorySource(catalog, { permission }).enumerate(permission)

        assertEquals(CategoryCatalogInventoryResult.RefreshRequired, result)
    }

    private class PagedCatalog(
        private val items: List<MediaCatalogItem>,
        private val reportedCount: Int = items.size,
        private val changeRevisionAfterFirstCount: Boolean = false,
    ) : ReadOnlyMediaCatalog {
        var queryCount = 0
        private var countCalls = 0
        val requests = mutableListOf<Pair<MediaCatalogSort, MediaCatalogFilter>>()

        override fun countVisibleMedia(
            permission: MediaPermissionSnapshot,
            filter: MediaCatalogFilter,
        ): MediaCatalogCountResult {
            countCalls += 1
            val generation = if (changeRevisionAfterFirstCount && countCalls > 1) 2L else 1L
            return MediaCatalogCountResult.Available(
                totalCount = reportedCount,
                volumeRevisions = listOf(
                    io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogVolumeRevision(
                        volumeName = "external_primary",
                        generation = generation,
                        version = "version-$generation",
                    ),
                ),
            )
        }

        override fun readVisibleMedia(
            permission: MediaPermissionSnapshot,
            limit: Int,
            after: MediaCatalogPageToken?,
            sort: MediaCatalogSort,
            filter: MediaCatalogFilter,
        ): MediaCatalogResult {
            requests += sort to filter
            val offset = queryCount++ * limit
            val page = items.drop(offset).take(limit)
            val more = offset + page.size < items.size
            return MediaCatalogResult.Available(
                items = page,
                nextPageToken = if (more) {
                    MediaCatalogPageToken(
                        streamPositions = emptyList(),
                        volumeRevisions = emptyList(),
                        sort = sort,
                        filter = filter,
                    )
                } else {
                    null
                },
                windowLimit = limit,
                totalCount = reportedCount,
            )
        }

        override fun checkReadability(item: MediaCatalogItem) = MediaUriReadability.READABLE
    }

    private fun image(id: Long) = item(id, MediaKind.IMAGE, "Pictures/Cats/")

    private fun video(id: Long) = item(id, MediaKind.VIDEO, "Movies/Test/")

    private fun item(id: Long, kind: MediaKind, relativePath: String) = MediaCatalogItem(
        mediaStoreId = id,
        volumeName = "external_primary",
        contentUri = "content://media/external_primary/${kind.name.lowercase()}/media/$id",
        kind = kind,
        displayName = "item-$id",
        mimeType = if (kind == MediaKind.IMAGE) "image/jpeg" else "video/mp4",
        sizeBytes = 128,
        modifiedEpochSeconds = id,
        relativePath = relativePath,
    )
}
