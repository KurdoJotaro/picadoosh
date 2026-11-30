package io.github.kurdojotaro.picadoosh.core.storage

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogCountResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPagePosition
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogStreamKey
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogVolumeRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMediaCatalog

class AndroidReadOnlyMediaCatalog(
    private val context: Context,
    private val contentResolver: ContentResolver,
) : ReadOnlyMediaCatalog {
    private val delegate = ReadOnlyMediaCatalogService(
        AndroidMediaStoreQuerySource(context.applicationContext, contentResolver),
    )

    override fun countVisibleMedia(
        permission: MediaPermissionSnapshot,
        filter: MediaCatalogFilter,
    ): MediaCatalogCountResult = delegate.countVisibleMedia(permission, filter)

    override fun readVisibleMedia(
        permission: MediaPermissionSnapshot,
        limit: Int,
        after: MediaCatalogPageToken?,
        sort: MediaCatalogSort,
        filter: MediaCatalogFilter,
    ): MediaCatalogResult = delegate.readVisibleMedia(permission, limit, after, sort, filter)

    override fun checkReadability(item: MediaCatalogItem): MediaUriReadability =
        delegate.checkReadability(item)

    /** Verify the exact snapshot without relying on any loaded Gallery or category window. */
    fun isCurrentReadableImage(item: MediaCatalogItem): Boolean {
        if (item.kind != MediaKind.IMAGE) return false
        return try {
            if (item.volumeName !in MediaStore.getExternalVolumeNames(context)) return false
            val uri = ContentUris.withAppendedId(
                MediaStore.Images.Media.getContentUri(item.volumeName),
                item.mediaStoreId,
            )
            if (uri.toString() != item.contentUri) return false
            val matches = contentResolver.query(
                uri,
                arrayOf(
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.VOLUME_NAME,
                    MediaStore.MediaColumns.DATE_MODIFIED,
                    MediaStore.MediaColumns.SIZE,
                ),
                Bundle.EMPTY,
                null,
            )?.use { cursor ->
                cursor.moveToFirst() && !cursor.isNull(0) && !cursor.isNull(1) &&
                    !cursor.isNull(2) && !cursor.isNull(3) &&
                    cursor.getLong(0) == item.mediaStoreId &&
                    cursor.getString(1) == item.volumeName &&
                    cursor.getLong(2) == item.modifiedEpochSeconds &&
                    cursor.getLong(3) == item.sizeBytes &&
                    !cursor.moveToNext()
            } == true
            matches && checkReadability(item) == MediaUriReadability.READABLE
        } catch (_: RuntimeException) {
            false
        }
    }
}

private class AndroidMediaStoreQuerySource(
    private val context: Context,
    private val contentResolver: ContentResolver,
) : MediaStoreQuerySource {
    override fun volumeRevisions(): List<MediaCatalogVolumeRevision> =
        MediaStore.getExternalVolumeNames(context)
            .sorted()
            .map { volumeName ->
                MediaCatalogVolumeRevision(
                    volumeName = volumeName,
                    version = MediaStore.getVersion(context, volumeName),
                    generation = MediaStore.getGeneration(context, volumeName),
                )
            }

    override fun query(
        stream: MediaCatalogStreamKey,
        after: MediaCatalogPagePosition?,
        limit: Int,
        sort: MediaCatalogSort,
    ): List<MediaCatalogItem> {
        val collection = collectionUri(stream.kind, stream.volumeName)
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.VOLUME_NAME,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.RELATIVE_PATH,
        )
        val queryArgs = Bundle().apply {
            putString(
                ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                MediaStoreCatalogQuerySpec.sortOrder(sort),
            )
            putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
            if (after != null) {
                putString(
                    ContentResolver.QUERY_ARG_SQL_SELECTION,
                    MediaStoreCatalogQuerySpec.afterSelection(sort),
                )
                putStringArray(
                    ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                    MediaStoreCatalogQuerySpec.afterSelectionArgs(after),
                )
            }
        }

        val cursor = checkNotNull(
            contentResolver.query(collection, projection, queryArgs, null),
        ) { "MediaStore query returned no cursor" }
        return cursor.use { it.readItems(stream, after, limit, sort) }
    }

    override fun count(stream: MediaCatalogStreamKey): Int {
        val cursor = checkNotNull(
            contentResolver.query(
                collectionUri(stream.kind, stream.volumeName),
                arrayOf(MediaStore.MediaColumns._ID),
                Bundle.EMPTY,
                null,
            ),
        ) { "MediaStore count query returned no cursor" }
        return cursor.use(Cursor::getCount)
    }

    override fun canOpen(contentUri: String): Boolean {
        val uri = Uri.parse(contentUri)
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            return false
        }
        return contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
    }

    private fun Cursor.readItems(
        stream: MediaCatalogStreamKey,
        after: MediaCatalogPagePosition?,
        limit: Int,
        sort: MediaCatalogSort,
    ): List<MediaCatalogItem> {
        val idColumn = getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
        val volumeColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.VOLUME_NAME)
        val nameColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
        val mimeColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
        val sizeColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
        val modifiedColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
        val relativePathColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)

        return buildList {
            while (size < limit && moveToNext()) {
                val id = getLong(idColumn)
                val volumeName = getString(volumeColumn) ?: stream.volumeName
                val modified = getLong(modifiedColumn)
                if (volumeName != stream.volumeName || !isStrictlyAfter(modified, id, after, sort)) {
                    continue
                }
                val itemUri = ContentUris.withAppendedId(
                    collectionUri(stream.kind, volumeName),
                    id,
                )
                add(
                    MediaCatalogItem(
                        mediaStoreId = id,
                        volumeName = volumeName,
                        contentUri = itemUri.toString(),
                        kind = stream.kind,
                        displayName = getString(nameColumn) ?: "isimsiz",
                        mimeType = getString(mimeColumn),
                        sizeBytes = getLong(sizeColumn),
                        modifiedEpochSeconds = modified,
                        relativePath = getString(relativePathColumn),
                    ),
                )
            }
        }
    }

    private fun collectionUri(kind: MediaKind, volumeName: String): Uri = when (kind) {
        MediaKind.IMAGE -> MediaStore.Images.Media.getContentUri(volumeName)
        MediaKind.VIDEO -> MediaStore.Video.Media.getContentUri(volumeName)
    }

    private fun isStrictlyAfter(
        modified: Long,
        id: Long,
        after: MediaCatalogPagePosition?,
        sort: MediaCatalogSort,
    ): Boolean = after == null || when (sort) {
        MediaCatalogSort.NEWEST_FIRST -> modified < after.modifiedEpochSeconds ||
            (modified == after.modifiedEpochSeconds && id < after.mediaStoreId)
        MediaCatalogSort.OLDEST_FIRST -> modified > after.modifiedEpochSeconds ||
            (modified == after.modifiedEpochSeconds && id > after.mediaStoreId)
    }
}
