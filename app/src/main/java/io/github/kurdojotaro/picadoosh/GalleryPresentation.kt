package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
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

enum class GalleryEmptyState {
    NONE,
    CATALOG_EMPTY,
    FILTER_EMPTY,
}

object GalleryPresentation {
    fun catalogJumpTargetIndex(
        jump: CatalogJump,
        sequence: Long,
        appliedSequence: Long,
        itemCount: Int,
        semanticMode: Boolean,
        hasPreviousPage: Boolean = false,
    ): Int? {
        if (semanticMode || sequence <= 0L || sequence == appliedSequence || itemCount <= 0) {
            return null
        }
        val firstMediaIndex = if (hasPreviousPage) 1 else 0
        return when (jump) {
            CatalogJump.START -> firstMediaIndex
            CatalogJump.END -> firstMediaIndex + itemCount - 1
            CatalogJump.NONE -> null
        }
    }

    fun globalPositionByStableKey(
        items: List<MediaCatalogItem>,
        loadedStartIndex: Int,
    ): Map<String, Int> {
        require(loadedStartIndex >= 0)
        return items.mapIndexed { localIndex, item ->
            item.catalogStableKey() to loadedStartIndex + localIndex
        }.toMap()
    }

    fun visibleGlobalRange(
        visibleKeys: Iterable<Any>,
        globalPositionByStableKey: Map<String, Int>,
    ): IntRange? {
        val positions = visibleKeys.mapNotNull { key ->
            (key as? String)?.let(globalPositionByStableKey::get)
        }
        return if (positions.isEmpty()) null else positions.min() + 1..positions.max() + 1
    }

    fun emptyState(
        items: List<MediaCatalogItem>,
        hasPreviousPage: Boolean,
        hasNextPage: Boolean,
        filter: MediaCatalogFilter,
    ): GalleryEmptyState {
        if (items.isNotEmpty() || hasPreviousPage || hasNextPage) return GalleryEmptyState.NONE
        return if (filter == MediaCatalogFilter.ALL) {
            GalleryEmptyState.CATALOG_EMPTY
        } else {
            GalleryEmptyState.FILTER_EMPTY
        }
    }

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

internal fun MediaCatalogItem.catalogStableKey(): String =
    "$volumeName|${kind.name}|$mediaStoreId|$contentUri"
