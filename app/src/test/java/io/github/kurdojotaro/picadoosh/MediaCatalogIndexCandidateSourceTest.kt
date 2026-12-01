package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogCountResult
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

class MediaCatalogIndexCandidateSourceTest {
    @Test
    fun `enumerates six hundred seven images independently from gallery window`() {
        val permission = MediaPermissionSnapshot(fullImageAccess = true)
        val catalog = PagedCatalog((1L..607L).map(::item))

        val result = MediaCatalogIndexCandidateSource(catalog, { permission })
            .enumerate(permission)

        assertEquals(607, (result as IndexCandidateInventoryResult.Complete).items.size)
        assertEquals(4, catalog.queryCount)
        assertTrue(catalog.requests.all { it.first == MediaCatalogSort.NEWEST_FIRST })
        assertTrue(catalog.requests.all { it.second == MediaCatalogFilter.IMAGES })
    }

    @Test
    fun `ten thousand candidates are accepted but excess is explicit`() {
        val permission = MediaPermissionSnapshot(fullImageAccess = true)
        val exact = MediaCatalogIndexCandidateSource(
            PagedCatalog((1L..10_000L).map(::item)),
            { permission },
        ).enumerate(permission)
        val excess = MediaCatalogIndexCandidateSource(
            PagedCatalog((1L..10_001L).map(::item)),
            { permission },
        ).enumerate(permission)

        assertEquals(10_000, (exact as IndexCandidateInventoryResult.Complete).items.size)
        assertEquals(IndexCandidateInventoryResult.CapacityExceeded, excess)
    }

    @Test
    fun `scope is applied before the ten thousand write capacity gate`() {
        val permission = MediaPermissionSnapshot(fullImageAccess = true)
        val catalog = PagedCatalog((1L..12_000L).map { id ->
            item(id).copy(relativePath = if (id <= 9_000) "Pictures/Keep/" else "Pictures/Skip/")
        })
        val result = MediaCatalogIndexCandidateSource(catalog, { permission }).enumerate(
            permissionAtStart = permission,
            includes = { it.relativePath == "Pictures/Keep/" },
        )

        assertEquals(9_000, (result as IndexCandidateInventoryResult.Complete).items.size)
    }

    @Test
    fun `search resolution accepts catalogs above index capacity and retains only indexed identities`() {
        val permission = MediaPermissionSnapshot(fullImageAccess = true)
        val indexedKeys = (1L..10_000L).mapTo(hashSetOf()) {
            "external_primary:$it"
        }

        listOf(10_001 to 51, 12_000 to 60).forEach { (catalogSize, expectedQueries) ->
            val catalog = PagedCatalog((1L..catalogSize.toLong()).map(::item))
            val result = MediaCatalogIndexCandidateSource(catalog, { permission })
                .enumerateIndexed(permission, indexedKeys)

            val resolved = (result as IndexCandidateInventoryResult.Complete).items
            assertEquals(10_000, resolved.size)
            assertEquals(1L, resolved.first().mediaStoreId)
            assertEquals(10_000L, resolved.last().mediaStoreId)
            assertEquals(expectedQueries, catalog.queryCount)
        }
    }

    @Test
    fun `permission change fails closed without cleanup semantics`() {
        val granted = MediaPermissionSnapshot(fullImageAccess = true)
        var reads = 0
        val result = MediaCatalogIndexCandidateSource(
            PagedCatalog((1L..607L).map(::item)),
            currentPermission = {
                reads += 1
                if (reads < 3) granted else MediaPermissionSnapshot()
            },
        ).enumerate(granted)

        assertEquals(IndexCandidateInventoryResult.PermissionChanged, result)
    }

    private class PagedCatalog(private val items: List<MediaCatalogItem>) : ReadOnlyMediaCatalog {
        var queryCount = 0
        val requests = mutableListOf<Pair<MediaCatalogSort, MediaCatalogFilter>>()

        override fun countVisibleMedia(
            permission: MediaPermissionSnapshot,
            filter: MediaCatalogFilter,
        ): MediaCatalogCountResult = MediaCatalogCountResult.Available(
            totalCount = items.size,
            volumeRevisions = emptyList(),
        )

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
            )
        }

        override fun checkReadability(item: MediaCatalogItem) = MediaUriReadability.READABLE
    }

    private fun item(id: Long) = MediaCatalogItem(
        mediaStoreId = id,
        volumeName = "external_primary",
        contentUri = "content://media/external_primary/images/media/$id",
        kind = MediaKind.IMAGE,
        displayName = "image-$id.jpg",
        mimeType = "image/jpeg",
        sizeBytes = 128,
        modifiedEpochSeconds = id,
    )

}
