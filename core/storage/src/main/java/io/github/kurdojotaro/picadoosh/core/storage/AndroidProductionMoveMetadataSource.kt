package io.github.kurdojotaro.picadoosh.core.storage

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.provider.MediaStore
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MoveMediaReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetQuery
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveVolumeReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMoveMetadataSource

/**
 * Production target check for the shared ST-01 A physical directory. A single Images or Video
 * collection cannot establish that a filename is free. The Files comparison is a further guard,
 * not a guarantee that an OEM exposes every filesystem entry to a scoped-storage app.
 */
class AndroidProductionMoveMetadataSource internal constructor(
    private val source: ReadOnlyMoveMetadataSource,
    private val queryFiles: (MoveTargetQuery) -> Cursor?,
) : ReadOnlyMoveMetadataSource {
    constructor(context: Context, resolver: ContentResolver = context.contentResolver) : this(
        AndroidReadOnlyMoveMetadataSource(context, resolver),
        { query ->
            resolver.query(
                MediaStore.Files.getContentUri(query.target.volumeName),
                arrayOf(MediaStore.Files.FileColumns._ID),
                "${MediaStore.MediaColumns.RELATIVE_PATH} = ? COLLATE NOCASE AND " +
                    "${MediaStore.MediaColumns.DISPLAY_NAME} = ? COLLATE NOCASE",
                arrayOf(query.target.relativePath, query.target.displayName),
                null,
            )
        },
    )

    override fun readVolume(volumeName: String): MoveVolumeReadResult = source.readVolume(volumeName)

    override fun readItem(contentUri: String): MoveMediaReadResult = source.readItem(contentUri)

    override fun readTarget(query: MoveTargetQuery): MoveTargetReadResult {
        val permission = query.permission
        if (!permission.fullImageAccess || !permission.fullVideoAccess) {
            return MoveTargetReadResult.Available(emptyList(), MoveQueryVisibility.RESTRICTED)
        }
        val images = source.readTarget(query.copy(mediaKind = MediaKind.IMAGE))
        val videos = source.readTarget(query.copy(mediaKind = MediaKind.VIDEO))
        if (images is MoveTargetReadResult.AccessDenied || videos is MoveTargetReadResult.AccessDenied) {
            return MoveTargetReadResult.AccessDenied
        }
        if (images !is MoveTargetReadResult.Available || videos !is MoveTargetReadResult.Available) {
            return MoveTargetReadResult.Error
        }
        if (images.visibility != MoveQueryVisibility.COMPLETE ||
            videos.visibility != MoveQueryVisibility.COMPLETE
        ) {
            return MoveTargetReadResult.Available(emptyList(), MoveQueryVisibility.UNKNOWN)
        }
        val items = images.items + videos.items
        val mediaIds = items.map { it.mediaStoreId }.toSet()
        if (items.size != mediaIds.size) return MoveTargetReadResult.Error

        return try {
            val cursor = queryFiles(query) ?: return MoveTargetReadResult.Error
            val fileIds = mutableSetOf<Long>()
            cursor.use {
                val idColumn = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                while (it.moveToNext()) {
                    val id = it.getLong(idColumn)
                    if (id <= 0 || id !in mediaIds || !fileIds.add(id)) {
                        return MoveTargetReadResult.Error
                    }
                }
            }
            if (fileIds != mediaIds) MoveTargetReadResult.Error
            else MoveTargetReadResult.Available(items, MoveQueryVisibility.COMPLETE)
        } catch (_: SecurityException) {
            MoveTargetReadResult.AccessDenied
        } catch (_: RuntimeException) {
            MoveTargetReadResult.Error
        }
    }
}
