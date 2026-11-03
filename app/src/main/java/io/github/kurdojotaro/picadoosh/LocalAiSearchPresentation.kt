package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.feature.ai.SearchHit

object LocalAiSearchPresentation {
    fun displayRankedImages(
        rankedImages: List<MediaCatalogItem>,
        expanded: Boolean,
    ): List<MediaCatalogItem> = if (expanded) {
        rankedImages.take(MAX_EXPANDED_RESULTS)
    } else {
        rankedImages.take(STRONGEST_RESULT_COUNT)
    }

    fun resolveCurrentImages(
        hits: List<SearchHit>,
        currentCatalog: List<MediaCatalogItem>,
        isReadable: (MediaCatalogItem) -> Boolean = { true },
    ): List<MediaCatalogItem> {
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
            }
        }.filter(isReadable).take(MAX_EXPANDED_RESULTS)
    }

    /** Revalidates an already ranked result list against the newest visible MediaStore snapshot. */
    fun retainCurrentImages(
        rankedImages: List<MediaCatalogItem>,
        currentCatalog: List<MediaCatalogItem>,
    ): List<MediaCatalogItem> {
        val currentByStableKey = currentCatalog
            .asSequence()
            .filter { item -> item.kind == MediaKind.IMAGE }
            .associateBy { item -> "${item.volumeName}:${item.mediaStoreId}" }
        return rankedImages.mapNotNull { ranked ->
            val current = currentByStableKey["${ranked.volumeName}:${ranked.mediaStoreId}"]
                ?: return@mapNotNull null
            current.takeIf { item ->
                item.contentUri == ranked.contentUri &&
                    item.modifiedEpochSeconds == ranked.modifiedEpochSeconds &&
                    item.sizeBytes == ranked.sizeBytes
            }
        }
    }

    private const val STRONGEST_RESULT_COUNT = 1
    private const val MAX_EXPANDED_RESULTS = 20
}
