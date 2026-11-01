package io.github.kurdojotaro.picadoosh.core.storage

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaStoreVolumeSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveMediaReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetQuery
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveVolumeReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.ObservedMoveMedia
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMoveMetadataSource

/** Android adapter for read-only preflight/reconciliation metadata. It never opens media bytes. */
class AndroidReadOnlyMoveMetadataSource(
    context: Context,
    private val contentResolver: ContentResolver = context.contentResolver,
) : ReadOnlyMoveMetadataSource {
    private val applicationContext = context.applicationContext

    override fun readVolume(volumeName: String): MoveVolumeReadResult = try {
        if (volumeName !in MediaStore.getExternalVolumeNames(applicationContext)) {
            MoveVolumeReadResult.Unavailable
        } else {
            val version = MediaStore.getVersion(applicationContext, volumeName)
            if (version.isNullOrBlank()) {
                MoveVolumeReadResult.Unavailable
            } else {
                MoveVolumeReadResult.Available(
                    MediaStoreVolumeSnapshot(
                        volumeName = volumeName,
                        version = version,
                        generation = MediaStore.getGeneration(applicationContext, volumeName),
                    ),
                )
            }
        }
    } catch (_: SecurityException) {
        MoveVolumeReadResult.AccessDenied
    } catch (_: RuntimeException) {
        MoveVolumeReadResult.Error
    }

    override fun readItem(contentUri: String): MoveMediaReadResult {
        val uri = try {
            Uri.parse(contentUri)
        } catch (_: RuntimeException) {
            return MoveMediaReadResult.InvalidUri
        }
        if (uri.scheme != ContentResolver.SCHEME_CONTENT || uri.authority != MediaStore.AUTHORITY) {
            return MoveMediaReadResult.InvalidUri
        }
        return try {
            val expectedVolume = MediaStore.getVolumeName(uri)
            val cursor = contentResolver.query(uri, PROJECTION, null, null, null)
                ?: return MoveMediaReadResult.Error
            cursor.use {
                if (!it.moveToFirst()) {
                    MoveMediaReadResult.Missing
                } else if (it.count != 1) {
                    MoveMediaReadResult.Error
                } else {
                    it.readObserved(uri.toString(), expectedVolume, uriAlreadyIdentifiesItem = true)
                        ?.let(MoveMediaReadResult::Found)
                        ?: MoveMediaReadResult.Error
                }
            }
        } catch (_: SecurityException) {
            MoveMediaReadResult.AccessDenied
        } catch (_: RuntimeException) {
            MoveMediaReadResult.Error
        }
    }

    override fun readTarget(query: MoveTargetQuery): MoveTargetReadResult {
        val hasFullVisibility = when (query.mediaKind) {
            MediaKind.IMAGE -> query.permission.fullImageAccess
            MediaKind.VIDEO -> query.permission.fullVideoAccess
        }
        if (!hasFullVisibility) {
            return MoveTargetReadResult.Available(emptyList(), MoveQueryVisibility.RESTRICTED)
        }
        return try {
            if (query.target.volumeName !in MediaStore.getExternalVolumeNames(applicationContext)) {
                return MoveTargetReadResult.Available(emptyList(), MoveQueryVisibility.UNKNOWN)
            }
            val collection = collectionUri(query.mediaKind, query.target.volumeName)
            val cursor = contentResolver.query(
                collection,
                PROJECTION,
                "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND " +
                    "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
                arrayOf(query.target.relativePath, query.target.displayName),
                null,
            ) ?: return MoveTargetReadResult.Error
            val items = cursor.use {
                buildList {
                    while (it.moveToNext()) {
                        it.readObserved(
                            collection.toString(),
                            query.target.volumeName,
                            uriAlreadyIdentifiesItem = false,
                        )?.let(::add)
                    }
                }
            }
            MoveTargetReadResult.Available(items, MoveQueryVisibility.COMPLETE)
        } catch (_: SecurityException) {
            MoveTargetReadResult.AccessDenied
        } catch (_: RuntimeException) {
            MoveTargetReadResult.Error
        }
    }

    private fun Cursor.readObserved(
        baseUri: String,
        expectedVolume: String,
        uriAlreadyIdentifiesItem: Boolean,
    ): ObservedMoveMedia? {
        val id = getLong(getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
        val volume = getString(getColumnIndexOrThrow(MediaStore.MediaColumns.VOLUME_NAME))
            ?: return null
        if (volume != expectedVolume) return null
        val kind = when (getInt(getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE))) {
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> MediaKind.IMAGE
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> MediaKind.VIDEO
            else -> return null
        }
        val itemUri = if (uriAlreadyIdentifiesItem) {
            baseUri
        } else {
            Uri.withAppendedPath(Uri.parse(baseUri), id.toString()).toString()
        }
        val generationColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.GENERATION_MODIFIED)
        return ObservedMoveMedia(
            contentUri = itemUri,
            mediaStoreId = id,
            volumeName = volume,
            mediaKind = kind,
            mimeType = nullableString(MediaStore.MediaColumns.MIME_TYPE),
            displayName = getString(getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME))
                ?: return null,
            relativePath = getString(getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH))
                ?: return null,
            sizeBytes = getLong(getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)),
            modifiedEpochSeconds = getLong(
                getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED),
            ),
            generationModified = if (isNull(generationColumn)) null else getLong(generationColumn),
        )
    }

    private fun Cursor.nullableString(column: String): String? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getString(it) }

    private fun collectionUri(kind: MediaKind, volumeName: String): Uri = when (kind) {
        MediaKind.IMAGE -> MediaStore.Images.Media.getContentUri(volumeName)
        MediaKind.VIDEO -> MediaStore.Video.Media.getContentUri(volumeName)
    }

    private companion object {
        val PROJECTION = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.VOLUME_NAME,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.GENERATION_MODIFIED,
        )
    }
}
