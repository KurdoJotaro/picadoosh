package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.feature.ai.MediaIndexIdentity
import io.github.kurdojotaro.picadoosh.feature.ai.SearchHit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LocalAiSearchPresentationTest {
    @Test
    fun defaultsToConservativeTopScoreBandAndExpandsWithoutChangingSemanticRank() {
        val ranked = (1L..50L).map { id ->
            result(
                item(id = id, revision = 1, size = 100 + id, kind = MediaKind.IMAGE),
                score = 1f - (id - 1) * 0.006f,
            )
        }

        val strongest = LocalAiSearchPresentation.displayRankedImages(ranked, expanded = false)
        val expanded = LocalAiSearchPresentation.displayRankedImages(ranked, expanded = true)

        assertEquals(listOf(1L, 2L), strongest.map { it.item.mediaStoreId })
        assertEquals((1L..20L).toList(), expanded.map { it.item.mediaStoreId })
    }

    @Test
    fun preservesSemanticRankAndRejectsStaleOrVideoHits() {
        val current = listOf(
            item(id = 1, revision = 2, size = 100, kind = MediaKind.IMAGE),
            item(id = 2, revision = 1, size = 200, kind = MediaKind.IMAGE),
            item(id = 3, revision = 1, size = 300, kind = MediaKind.VIDEO),
        )
        val hits = listOf(
            hit(id = 3, revision = 1, size = 300, score = 0.99f),
            hit(id = 2, revision = 1, size = 200, score = 0.90f),
            hit(id = 1, revision = 1, size = 100, score = 0.80f),
            hit(id = 1, revision = 2, size = 100, score = 0.70f),
        )

        val resolved = LocalAiSearchPresentation.resolveCurrentImages(hits, current)

        assertEquals(listOf(2L, 1L), resolved.map { it.item.mediaStoreId })
        assertEquals(listOf(0.90f, 0.70f), resolved.map { it.cosineScore })
    }

    @Test
    fun rejectsChangedUriAndSize() {
        val current = listOf(item(id = 4, revision = 1, size = 400, kind = MediaKind.IMAGE))
        val changedSize = hit(id = 4, revision = 1, size = 401, score = 0.9f)
        val changedUri = SearchHit(
            identity = identity(id = 4, revision = 1, size = 400).copy(
                contentUri = "content://media/external_primary/images/media/999",
            ),
            cosineScore = 0.8f,
        )

        assertEquals(
            emptyList<LocalAiSearchResult>(),
            LocalAiSearchPresentation.resolveCurrentImages(listOf(changedSize, changedUri), current),
        )
    }

    @Test
    fun revalidatesRankedResultsAgainstTheLatestCatalogWithoutChangingRank() {
        val ranked = listOf(
            result(item(id = 2, revision = 4, size = 200, kind = MediaKind.IMAGE), 0.9f),
            result(item(id = 1, revision = 3, size = 100, kind = MediaKind.IMAGE), 0.8f),
        )
        val latestCatalog = listOf(
            item(id = 2, revision = 5, size = 200, kind = MediaKind.IMAGE),
            item(id = 1, revision = 3, size = 100, kind = MediaKind.IMAGE),
        )

        val current = LocalAiSearchPresentation.retainCurrentImages(ranked, latestCatalog)

        assertEquals(listOf(1L), current.map { it.item.mediaStoreId })
        assertEquals(listOf(0.8f), current.map { it.cosineScore })
    }

    @Test
    fun dropsUnreadableHitsBeforeTheDisplayLayerAppliesItsCap() {
        val ranked = (1L..50L).map { id ->
            item(id = id, revision = 1, size = 100 + id, kind = MediaKind.IMAGE)
        }
        val hits = ranked.map { item ->
            SearchHit(item.toIdentity(), cosineScore = 1f / item.mediaStoreId)
        }

        val resolved = LocalAiSearchPresentation.resolveCurrentImages(
            hits = hits,
            currentCatalog = ranked,
            isReadable = { item -> item.mediaStoreId % 2L == 0L },
        )

        assertEquals((2L..50L step 2).toList(), resolved.map { it.item.mediaStoreId })
        assertEquals(
            (2L..40L step 2).toList(),
            LocalAiSearchPresentation.displayRankedImages(resolved, expanded = true)
                .map { it.item.mediaStoreId },
        )
    }

    @Test
    fun rejectsNonFiniteScoresBeforeTheyReachPresentation() {
        assertThrows(IllegalArgumentException::class.java) {
            result(
                item(id = 1, revision = 1, size = 100, kind = MediaKind.IMAGE),
                Float.NaN,
            )
        }
    }

    private fun MediaCatalogItem.toIdentity() = MediaIndexIdentity(
        contentUri = contentUri,
        volumeName = volumeName,
        mediaStoreId = mediaStoreId,
        modifiedEpochSeconds = modifiedEpochSeconds,
        sizeBytes = sizeBytes,
    )

    private fun result(item: MediaCatalogItem, score: Float) = LocalAiSearchResult(item, score)

    private fun item(id: Long, revision: Long, size: Long, kind: MediaKind) = MediaCatalogItem(
        mediaStoreId = id,
        volumeName = "external_primary",
        contentUri = "content://media/external_primary/images/media/$id",
        kind = kind,
        displayName = "item-$id",
        mimeType = if (kind == MediaKind.IMAGE) "image/jpeg" else "video/mp4",
        sizeBytes = size,
        modifiedEpochSeconds = revision,
    )

    private fun hit(id: Long, revision: Long, size: Long, score: Float) = SearchHit(
        identity = identity(id, revision, size),
        cosineScore = score,
    )

    private fun identity(id: Long, revision: Long, size: Long) = MediaIndexIdentity(
        contentUri = "content://media/external_primary/images/media/$id",
        volumeName = "external_primary",
        mediaStoreId = id,
        modifiedEpochSeconds = revision,
        sizeBytes = size,
    )
}
