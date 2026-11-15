package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogCountResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogVolumeRevision

/**
 * Monotonic metadata collection for one MediaStore revision, sort and filter snapshot.
 *
 * Unlike the old three-page sliding window, appending or prepending never removes an already
 * published media identity. Compose therefore sees a stable collection while bitmap loading stays
 * lazy and bounded in [MediaThumbnailLoader].
 */
internal class CatalogCollection private constructor(
    val items: List<MediaCatalogItem>,
    val totalCount: Int,
    val loadedStartIndex: Int,
    val sort: MediaCatalogSort,
    val filter: MediaCatalogFilter,
    val volumeRevisions: List<MediaCatalogVolumeRevision>,
    val previousPageToken: MediaCatalogPageToken?,
    val nextPageToken: MediaCatalogPageToken?,
) {
    init {
        require(totalCount >= 0)
        require(loadedStartIndex >= 0)
        require(loadedStartIndex + items.size <= totalCount)
        require(items.distinctBy(MediaCatalogItem::catalogStableKey).size == items.size) {
            "Catalog collection contains duplicate media identities"
        }
    }

    val loadedEndExclusive: Int
        get() = loadedStartIndex + items.size

    val isComplete: Boolean
        get() = loadedStartIndex == 0 &&
            loadedEndExclusive == totalCount &&
            previousPageToken == null &&
            nextPageToken == null

    fun globalIndexOf(item: MediaCatalogItem): Int? {
        val localIndex = items.indexOfFirst { it.catalogStableKey() == item.catalogStableKey() }
        return localIndex.takeIf { it >= 0 }?.let(loadedStartIndex::plus)
    }

    fun append(
        requestedWith: MediaCatalogPageToken,
        result: MediaCatalogResult.Available,
    ): CatalogCollection {
        require(requestedWith == nextPageToken) { "Append cursor is no longer current" }
        require(requestedWith.sort == sort && requestedWith.filter == filter)
        require(result.volumeRevisions == volumeRevisions)
        requireNotNull(result.previousPageToken) {
            "A non-initial catalog page must include its reverse cursor"
        }
        val merged = mergeUnique(items, result.items)
        require(loadedStartIndex + merged.size <= totalCount) {
            "Appended catalog page exceeds the stable total"
        }
        return CatalogCollection(
            items = merged,
            totalCount = totalCount,
            loadedStartIndex = loadedStartIndex,
            sort = sort,
            filter = filter,
            volumeRevisions = volumeRevisions,
            previousPageToken = previousPageToken,
            nextPageToken = result.nextPageToken,
        )
    }

    fun prepend(
        requestedWith: MediaCatalogPageToken,
        result: MediaCatalogResult.Available,
    ): CatalogCollection {
        require(requestedWith == previousPageToken) { "Prepend cursor is no longer current" }
        require(requestedWith.sort == sort.opposite() && requestedWith.filter == filter)
        require(result.volumeRevisions == volumeRevisions)
        requireNotNull(result.previousPageToken) {
            "A reverse catalog page must include its forward cursor"
        }
        val prependedInDisplayOrder = result.items.asReversed()
        val existingKeys = items.asSequence().map(MediaCatalogItem::catalogStableKey).toHashSet()
        val uniquePrefix = prependedInDisplayOrder.filterNot { it.catalogStableKey() in existingKeys }
        val nextStart = loadedStartIndex - uniquePrefix.size
        require(nextStart >= 0) { "Prepended catalog page precedes the stable total" }
        return CatalogCollection(
            items = uniquePrefix + items,
            totalCount = totalCount,
            loadedStartIndex = nextStart,
            sort = sort,
            filter = filter,
            volumeRevisions = volumeRevisions,
            previousPageToken = result.nextPageToken,
            nextPageToken = nextPageToken,
        )
    }

    fun asResult(pageSize: Int): MediaCatalogResult.Available = MediaCatalogResult.Available(
        items = items,
        nextPageToken = nextPageToken,
        previousPageToken = previousPageToken,
        windowLimit = pageSize,
        totalCount = totalCount,
        loadedStartIndex = loadedStartIndex,
        volumeRevisions = volumeRevisions,
    )

    companion object {
        fun fromStart(
            result: MediaCatalogResult.Available,
            count: MediaCatalogCountResult.Available,
            sort: MediaCatalogSort,
            filter: MediaCatalogFilter,
        ): CatalogCollection {
            require(result.volumeRevisions == count.volumeRevisions)
            return CatalogCollection(
                items = result.items.distinctBy(MediaCatalogItem::catalogStableKey),
                totalCount = count.totalCount,
                loadedStartIndex = 0,
                sort = sort,
                filter = filter,
                volumeRevisions = count.volumeRevisions,
                previousPageToken = null,
                nextPageToken = result.nextPageToken,
            )
        }

        fun fromEnd(
            oppositeResult: MediaCatalogResult.Available,
            count: MediaCatalogCountResult.Available,
            sort: MediaCatalogSort,
            filter: MediaCatalogFilter,
        ): CatalogCollection {
            require(oppositeResult.volumeRevisions == count.volumeRevisions)
            val displayItems = oppositeResult.items.asReversed()
                .distinctBy(MediaCatalogItem::catalogStableKey)
            return CatalogCollection(
                items = displayItems,
                totalCount = count.totalCount,
                loadedStartIndex = count.totalCount - displayItems.size,
                sort = sort,
                filter = filter,
                volumeRevisions = count.volumeRevisions,
                previousPageToken = oppositeResult.nextPageToken,
                nextPageToken = null,
            )
        }

        private fun mergeUnique(
            existing: List<MediaCatalogItem>,
            appended: List<MediaCatalogItem>,
        ): List<MediaCatalogItem> {
            val known = existing.asSequence().map(MediaCatalogItem::catalogStableKey).toHashSet()
            return existing + appended.filter { known.add(it.catalogStableKey()) }
        }
    }
}
