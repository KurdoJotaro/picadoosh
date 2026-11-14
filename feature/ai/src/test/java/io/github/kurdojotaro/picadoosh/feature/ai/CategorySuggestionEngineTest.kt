package io.github.kurdojotaro.picadoosh.feature.ai

import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategorySuggestionEngineTest {
    @Test
    fun thresholdFreeRankingCanIncludeAnUnrelatedZeroSimilarityCandidate() {
        val store = InMemoryVectorIndexStore("space-a", 8)
        val example = media(1)
        val unrelated = media(2)
        store.replace(entry(example, vector(1f, 0f)))
        store.replace(entry(unrelated, vector(0f, 1f)))
        val result = CategorySuggestionEngine(store).suggest(
            CATEGORY_ID, listOf(example, unrelated),
            listOf(decision(example, CategoryDecisionKind.POSITIVE_EXAMPLE)), 10,
        ) as CategorySuggestionResult.Available
        assertEquals(listOf(2L), result.hits.map { it.media.mediaStoreId })
        assertEquals(0f, result.hits.single().positiveSimilarity, 0.00001f)
        assertEquals(0f, result.hits.single().relativeScore, 0.00001f)
    }

    @Test
    fun suggestionsAreDeterministicUseNegativeEvidenceAndExcludeDecisions() {
        val store = InMemoryVectorIndexStore("space-a", 8)
        val positive = media(1)
        val rejected = media(2)
        val nearPositive = media(3)
        val nearRejected = media(4)
        listOf(
            positive to vector(1f, 0f),
            rejected to vector(0f, 1f),
            nearPositive to vector(0.9f, 0.1f),
            nearRejected to vector(0.7f, 0.7f),
        ).forEach { (media, vector) -> store.replace(entry(media, vector)) }
        val engine = CategorySuggestionEngine(store)
        val decisions = listOf(
            decision(positive, CategoryDecisionKind.POSITIVE_EXAMPLE),
            decision(rejected, CategoryDecisionKind.REJECTED_SUGGESTION),
        )

        val result = engine.suggest(
            categoryId = CATEGORY_ID,
            currentCatalog = listOf(positive, rejected, nearPositive, nearRejected),
            decisions = decisions,
            limit = 10,
        ) as CategorySuggestionResult.Available

        assertEquals(listOf(3L, 4L), result.hits.map { it.media.mediaStoreId })
        assertTrue(result.hits.first().relativeScore > result.hits.last().relativeScore)
        assertEquals(4, result.scope.indexedCurrentCount)
    }

    @Test
    fun changedIdentityIsNeitherLabeledNorSuggestedAsAnotherPhoto() {
        val store = InMemoryVectorIndexStore("space-a", 8)
        val old = media(9, modified = 10)
        store.replace(entry(old, vector(1f, 0f)))
        val changed = media(9, modified = 11)
        val result = CategorySuggestionEngine(store).suggest(
            categoryId = CATEGORY_ID,
            currentCatalog = listOf(changed),
            decisions = listOf(decision(old, CategoryDecisionKind.POSITIVE_EXAMPLE)),
            limit = 10,
        ) as CategorySuggestionResult.WaitingForIndex

        assertEquals(1, result.scope.staleIndexCount)
        assertEquals(1, result.scope.staleDecisionCount)
    }

    @Test
    fun modelSpaceChangeDoesNotInvalidateHumanDecisionButNeedsCurrentVectors() {
        val oldDecision = decision(media(1), CategoryDecisionKind.POSITIVE_EXAMPLE, "space-old")
        val newStore = InMemoryVectorIndexStore("space-new", 8)
        newStore.replace(entry(media(1), vector(1f, 0f), "space-new"))
        newStore.replace(entry(media(2), vector(0.8f, 0.2f), "space-new"))

        val result = CategorySuggestionEngine(newStore).suggest(
            categoryId = CATEGORY_ID,
            currentCatalog = listOf(media(1), media(2)),
            decisions = listOf(oldDecision),
            limit = 10,
        ) as CategorySuggestionResult.Available

        assertEquals("space-new", result.scope.vectorSpaceId)
        assertEquals(listOf(2L), result.hits.map { it.media.mediaStoreId })
    }

    @Test
    fun tenThousandIndexedItemsRemainBoundedAndDeterministicallyRanked() {
        val store = InMemoryVectorIndexStore("space-a", 8)
        val catalog = (1L..10_000L).map { id ->
            val media = media(id)
            val angle = id.toDouble() / 10_000.0
            store.replace(
                entry(
                    media,
                    vector(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat()),
                ),
            )
            media
        }

        val result = CategorySuggestionEngine(store).suggest(
            categoryId = CATEGORY_ID,
            currentCatalog = catalog,
            decisions = listOf(decision(catalog.first(), CategoryDecisionKind.POSITIVE_EXAMPLE)),
            limit = 100,
        ) as CategorySuggestionResult.Available

        assertEquals(10_000, result.scope.indexedCurrentCount)
        assertEquals(100, result.hits.size)
        assertEquals((2L..101L).toList(), result.hits.map { it.media.mediaStoreId })
    }

    private fun media(id: Long, modified: Long = 10) = CategoryMediaIdentity(
        volumeName = "external_primary",
        mediaStoreId = id,
        contentUri = "content://media/external_primary/images/media/$id",
        kind = MediaKind.IMAGE,
        modifiedEpochSeconds = modified,
        sizeBytes = 100,
    )

    private fun entry(
        media: CategoryMediaIdentity,
        vector: EmbeddingVector,
        space: String = "space-a",
    ) = VectorIndexEntry(
        identity = MediaIndexIdentity(
            media.contentUri,
            media.volumeName,
            media.mediaStoreId,
            media.modifiedEpochSeconds,
            media.sizeBytes,
        ),
        vectorSpaceId = space,
        vector = vector,
    )

    private fun decision(
        media: CategoryMediaIdentity,
        kind: CategoryDecisionKind,
        space: String = "space-a",
    ) = CategoryDecision(CATEGORY_ID, media, kind, space, 20)

    private fun vector(x: Float, y: Float): EmbeddingVector {
        val values = floatArrayOf(x, y, 0f, 0f, 0f, 0f, 0f, 0f)
        val norm = kotlin.math.sqrt(values.sumOf { it.toDouble() * it.toDouble() }).toFloat()
        values.indices.forEach { values[it] /= norm }
        return EmbeddingVector.checked(values, 8, VectorNormalization.L2)
    }

    private companion object {
        val CATEGORY_ID = UserCategoryId("category-1")
    }
}
