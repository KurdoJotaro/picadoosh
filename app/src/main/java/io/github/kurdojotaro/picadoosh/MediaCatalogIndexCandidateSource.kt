package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMediaCatalog

internal sealed interface IndexCandidateInventoryResult {
    data class Complete(val items: List<MediaCatalogItem>) : IndexCandidateInventoryResult
    data object PermissionChanged : IndexCandidateInventoryResult
    data object RefreshRequired : IndexCandidateInventoryResult
    data object QueryFailed : IndexCandidateInventoryResult
    data object CapacityExceeded : IndexCandidateInventoryResult
    data object Cancelled : IndexCandidateInventoryResult
}

/** Enumerates image metadata independently from the Gallery's bounded UI window. */
internal class MediaCatalogIndexCandidateSource(
    private val catalog: ReadOnlyMediaCatalog,
    private val currentPermission: () -> MediaPermissionSnapshot,
    private val pageSize: Int = 200,
    private val maxCandidates: Int = 10_000,
) {
    fun enumerate(
        permissionAtStart: MediaPermissionSnapshot,
        isCancelled: () -> Boolean = { false },
    ): IndexCandidateInventoryResult {
        if (!permissionAtStart.fullImageAccess && !permissionAtStart.selectedVisualAccess) {
            return IndexCandidateInventoryResult.PermissionChanged
        }
        val unique = LinkedHashMap<String, MediaCatalogItem>()
        var token: io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken? = null
        do {
            if (isCancelled()) return IndexCandidateInventoryResult.Cancelled
            if (currentPermission() != permissionAtStart) {
                return IndexCandidateInventoryResult.PermissionChanged
            }
            when (
                val page = catalog.readVisibleMedia(
                    permission = permissionAtStart,
                    limit = pageSize,
                    after = token,
                    sort = MediaCatalogSort.NEWEST_FIRST,
                    filter = MediaCatalogFilter.IMAGES,
                )
            ) {
                is MediaCatalogResult.Available -> {
                    page.items.asSequence()
                        .filter { it.kind == MediaKind.IMAGE }
                        .forEach { item ->
                            unique.putIfAbsent("${item.volumeName}:${item.mediaStoreId}", item)
                        }
                    if (unique.size > maxCandidates) {
                        return IndexCandidateInventoryResult.CapacityExceeded
                    }
                    token = page.nextPageToken
                }
                MediaCatalogResult.PermissionRequired,
                MediaCatalogResult.AccessRevokedOrMissing,
                -> return IndexCandidateInventoryResult.PermissionChanged
                MediaCatalogResult.RefreshRequired ->
                    return IndexCandidateInventoryResult.RefreshRequired
                MediaCatalogResult.QueryFailed -> return IndexCandidateInventoryResult.QueryFailed
            }
        } while (token != null)
        return IndexCandidateInventoryResult.Complete(unique.values.toList())
    }
}
