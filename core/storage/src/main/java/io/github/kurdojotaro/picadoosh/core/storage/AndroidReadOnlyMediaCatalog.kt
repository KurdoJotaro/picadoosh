package io.github.kurdojotaro.picadoosh.core.storage

import android.content.ContentResolver
import android.content.ContentUris
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMediaCatalog

class AndroidReadOnlyMediaCatalog(
    contentResolver: ContentResolver,
) : ReadOnlyMediaCatalog {
    private val delegate = ReadOnlyMediaCatalogService(
        AndroidMediaStoreQuerySource(contentResolver),
    )

    override fun readVisibleMedia(
        permission: MediaPermissionSnapshot,
        limit: Int,
    ): MediaCatalogResult = delegate.readVisibleMedia(permission, limit)

    override fun checkReadability(item: MediaCatalogItem): MediaUriReadability =
        delegate.checkReadability(item)
}

private class AndroidMediaStoreQuerySource(
    private val contentResolver: ContentResolver,
) : MediaStoreQuerySource {
    override fun query(kind: MediaKind, limit: Int): List<MediaCatalogItem> {
        val collection = collectionUri(kind, MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.VOLUME_NAME,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
        )
        val queryArgs = Bundle().apply {
            putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                arrayOf(MediaStore.MediaColumns.DATE_MODIFIED),
            )
            putInt(
                ContentResolver.QUERY_ARG_SORT_DIRECTION,
                ContentResolver.QUERY_SORT_DIRECTION_DESCENDING,
            )
            putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
        }

        val cursor = checkNotNull(
            contentResolver.query(collection, projection, queryArgs, null),
        ) { "MediaStore query returned no cursor" }
        return cursor.use { it.readItems(kind) }
    }

    override fun canOpen(contentUri: String): Boolean {
        val uri = Uri.parse(contentUri)
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            return false
        }
        return contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
    }

    private fun Cursor.readItems(kind: MediaKind): List<MediaCatalogItem> {
        val idColumn = getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
        val volumeColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.VOLUME_NAME)
        val nameColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
        val mimeColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
        val sizeColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
        val modifiedColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)

        return buildList {
            while (moveToNext()) {
                val id = getLong(idColumn)
                val volumeName = getString(volumeColumn) ?: MediaStore.VOLUME_EXTERNAL_PRIMARY
                val itemUri = ContentUris.withAppendedId(collectionUri(kind, volumeName), id)
                add(
                    MediaCatalogItem(
                        mediaStoreId = id,
                        volumeName = volumeName,
                        contentUri = itemUri.toString(),
                        kind = kind,
                        displayName = getString(nameColumn) ?: "isimsiz",
                        mimeType = getString(mimeColumn),
                        sizeBytes = getLong(sizeColumn),
                        modifiedEpochSeconds = getLong(modifiedColumn),
                    ),
                )
            }
        }
    }

    private fun collectionUri(kind: MediaKind, volumeName: String): Uri = when (kind) {
        MediaKind.IMAGE -> MediaStore.Images.Media.getContentUri(volumeName)
        MediaKind.VIDEO -> MediaStore.Video.Media.getContentUri(volumeName)
    }
}
