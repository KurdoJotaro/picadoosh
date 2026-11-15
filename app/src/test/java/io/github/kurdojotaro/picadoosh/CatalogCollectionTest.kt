package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogCountResult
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
import kotlin.system.measureTimeMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogCollectionTest {
    @Test
    fun `append never evicts published identities and reaches a stable total`() {
        var collection = CatalogCollection.fromStart(
            page(800L downTo 601L, token(601)),
            count(800),
            SORT,
            FILTER,
        )
        collection = collection.append(
            token(601),
            page(600L downTo 401L, token(401), token(600, MediaCatalogSort.OLDEST_FIRST)),
        )
        collection = collection.append(
            token(401),
            page(400L downTo 201L, token(201), token(400, MediaCatalogSort.OLDEST_FIRST)),
        )
        collection = collection.append(
            token(201),
            page(200L downTo 1L, null, token(200, MediaCatalogSort.OLDEST_FIRST)),
        )

        assertEquals(800, collection.totalCount)
        assertEquals(800, collection.items.size)
        assertEquals(0, collection.loadedStartIndex)
        assertEquals(800, collection.loadedEndExclusive)
        assertEquals(800L, collection.items.first().mediaStoreId)
        assertEquals(1L, collection.items.last().mediaStoreId)
        assertTrue(collection.isComplete)
        assertNull(collection.previousPageToken)
        assertNull(collection.nextPageToken)
    }

    @Test
    fun `end query exposes global positions and prepend preserves the anchor identity`() {
        var collection = CatalogCollection.fromEnd(
            page(1L..200L, token(200, MediaCatalogSort.OLDEST_FIRST)),
            count(800),
            SORT,
            FILTER,
        )
        val anchor = collection.items.first()
        assertEquals(600, collection.loadedStartIndex)
        assertEquals(600, collection.globalIndexOf(anchor))

        val previous = checkNotNull(collection.previousPageToken)
        collection = collection.prepend(
            previous,
            page(
                201L..400L,
                token(400, MediaCatalogSort.OLDEST_FIRST),
                token(201, MediaCatalogSort.NEWEST_FIRST),
            ),
        )

        assertEquals(400, collection.loadedStartIndex)
        assertEquals(600, collection.globalIndexOf(anchor))
        assertEquals(400L, collection.items.first().mediaStoreId)
        assertEquals(1L, collection.items.last().mediaStoreId)
    }

    @Test
    fun `prepending from the global end reaches the start without moving an existing anchor`() {
        var collection = CatalogCollection.fromEnd(
            page(1L..200L, token(200, MediaCatalogSort.OLDEST_FIRST)),
            count(800),
            SORT,
            FILTER,
        )
        val anchor = collection.items.first { it.mediaStoreId == 100L }
        val expectedAnchorIndex = collection.globalIndexOf(anchor)

        listOf(201L..400L, 401L..600L, 601L..800L).forEachIndexed { index, ids ->
            val currentToken = checkNotNull(collection.previousPageToken)
            collection = collection.prepend(
                currentToken,
                page(
                    ids,
                    if (index < 2) token(ids.last, MediaCatalogSort.OLDEST_FIRST) else null,
                    token(ids.first, MediaCatalogSort.NEWEST_FIRST),
                ),
            )
        }

        assertEquals(800, collection.items.size)
        assertEquals(800L, collection.items.first().mediaStoreId)
        assertEquals(1L, collection.items.last().mediaStoreId)
        assertEquals(expectedAnchorIndex, collection.globalIndexOf(anchor))
        assertTrue(collection.isComplete)
    }

    @Test
    fun `boundary sizes keep every identity without duplicates`() {
        listOf(0, 1, 199, 200, 201, 400, 599, 600, 601, 607, 611, 10_000, 12_000)
            .forEach { size ->
            val ids = size.toLong() downTo 1L
            val chunks = ids.chunked(200)
            val first = chunks.firstOrNull().orEmpty()
            var collection = CatalogCollection.fromStart(
                page(first, if (chunks.size > 1) first.lastOrNull()?.let(::token) else null),
                count(size),
                SORT,
                FILTER,
            )
            chunks.drop(1).forEachIndexed { index, chunk ->
                val requested = checkNotNull(collection.nextPageToken)
                val nextChunk = chunks.getOrNull(index + 2)
                collection = collection.append(
                    requested,
                    page(
                        chunk,
                        nextChunk?.let { token(chunk.last()) },
                        token(chunk.firstOrNull() ?: 0L, MediaCatalogSort.OLDEST_FIRST),
                    ),
                )
            }

            assertEquals(size, collection.items.size)
            assertEquals(size, collection.items.map(MediaCatalogItem::stableTestKey).distinct().size)
            assertEquals(size, collection.totalCount)
            assertTrue(collection.isComplete)
        }
    }

    @Test
    fun `twelve thousand metadata retain stable random global positions`() {
        val ids = 12_000L downTo 1L
        val chunks = ids.chunked(200)
        lateinit var collection: CatalogCollection
        val elapsed = measureTimeMillis {
            collection = CatalogCollection.fromStart(
                page(chunks.first(), token(chunks.first().last())),
                count(12_000),
                SORT,
                FILTER,
            )
            chunks.drop(1).forEachIndexed { index, chunk ->
                collection = collection.append(
                    checkNotNull(collection.nextPageToken),
                    page(
                        chunk,
                        chunks.getOrNull(index + 2)?.let { token(chunk.last()) },
                        token(chunk.first(), MediaCatalogSort.OLDEST_FIRST),
                    ),
                )
            }
        }

        listOf(0, 199, 200, 599, 600, 6_137, 11_999).forEach { globalIndex ->
            assertEquals(globalIndex, collection.globalIndexOf(collection.items[globalIndex]))
        }
        assertTrue("12k metadata merge took ${elapsed}ms", elapsed < 5_000)
    }

    @Test
    fun `twelve thousand synthetic metadata stay within a conservative host heap budget`() {
        val beforeBytes = settledUsedHeapBytes()
        val chunks = (12_000L downTo 1L).chunked(200)
        var collection = CatalogCollection.fromStart(
            page(chunks.first(), token(chunks.first().last())),
            count(12_000),
            SORT,
            FILTER,
        )
        chunks.drop(1).forEachIndexed { index, chunk ->
            collection = collection.append(
                checkNotNull(collection.nextPageToken),
                page(
                    chunk,
                    chunks.getOrNull(index + 2)?.let { token(chunk.last()) },
                    token(chunk.first(), MediaCatalogSort.OLDEST_FIRST),
                ),
            )
        }
        val retainedBytes = (settledUsedHeapBytes() - beforeBytes).coerceAtLeast(0)

        assertEquals(12_000, collection.items.size)
        assertTrue(
            "12k synthetic catalog retained $retainedBytes bytes",
            retainedBytes < 64L * 1024 * 1024,
        )
        println("catalog-12k-host-retained-bytes=$retainedBytes")
    }

    @Test
    fun `exact duplicate identity is not repeated across page boundary`() {
        val first = page(listOf(item(3), item(2)), token(2))
        val second = page(
            listOf(item(2), item(1)),
            null,
            token(2, MediaCatalogSort.OLDEST_FIRST),
        )
        val collection = CatalogCollection.fromStart(first, count(3), SORT, FILTER)
            .append(token(2), second)

        assertEquals(listOf(3L, 2L, 1L), collection.items.map { it.mediaStoreId })
        assertTrue(collection.isComplete)
    }

    @Test
    fun `same MediaStore id on different volumes remains two distinct identities`() {
        val primary = item(7)
        val secondary = primary.copy(
            volumeName = "secondary",
            contentUri = "content://media/secondary/images/media/7",
        )
        val collection = CatalogCollection.fromStart(
            page(listOf(primary, secondary), null),
            count(2),
            SORT,
            FILTER,
        )

        assertEquals(2, collection.items.size)
        assertEquals(2, collection.items.map(MediaCatalogItem::stableTestKey).distinct().size)
    }

    @Test
    fun `stale revision or stale cursor cannot mutate the published collection`() {
        val current = CatalogCollection.fromStart(
            page(3L downTo 2L, token(2)),
            count(3),
            SORT,
            FILTER,
        )
        val staleRevision = listOf(MediaCatalogVolumeRevision("external_primary", "v2", 2))

        assertThrows(IllegalArgumentException::class.java) {
            current.append(
                token(999),
                page(listOf(item(1)), null, token(2, MediaCatalogSort.OLDEST_FIRST)),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            current.append(
                token(2),
                page(listOf(item(1)), null, token(2, MediaCatalogSort.OLDEST_FIRST)).copy(
                    volumeRevisions = staleRevision,
                ),
            )
        }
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
        volumeRevisions = REVISIONS,
    )

    private fun count(total: Int) = MediaCatalogCountResult.Available(total, REVISIONS)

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
        volumeRevisions = REVISIONS,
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

    private fun settledUsedHeapBytes(): Long {
        repeat(3) {
            System.gc()
            Thread.sleep(20)
        }
        return Runtime.getRuntime().run { totalMemory() - freeMemory() }
    }

    private companion object {
        val SORT = MediaCatalogSort.NEWEST_FIRST
        val FILTER = MediaCatalogFilter.IMAGES
        val REVISIONS = listOf(MediaCatalogVolumeRevision("external_primary", "v1", 1))
    }
}

private fun MediaCatalogItem.stableTestKey(): String = "$volumeName|$kind|$mediaStoreId|$contentUri"
