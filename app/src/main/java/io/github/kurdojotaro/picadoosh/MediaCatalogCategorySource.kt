package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogCountResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMediaCatalog

internal sealed interface CategoryCatalogInventoryResult {
    data class Complete(val items: List<MediaCatalogItem>) : CategoryCatalogInventoryResult
    data object PermissionChanged : CategoryCatalogInventoryResult
    data object RefreshRequired : CategoryCatalogInventoryResult
    data object QueryFailed : CategoryCatalogInventoryResult
    data object CapacityExceeded : CategoryCatalogInventoryResult
    data object Cancelled : CategoryCatalogInventoryResult
}

/**
 * Builds one complete, revision-checked category metadata snapshot independently from Gallery UI
 * sorting, filtering and loaded pages. Metadata is bounded to the approved 12k product target;
 * thumbnails remain lazy and are not decoded here.
 */
internal class MediaCatalogCategorySource(
    private val catalog: ReadOnlyMediaCatalog,
    private val currentPermission: () -> MediaPermissionSnapshot,
    private val pageSize: Int = 200,
    private val maxItems: Int = 50_000,
) {
    fun enumerate(
        permissionAtStart: MediaPermissionSnapshot,
        isCancelled: () -> Boolean = { false },
    ): CategoryCatalogInventoryResult {
        if (!permissionAtStart.canReadVisualMedia) {
            return CategoryCatalogInventoryResult.PermissionChanged
        }
        val countAtStart = when (
            val result = catalog.countVisibleMedia(permissionAtStart, MediaCatalogFilter.ALL)
        ) {
            is MediaCatalogCountResult.Available -> result
            MediaCatalogCountResult.PermissionRequired,
            MediaCatalogCountResult.AccessRevokedOrMissing,
            -> return CategoryCatalogInventoryResult.PermissionChanged
            MediaCatalogCountResult.RefreshRequired ->
                return CategoryCatalogInventoryResult.RefreshRequired
            MediaCatalogCountResult.QueryFailed -> return CategoryCatalogInventoryResult.QueryFailed
        }
        val count = countAtStart.totalCount
        if (count > maxItems) return CategoryCatalogInventoryResult.CapacityExceeded

        val unique = LinkedHashMap<String, MediaCatalogItem>(count.coerceAtMost(maxItems))
        var token: io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken? = null
        do {
            if (isCancelled()) return CategoryCatalogInventoryResult.Cancelled
            if (currentPermission() != permissionAtStart) {
                return CategoryCatalogInventoryResult.PermissionChanged
            }
            when (
                val page = catalog.readVisibleMedia(
                    permission = permissionAtStart,
                    limit = pageSize,
                    after = token,
                    sort = MediaCatalogSort.NEWEST_FIRST,
                    filter = MediaCatalogFilter.ALL,
                )
            ) {
                is MediaCatalogResult.Available -> {
                    page.items.forEach { item -> unique.putIfAbsent(item.catalogStableKey(), item) }
                    if (unique.size > maxItems) {
                        return CategoryCatalogInventoryResult.CapacityExceeded
                    }
                    token = page.nextPageToken
                }
                MediaCatalogResult.PermissionRequired,
                MediaCatalogResult.AccessRevokedOrMissing,
                -> return CategoryCatalogInventoryResult.PermissionChanged
                MediaCatalogResult.RefreshRequired ->
                    return CategoryCatalogInventoryResult.RefreshRequired
                MediaCatalogResult.QueryFailed -> return CategoryCatalogInventoryResult.QueryFailed
            }
        } while (token != null)

        if (currentPermission() != permissionAtStart) {
            return CategoryCatalogInventoryResult.PermissionChanged
        }
        val countAtEnd = when (
            val result = catalog.countVisibleMedia(permissionAtStart, MediaCatalogFilter.ALL)
        ) {
            is MediaCatalogCountResult.Available -> result
            MediaCatalogCountResult.PermissionRequired,
            MediaCatalogCountResult.AccessRevokedOrMissing,
            -> return CategoryCatalogInventoryResult.PermissionChanged
            MediaCatalogCountResult.RefreshRequired ->
                return CategoryCatalogInventoryResult.RefreshRequired
            MediaCatalogCountResult.QueryFailed -> return CategoryCatalogInventoryResult.QueryFailed
        }
        return if (unique.size == count && countAtEnd == countAtStart) {
            CategoryCatalogInventoryResult.Complete(unique.values.toList())
        } else {
            CategoryCatalogInventoryResult.RefreshRequired
        }
    }
}
