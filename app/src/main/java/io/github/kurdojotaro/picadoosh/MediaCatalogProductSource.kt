package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogCountResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogVolumeRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMediaCatalog
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryStore

internal sealed interface ProductCatalogInventoryResult {
    data class Complete(
        val allItems: List<MediaCatalogItem>,
        val matchingItems: List<MediaCatalogItem>,
        val sources: List<SourceFolderOption>,
        val revisions: List<MediaCatalogVolumeRevision>,
    ) : ProductCatalogInventoryResult
    data object PermissionChanged : ProductCatalogInventoryResult
    data object RefreshRequired : ProductCatalogInventoryResult
    data object QueryFailed : ProductCatalogInventoryResult
    data object CapacityExceeded : ProductCatalogInventoryResult
    data object CategoryStoreFailed : ProductCatalogInventoryResult
    data object Cancelled : ProductCatalogInventoryResult
}

/** Complete metadata-only scan. Bitmap decoding remains lazy in the existing thumbnail loader. */
internal class MediaCatalogProductSource(
    private val catalog: ReadOnlyMediaCatalog,
    private val categoryStore: UserCategoryStore,
    private val currentPermission: () -> MediaPermissionSnapshot,
    private val pageSize: Int = 200,
    private val maxItems: Int = 50_000,
    private val nowEpochSeconds: () -> Long = { System.currentTimeMillis() / 1_000L },
) {
    fun enumerate(
        permissionAtStart: MediaPermissionSnapshot,
        criteria: GalleryFilterCriteria,
        isCancelled: () -> Boolean = { false },
    ): ProductCatalogInventoryResult {
        if (!permissionAtStart.canReadVisualMedia) return ProductCatalogInventoryResult.PermissionChanged
        val start = catalog.countVisibleMedia(permissionAtStart, MediaCatalogFilter.ALL)
        val count = (start as? MediaCatalogCountResult.Available)
            ?: return start.toProductFailure()
        if (count.totalCount > maxItems) return ProductCatalogInventoryResult.CapacityExceeded
        val unique = LinkedHashMap<String, MediaCatalogItem>(count.totalCount)
        var token: io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken? = null
        do {
            if (isCancelled()) return ProductCatalogInventoryResult.Cancelled
            if (currentPermission() != permissionAtStart) return ProductCatalogInventoryResult.PermissionChanged
            when (val page = catalog.readVisibleMedia(
                permissionAtStart,
                pageSize,
                token,
                MediaCatalogSort.NEWEST_FIRST,
                MediaCatalogFilter.ALL,
            )) {
                is MediaCatalogResult.Available -> {
                    page.items.forEach { unique.putIfAbsent(it.catalogStableKey(), it) }
                    token = page.nextPageToken
                }
                MediaCatalogResult.PermissionRequired,
                MediaCatalogResult.AccessRevokedOrMissing,
                -> return ProductCatalogInventoryResult.PermissionChanged
                MediaCatalogResult.RefreshRequired -> return ProductCatalogInventoryResult.RefreshRequired
                MediaCatalogResult.QueryFailed -> return ProductCatalogInventoryResult.QueryFailed
            }
        } while (token != null)
        if (isCancelled()) return ProductCatalogInventoryResult.Cancelled
        val end = catalog.countVisibleMedia(permissionAtStart, MediaCatalogFilter.ALL)
        if (currentPermission() != permissionAtStart) return ProductCatalogInventoryResult.PermissionChanged
        if (end != start || unique.size != count.totalCount) return ProductCatalogInventoryResult.RefreshRequired
        val snapshot = if (criteria.categoryIds.isEmpty()) {
            UserCategorySnapshot(emptyList(), emptyList())
        } else {
            when (val read = categoryStore.readAll()) {
                is UserCategoryReadResult.Success -> read.snapshot
                UserCategoryReadResult.Corrupt,
                UserCategoryReadResult.Failure,
                -> return ProductCatalogInventoryResult.CategoryStoreFailed
            }
        }
        val all = unique.values.toList()
        return ProductCatalogInventoryResult.Complete(
            allItems = all,
            matchingItems = ProductFilterEngine.filter(all, criteria, snapshot, nowEpochSeconds()),
            sources = ProductFilterEngine.sourceOptions(all),
            revisions = count.volumeRevisions,
        )
    }
}

private fun MediaCatalogCountResult.toProductFailure(): ProductCatalogInventoryResult = when (this) {
    is MediaCatalogCountResult.Available -> error("Available count is not a failure")
    MediaCatalogCountResult.PermissionRequired,
    MediaCatalogCountResult.AccessRevokedOrMissing,
    -> ProductCatalogInventoryResult.PermissionChanged
    MediaCatalogCountResult.RefreshRequired -> ProductCatalogInventoryResult.RefreshRequired
    MediaCatalogCountResult.QueryFailed -> ProductCatalogInventoryResult.QueryFailed
}

internal data class FilteredCatalogSnapshot(
    val items: List<MediaCatalogItem>,
    val revisions: List<MediaCatalogVolumeRevision>,
    val sort: MediaCatalogSort,
    val filter: MediaCatalogFilter,
    val loadedStart: Int = 0,
    val loadedEndExclusive: Int = minOf(200, items.size),
) {
    fun next(pageSize: Int) = copy(loadedEndExclusive = minOf(items.size, loadedEndExclusive + pageSize))
    fun previous(pageSize: Int) = copy(loadedStart = maxOf(0, loadedStart - pageSize))
    fun start(pageSize: Int) = copy(loadedStart = 0, loadedEndExclusive = minOf(items.size, pageSize))
    fun end(pageSize: Int) = copy(
        loadedStart = maxOf(0, items.size - pageSize),
        loadedEndExclusive = items.size,
    )

    fun asResult(pageSize: Int): MediaCatalogResult.Available {
        val marker = io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken(
            streamPositions = emptyList(),
            volumeRevisions = revisions,
            sort = sort,
            filter = filter,
        )
        return MediaCatalogResult.Available(
            items = items.subList(loadedStart, loadedEndExclusive),
            nextPageToken = marker.takeIf { loadedEndExclusive < items.size },
            previousPageToken = marker.takeIf { loadedStart > 0 },
            windowLimit = pageSize,
            totalCount = items.size,
            loadedStartIndex = loadedStart,
            volumeRevisions = revisions,
        )
    }
}
