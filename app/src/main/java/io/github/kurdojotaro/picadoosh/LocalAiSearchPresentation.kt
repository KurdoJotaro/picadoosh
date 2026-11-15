package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.feature.ai.SearchHit

object LocalAiSearchPresentation {
    fun displayRankedImages(
        rankedImages: List<LocalAiSearchResult>,
        expanded: Boolean,
    ): List<LocalAiSearchResult> {
        if (expanded) return rankedImages.take(MAX_EXPANDED_RESULTS)
        val strongestScore = rankedImages.firstOrNull()?.cosineScore ?: return emptyList()
        return rankedImages
            .takeWhile { result ->
                strongestScore - result.cosineScore <= DEFAULT_SCORE_WINDOW
            }
            .take(MAX_DEFAULT_RESULTS)
    }

    fun resolveCurrentImages(
        hits: List<SearchHit>,
        currentCatalog: List<MediaCatalogItem>,
        isReadable: (MediaCatalogItem) -> Boolean = { true },
    ): List<LocalAiSearchResult> {
        val currentByStableKey = currentCatalog
            .asSequence()
            .filter { item -> item.kind == MediaKind.IMAGE }
            .associateBy { item -> "${item.volumeName}:${item.mediaStoreId}" }
        return hits.mapNotNull { hit ->
            val current = currentByStableKey[hit.identity.stableKey] ?: return@mapNotNull null
            current.takeIf { item ->
                item.contentUri == hit.identity.contentUri &&
                    item.modifiedEpochSeconds == hit.identity.modifiedEpochSeconds &&
                    item.sizeBytes == hit.identity.sizeBytes
            }?.takeIf(isReadable)?.let { item ->
                LocalAiSearchResult(item, hit.cosineScore)
            }
        }
    }

    /** A Gallery window can disprove freshness, but absence from it is not access loss.
     * Results already carry identities resolved by the independent search inventory.
     * Permission/lifecycle invalidation remains the controller's responsibility.
     */
    fun retainCurrentImages(
        rankedImages: List<LocalAiSearchResult>,
        currentCatalog: List<MediaCatalogItem>,
    ): List<LocalAiSearchResult> {
        val currentByStableKey = currentCatalog
            .asSequence()
            .filter { item -> item.kind == MediaKind.IMAGE }
            .associateBy { item -> "${item.volumeName}:${item.mediaStoreId}" }
        return rankedImages.mapNotNull { ranked ->
            val rankedItem = ranked.item
            val current = currentByStableKey["${rankedItem.volumeName}:${rankedItem.mediaStoreId}"]
                ?: return@mapNotNull ranked
            current.takeIf { item ->
                item.contentUri == rankedItem.contentUri &&
                    item.modifiedEpochSeconds == rankedItem.modifiedEpochSeconds &&
                    item.sizeBytes == rankedItem.sizeBytes
            }?.let { item -> ranked.copy(item = item) }
        }
    }

    // The API 35 synthetic corpus measured this conservative band at P/R/F1
    // 0.74/0.84/0.79. It is not a real-photo relevance guarantee.
    private const val DEFAULT_SCORE_WINDOW = 0.01f
    private const val MAX_DEFAULT_RESULTS = 10
    private const val MAX_EXPANDED_RESULTS = 20
}
