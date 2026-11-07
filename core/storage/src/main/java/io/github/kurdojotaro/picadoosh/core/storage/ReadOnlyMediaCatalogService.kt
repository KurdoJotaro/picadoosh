package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPagePosition
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogStreamKey
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogStreamPosition
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogVolumeRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMediaCatalog
import java.io.FileNotFoundException

internal interface MediaStoreQuerySource {
    fun volumeRevisions(): List<MediaCatalogVolumeRevision>

    fun query(
        stream: MediaCatalogStreamKey,
        after: MediaCatalogPagePosition?,
        limit: Int,
    ): List<MediaCatalogItem>

    fun canOpen(contentUri: String): Boolean
}

internal class ReadOnlyMediaCatalogService(
    private val source: MediaStoreQuerySource,
) : ReadOnlyMediaCatalog {
    override fun readVisibleMedia(
        permission: MediaPermissionSnapshot,
        limit: Int,
        after: MediaCatalogPageToken?,
    ): MediaCatalogResult {
        if (!permission.canReadVisualMedia) {
            return MediaCatalogResult.PermissionRequired
        }
        if (limit <= 0) {
            return MediaCatalogResult.QueryFailed
        }

        return try {
            val volumeRevisions = source.volumeRevisions()
                .sortedBy(MediaCatalogVolumeRevision::volumeName)
            if (after != null && after.volumeRevisions != volumeRevisions) {
                return MediaCatalogResult.RefreshRequired
            }
            val kinds = buildList {
                if (permission.fullImageAccess || permission.selectedVisualAccess) {
                    add(MediaKind.IMAGE)
                }
                if (permission.fullVideoAccess || permission.selectedVisualAccess) {
                    add(MediaKind.VIDEO)
                }
            }
            val probeLimit = if (limit == Int.MAX_VALUE) limit else limit + 1
            val streams = volumeRevisions.flatMap { revision ->
                kinds.map { kind -> MediaCatalogStreamKey(revision.volumeName, kind) }
            }
            val probedItems = streams.flatMap { stream ->
                val position = after?.positionFor(stream)
                source.query(stream, position, probeLimit)
                    .asSequence()
                    .filter { item -> item.streamKey() == stream }
                    .filter { item -> position == null || item.isStrictlyAfter(position) }
                    .take(probeLimit)
                    .toList()
            }.distinctBy(MediaCatalogItem::stableKey)
                .sortedWith(MEDIA_ORDER)
            val revisionsAfterQuery = source.volumeRevisions()
                .sortedBy(MediaCatalogVolumeRevision::volumeName)
            if (revisionsAfterQuery != volumeRevisions) {
                return MediaCatalogResult.RefreshRequired
            }
            val pageItems = probedItems.take(limit)
            val nextPageToken = if (probedItems.size > limit) {
                val positions = after?.streamPositions.orEmpty()
                    .associateByTo(linkedMapOf(), MediaCatalogStreamPosition::stream)
                pageItems.groupBy(MediaCatalogItem::streamKey).forEach { (stream, items) ->
                    val last = items.last()
                    positions[stream] = MediaCatalogStreamPosition(
                        stream = stream,
                        position = MediaCatalogPagePosition(
                            modifiedEpochSeconds = last.modifiedEpochSeconds,
                            mediaStoreId = last.mediaStoreId,
                        ),
                    )
                }
                MediaCatalogPageToken(
                    streamPositions = positions.values.sortedWith(
                        compareBy<MediaCatalogStreamPosition> { it.stream.volumeName }
                            .thenBy { it.stream.kind.ordinal },
                    ),
                    volumeRevisions = volumeRevisions,
                )
            } else {
                null
            }

            MediaCatalogResult.Available(
                items = pageItems,
                nextPageToken = nextPageToken,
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

    private companion object {
        val MEDIA_ORDER = compareByDescending<MediaCatalogItem> { it.modifiedEpochSeconds }
            .thenByDescending { it.mediaStoreId }
            .thenBy(MediaCatalogItem::volumeName)
            .thenBy { it.kind.ordinal }
    }
}

private fun MediaCatalogItem.streamKey() = MediaCatalogStreamKey(volumeName, kind)

private fun MediaCatalogItem.stableKey(): String = "$volumeName|${kind.name}|$mediaStoreId|$contentUri"

private fun MediaCatalogItem.isStrictlyAfter(position: MediaCatalogPagePosition): Boolean =
    modifiedEpochSeconds < position.modifiedEpochSeconds ||
        (modifiedEpochSeconds == position.modifiedEpochSeconds && mediaStoreId < position.mediaStoreId)
