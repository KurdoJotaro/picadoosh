package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot

enum class GalleryFilter {
    ALL,
    IMAGES,
    VIDEOS,
}

enum class GallerySort {
    NEWEST_FIRST,
    OLDEST_FIRST,
}

object GalleryPresentation {
    fun visibleItems(
        items: List<MediaCatalogItem>,
        filter: GalleryFilter,
        sort: GallerySort,
    ): List<MediaCatalogItem> {
        val filtered = when (filter) {
            GalleryFilter.ALL -> items
            GalleryFilter.IMAGES -> items.filter { it.kind == MediaKind.IMAGE }
            GalleryFilter.VIDEOS -> items.filter { it.kind == MediaKind.VIDEO }
        }
        val ordering = compareBy<MediaCatalogItem> { it.modifiedEpochSeconds }
            .thenBy { it.mediaStoreId }
        return when (sort) {
            GallerySort.NEWEST_FIRST -> filtered.sortedWith(ordering.reversed())
            GallerySort.OLDEST_FIRST -> filtered.sortedWith(ordering)
        }
    }

    fun retainSelection(
        selected: MediaCatalogItem?,
        permission: MediaPermissionSnapshot,
        catalogResult: MediaCatalogResult?,
    ): MediaCatalogItem? {
        selected ?: return null
        if (!permission.canReadVisualMedia) return null
        val available = catalogResult as? MediaCatalogResult.Available ?: return null
        return available.items.firstOrNull { candidate ->
            candidate.volumeName == selected.volumeName &&
                candidate.mediaStoreId == selected.mediaStoreId &&
                candidate.contentUri == selected.contentUri &&
                candidate.kind == selected.kind
        }
    }
}
