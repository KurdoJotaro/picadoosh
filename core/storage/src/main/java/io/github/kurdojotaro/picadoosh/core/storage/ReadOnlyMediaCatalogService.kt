package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMediaCatalog
import java.io.FileNotFoundException

internal interface MediaStoreQuerySource {
    fun query(kind: MediaKind, limit: Int): List<MediaCatalogItem>

    fun canOpen(contentUri: String): Boolean
}

internal class ReadOnlyMediaCatalogService(
    private val source: MediaStoreQuerySource,
) : ReadOnlyMediaCatalog {
    override fun readVisibleMedia(
        permission: MediaPermissionSnapshot,
        limit: Int,
    ): MediaCatalogResult {
        if (!permission.canReadVisualMedia) {
            return MediaCatalogResult.PermissionRequired
        }
        if (limit <= 0) {
            return MediaCatalogResult.QueryFailed
        }

        return try {
            val probeLimit = if (limit == Int.MAX_VALUE) limit else limit + 1
            val probedItems = buildList {
                if (permission.fullImageAccess || permission.selectedVisualAccess) {
                    addAll(source.query(MediaKind.IMAGE, probeLimit))
                }
                if (permission.fullVideoAccess || permission.selectedVisualAccess) {
                    addAll(source.query(MediaKind.VIDEO, probeLimit))
                }
            }.sortedWith(
                compareByDescending<MediaCatalogItem> { it.modifiedEpochSeconds }
                    .thenByDescending { it.mediaStoreId },
            )

            MediaCatalogResult.Available(
                items = probedItems.take(limit),
                isTruncated = probedItems.size > limit,
                windowLimit = limit,
            )
        } catch (_: SecurityException) {
            MediaCatalogResult.AccessRevokedOrMissing
        } catch (_: RuntimeException) {
            MediaCatalogResult.QueryFailed
        }
    }

    override fun checkReadability(item: MediaCatalogItem): MediaUriReadability = try {
        if (source.canOpen(item.contentUri)) {
            MediaUriReadability.READABLE
        } else {
            MediaUriReadability.ACCESS_REVOKED_OR_MISSING
        }
    } catch (_: SecurityException) {
        MediaUriReadability.ACCESS_REVOKED_OR_MISSING
    } catch (_: FileNotFoundException) {
        MediaUriReadability.ACCESS_REVOKED_OR_MISSING
    }
}
