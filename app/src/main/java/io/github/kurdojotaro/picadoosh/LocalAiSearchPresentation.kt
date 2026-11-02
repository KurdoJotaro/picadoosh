package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.feature.ai.SearchHit

object LocalAiSearchPresentation {
    fun resolveCurrentImages(
        hits: List<SearchHit>,
        currentCatalog: List<MediaCatalogItem>,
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
        }
    }
}
