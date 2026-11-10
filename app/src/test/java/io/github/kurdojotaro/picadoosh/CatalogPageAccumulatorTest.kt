package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogVolumeRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CatalogPageAccumulatorTest {
    @Test
    fun `append keeps stable ordering and removes only exact identity duplicates`() {
        val duplicate = item(id = 500, modified = 500)
        val current = MediaCatalogResult.Available(
            items = listOf(item(501, 501), duplicate),
            nextPageToken = token(),
            windowLimit = 2,
        )
        val next = MediaCatalogResult.Available(
            items = listOf(duplicate, item(499, 499)),
            nextPageToken = token(),
            windowLimit = 2,
        )

        val result = CatalogPageAccumulator.append(current, next)

        assertEquals(listOf(501L, 500L, 499L), result.items.map { it.mediaStoreId })
        assertSame(next.nextPageToken, result.nextPageToken)
    }

    @Test
    fun `more than five hundred items remain available after repeated appends`() {
        var accumulated = MediaCatalogResult.Available(
            items = emptyList(),
            nextPageToken = token(),
            windowLimit = 200,
        )
        (1L..1_205L).reversed().chunked(200).forEachIndexed { index, ids ->
            val isLast = index == 6
            accumulated = CatalogPageAccumulator.append(
                accumulated,
                MediaCatalogResult.Available(
                    items = ids.map { id -> item(id, id) },
                    nextPageToken = if (isLast) null else token(),
                    windowLimit = 200,
                ),
            )
        }

        assertEquals(1_205, accumulated.items.size)
        assertEquals(1_205, accumulated.items.map { it.contentUri }.distinct().size)
        assertEquals(1_205L, accumulated.items.first().mediaStoreId)
        assertEquals(1L, accumulated.items.last().mediaStoreId)
    }

    @Test
    fun `six hundred one item archive keeps final single item and terminal token`() {
        val pages = (1L..601L).reversed().chunked(200)
        var accumulated = MediaCatalogResult.Available(
            items = pages.first().map { id -> item(id, id) },
            nextPageToken = token(1),
            windowLimit = 200,
        )
        val observedSizes = mutableListOf(accumulated.items.size)

        pages.drop(1).forEachIndexed { index, ids ->
            val finalPage = index == pages.drop(1).lastIndex
            accumulated = CatalogPageAccumulator.append(
                accumulated,
                MediaCatalogResult.Available(
                    items = ids.map { id -> item(id, id) },
                    nextPageToken = if (finalPage) null else token((index + 2).toLong()),
                    windowLimit = 200,
                ),
            )
            observedSizes += accumulated.items.size
        }

        assertEquals(listOf(200, 400, 600, 601), observedSizes)
        assertEquals(601, accumulated.items.map { it.contentUri }.distinct().size)
        assertEquals(null, accumulated.nextPageToken)
    }

    private fun token(generation: Long = 1) = MediaCatalogPageToken(
        streamPositions = emptyList(),
        volumeRevisions = listOf(
            MediaCatalogVolumeRevision("external_primary", "synthetic-v1", generation),
        ),
    )

    private fun item(id: Long, modified: Long) = MediaCatalogItem(
        mediaStoreId = id,
        volumeName = "external_primary",
        contentUri = "content://media/external_primary/images/media/$id",
        kind = MediaKind.IMAGE,
        displayName = "synthetic-$id.jpg",
        mimeType = "image/jpeg",
        sizeBytes = 128,
        modifiedEpochSeconds = modified,
    )
}
