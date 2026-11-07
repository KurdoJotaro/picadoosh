package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult

internal object CatalogPageAccumulator {
    fun append(
        current: MediaCatalogResult.Available,
        next: MediaCatalogResult.Available,
    ): MediaCatalogResult.Available {
        val uniqueItems = LinkedHashMap<String, MediaCatalogItem>()
        (current.items + next.items).forEach { item ->
            uniqueItems.putIfAbsent(item.stableCatalogKey(), item)
        }
        return MediaCatalogResult.Available(
            items = uniqueItems.values.sortedWith(CATALOG_ORDER),
            nextPageToken = next.nextPageToken,
            windowLimit = next.windowLimit,
        )
    }

    private fun MediaCatalogItem.stableCatalogKey(): String =
        "$volumeName|$kind|$mediaStoreId|$contentUri"

    private val CATALOG_ORDER = compareByDescending<MediaCatalogItem> {
        it.modifiedEpochSeconds
    }.thenByDescending {
        it.mediaStoreId
    }.thenBy {
        it.volumeName
    }.thenBy {
        it.kind.ordinal
    }
}
