package io.github.kurdojotaro.picadoosh.feature.ai

import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId
import kotlin.math.sqrt

data class CategorySuggestionHit(
    val media: CategoryMediaIdentity,
    val relativeScore: Float,
    val positiveSimilarity: Float,
    val negativeSimilarity: Float?,
) {
    init {
        require(relativeScore.isFinite())
        require(positiveSimilarity.isFinite())
        require(negativeSimilarity == null || negativeSimilarity.isFinite())
    }
}

data class CategorySuggestionScope(
    val currentImageCount: Int,
    val indexedCurrentCount: Int,
    val staleIndexCount: Int,
    val staleDecisionCount: Int,
    val vectorSpaceId: String,
)

sealed interface CategorySuggestionResult {
    data class Available(
        val hits: List<CategorySuggestionHit>,
        val scope: CategorySuggestionScope,
    ) : CategorySuggestionResult

    data class WaitingForIndex(val scope: CategorySuggestionScope) : CategorySuggestionResult

    data class MissingPositiveExample(val scope: CategorySuggestionScope) : CategorySuggestionResult

    data object IndexFailure : CategorySuggestionResult
}

sealed interface CategorySuggestionPreparation {
    class Ready internal constructor(
        internal val currentByKey: Map<String, CategoryMediaIdentity>,
        internal val entryByKey: Map<String, VectorIndexEntry>,
        val scope: CategorySuggestionScope,
    ) : CategorySuggestionPreparation

    data object IndexFailure : CategorySuggestionPreparation
}

/**
 * Deterministic, threshold-free ranking over the existing local image index. It never assigns a
 * category by itself. Positive and negative human decisions shape only the proposal ordering;
 * accepted labels remain separate durable metadata.
 */
class CategorySuggestionEngine(private val store: VectorIndexStore) {
    fun prepare(currentCatalog: List<CategoryMediaIdentity>): CategorySuggestionPreparation {
        val currentImages = currentCatalog
            .asSequence()
            .filter { it.kind == MediaKind.IMAGE }
            .distinctBy { it.stableKey }
            .toList()
        val currentByKey = currentImages.associateBy { it.stableKey }
        val entries = try {
            store.loadAll()
        } catch (_: RuntimeException) {
            return CategorySuggestionPreparation.IndexFailure
        }
        val currentEntries = entries.mapNotNull { entry ->
            val current = currentByKey[entry.identity.stableKey] ?: return@mapNotNull null
            if (entry.identity.matches(current)) entry else null
        }
        val scope = CategorySuggestionScope(
            currentImageCount = currentImages.size,
            indexedCurrentCount = currentEntries.size,
            staleIndexCount = entries.count { entry ->
                val current = currentByKey[entry.identity.stableKey]
                current != null && !entry.identity.matches(current)
            },
            staleDecisionCount = 0,
            vectorSpaceId = store.vectorSpaceId,
        )
        return CategorySuggestionPreparation.Ready(
            currentByKey = currentByKey,
            entryByKey = currentEntries.associateBy { it.identity.stableKey },
            scope = scope,
        )
    }

    fun suggest(
        categoryId: UserCategoryId,
        currentCatalog: List<CategoryMediaIdentity>,
        decisions: List<CategoryDecision>,
        limit: Int,
    ): CategorySuggestionResult = when (val preparation = prepare(currentCatalog)) {
        is CategorySuggestionPreparation.Ready -> suggest(categoryId, preparation, decisions, limit)
        CategorySuggestionPreparation.IndexFailure -> CategorySuggestionResult.IndexFailure
    }

    fun suggest(
        categoryId: UserCategoryId,
        preparation: CategorySuggestionPreparation.Ready,
        decisions: List<CategoryDecision>,
        limit: Int,
    ): CategorySuggestionResult {
        require(limit in 1..MAX_SUGGESTIONS)
        val currentByKey = preparation.currentByKey
        val entryByKey = preparation.entryByKey
        val categoryDecisions = decisions.filter { it.categoryId == categoryId }
        val staleDecisionCount = categoryDecisions.count { decision ->
            currentByKey[decision.media.stableKey]?.let { current ->
                decision.media.matches(current)
            } == false
        }
        val scope = preparation.scope.copy(staleDecisionCount = staleDecisionCount)
        if (entryByKey.isEmpty()) {
            return CategorySuggestionResult.WaitingForIndex(scope)
        }
        val exactDecisions = categoryDecisions.filter { decision ->
            currentByKey[decision.media.stableKey]?.let { current ->
                decision.media.matches(current)
            } == true &&
                entryByKey[decision.media.stableKey]?.identity?.matches(decision.media) == true
        }
        val positiveEntries = exactDecisions
            .filter { decision ->
                decision.kind == CategoryDecisionKind.POSITIVE_EXAMPLE ||
                    decision.kind == CategoryDecisionKind.ACCEPTED_LABEL
            }
            .mapNotNull { entryByKey[it.media.stableKey] }
        if (positiveEntries.isEmpty()) {
            return CategorySuggestionResult.MissingPositiveExample(scope)
        }
        val positivePrototype = prototype(positiveEntries.map { it.vector })
            ?: return CategorySuggestionResult.MissingPositiveExample(scope)
        val negativePrototype = prototype(
            exactDecisions
                .filter { it.kind == CategoryDecisionKind.REJECTED_SUGGESTION }
                .mapNotNull { entryByKey[it.media.stableKey]?.vector },
        )
        val decidedKeys = categoryDecisions.mapTo(hashSetOf()) { it.media.stableKey }
        val hits = entryByKey.values.asSequence()
            .filter { it.identity.stableKey !in decidedKeys }
            .mapNotNull { entry ->
                val current = currentByKey[entry.identity.stableKey] ?: return@mapNotNull null
                val positive = entry.vector.dot(positivePrototype)
                val negative = negativePrototype?.let(entry.vector::dot)
                CategorySuggestionHit(
                    media = current,
                    relativeScore = positive - (negative?.coerceAtLeast(0f) ?: 0f),
                    positiveSimilarity = positive,
                    negativeSimilarity = negative,
                )
            }
            .sortedWith(
                compareByDescending<CategorySuggestionHit> { it.relativeScore }
                    .thenByDescending { it.positiveSimilarity }
                    .thenBy { it.media.stableKey },
            )
            .take(limit)
            .toList()
        return CategorySuggestionResult.Available(hits, scope)
    }

    private fun prototype(vectors: List<EmbeddingVector>): EmbeddingVector? {
        if (vectors.isEmpty()) return null
        val values = FloatArray(store.dimension)
        vectors.forEach { vector ->
            require(vector.dimension == store.dimension)
            vector.copyValues().forEachIndexed { index, value -> values[index] += value }
        }
        val length = sqrt(values.sumOf { it.toDouble() * it.toDouble() })
        if (length == 0.0 || !length.isFinite()) return null
        values.indices.forEach { index -> values[index] = (values[index] / length).toFloat() }
        return EmbeddingVector.checked(values, store.dimension, VectorNormalization.L2)
    }

    private fun MediaIndexIdentity.matches(other: CategoryMediaIdentity): Boolean =
        contentUri == other.contentUri &&
            volumeName == other.volumeName &&
            mediaStoreId == other.mediaStoreId &&
            modifiedEpochSeconds == other.modifiedEpochSeconds &&
            sizeBytes == other.sizeBytes

    private fun CategoryMediaIdentity.matches(other: CategoryMediaIdentity): Boolean = this == other

    private companion object {
        const val MAX_SUGGESTIONS = 100
    }
}
