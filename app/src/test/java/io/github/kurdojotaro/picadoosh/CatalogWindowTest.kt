package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPagePosition
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogStreamKey
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogStreamPosition
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogVolumeRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogWindowTest {
    @Test
    fun `append keeps only three pages and exposes a reverse token`() {
        var window = CatalogWindow.fromStart(page(800L downTo 601L, token(601)), SORT, FILTER)
        window = window.append(
            token(601),
            page(600L downTo 401L, token(401), token(600, MediaCatalogSort.OLDEST_FIRST)),
        )
        window = window.append(
            token(401),
            page(400L downTo 201L, token(201), token(400, MediaCatalogSort.OLDEST_FIRST)),
        )
        window = window.append(
            token(201),
            page(200L downTo 1L, null, token(200, MediaCatalogSort.OLDEST_FIRST)),
        )

        assertEquals(600, window.items.size)
        assertEquals(600L, window.items.first().mediaStoreId)
        assertEquals(1L, window.items.last().mediaStoreId)
        assertEquals(MediaCatalogSort.OLDEST_FIRST, window.previousPageToken?.sort)
        assertEquals(600L, window.previousPageToken?.streamPositions?.single()?.position?.mediaStoreId)
    }

    @Test
    fun `end query reverses the opposite page and prepend returns toward middle`() {
        var window = CatalogWindow.fromEnd(
            page(1L..200L, token(200, MediaCatalogSort.OLDEST_FIRST)),
            SORT,
            FILTER,
        )
        assertEquals(200L, window.items.first().mediaStoreId)
        assertEquals(1L, window.items.last().mediaStoreId)
        assertNull(window.nextPageToken)

        val previous = checkNotNull(window.previousPageToken)
        window = window.prepend(
            previous,
            page(
                201L..400L,
                token(400, MediaCatalogSort.OLDEST_FIRST),
                token(201, MediaCatalogSort.NEWEST_FIRST),
            ),
        )
        assertEquals(400L, window.items.first().mediaStoreId)
        assertEquals(1L, window.items.last().mediaStoreId)
        assertEquals(400, window.items.size)
    }

    @Test
    fun `exact duplicate identity is not repeated across page boundary`() {
        val first = page(listOf(item(3), item(2)), token(2))
        val second = page(
            listOf(item(2), item(1)),
            null,
            token(2, MediaCatalogSort.OLDEST_FIRST),
        )
        val window = CatalogWindow.fromStart(first, SORT, FILTER).append(token(2), second)

        assertEquals(listOf(3L, 2L, 1L), window.items.map { it.mediaStoreId })
    }

    private fun page(
        ids: Iterable<Long>,
        next: MediaCatalogPageToken?,
        previous: MediaCatalogPageToken? = null,
    ) = page(ids.map(::item), next, previous)

    private fun page(
        items: List<MediaCatalogItem>,
        next: MediaCatalogPageToken?,
        previous: MediaCatalogPageToken? = null,
    ) = MediaCatalogResult.Available(
        items = items,
        nextPageToken = next,
        previousPageToken = previous,
        windowLimit = 200,
    )

    private fun token(
        id: Long,
        sort: MediaCatalogSort = SORT,
    ) = MediaCatalogPageToken(
        streamPositions = listOf(
            MediaCatalogStreamPosition(
                MediaCatalogStreamKey("external_primary", MediaKind.IMAGE),
                MediaCatalogPagePosition(id.coerceAtLeast(0), id.coerceAtLeast(0)),
            ),
        ),
        volumeRevisions = listOf(MediaCatalogVolumeRevision("external_primary", "v1", 1)),
        sort = sort,
        filter = FILTER,
    )

    private fun item(id: Long) = MediaCatalogItem(
        mediaStoreId = id,
        volumeName = "external_primary",
        contentUri = "content://media/external_primary/images/media/$id",
        kind = MediaKind.IMAGE,
        displayName = "synthetic-$id.jpg",
        mimeType = "image/jpeg",
        sizeBytes = 128,
        modifiedEpochSeconds = id.coerceAtLeast(0),
    )

    private companion object {
        val SORT = MediaCatalogSort.NEWEST_FIRST
        val FILTER = MediaCatalogFilter.IMAGES
    }
}
