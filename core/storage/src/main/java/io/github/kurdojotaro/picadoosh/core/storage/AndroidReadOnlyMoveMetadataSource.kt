package io.github.kurdojotaro.picadoosh.core.storage

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaStoreVolumeSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.M0SyntheticMovePolicy
import io.github.kurdojotaro.picadoosh.core.contracts.MoveMediaReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetQuery
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveVolumeReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.ObservedMoveMedia
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMoveMetadataSource
import java.security.MessageDigest

/**
 * Android adapter for read-only preflight/reconciliation metadata. It opens bytes only for an
 * exact allowlisted M0 synthetic fixture; ordinary gallery media remains metadata-only.
 */
class AndroidReadOnlyMoveMetadataSource(
    context: Context,
    contentResolver: ContentResolver = context.contentResolver,
) : ReadOnlyMoveMetadataSource {
    private val applicationContext = context.applicationContext
    private var contentQuery: (
        Uri,
        Array<String>,
        String?,
        Array<String>?,
        String?,
    ) -> Cursor? = { uri, projection, selection, selectionArgs, sortOrder ->
        contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)
    }
    private var fixtureSha256Reader: (Uri) -> String? = { uri ->
        contentResolver.openInputStream(uri)?.use { input ->
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
            digest.digest().joinToString("") { "%02X".format(it) }
        }
    }

    internal constructor(
        context: Context,
        contentQuery: (Uri, Array<String>, String?, Array<String>?, String?) -> Cursor?,
    ) : this(context, contentQuery, { null })

    internal constructor(
        context: Context,
        contentQuery: (Uri, Array<String>, String?, Array<String>?, String?) -> Cursor?,
        fixtureSha256Reader: (Uri) -> String?,
    ) : this(context) {
        this.contentQuery = contentQuery
        this.fixtureSha256Reader = fixtureSha256Reader
    }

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
            val mediaKind = mediaKindForItemUri(uri, expectedVolume)
                ?: return MoveMediaReadResult.InvalidUri
            val cursor = contentQuery(uri, PROJECTION, null, null, null)
                ?: return MoveMediaReadResult.Error
            cursor.use {
                if (!it.moveToFirst()) {
                    MoveMediaReadResult.Missing
                } else if (it.count != 1) {
                    MoveMediaReadResult.Error
                } else {
                    it.readObserved(
                        uri.toString(),
                        expectedVolume,
                        mediaKind,
                        uriAlreadyIdentifiesItem = true,
                    )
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
            val cursor = contentQuery(
                collection,
                PROJECTION,
                "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND " +
                    "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
                arrayOf(query.target.relativePath, query.target.displayName),
                null,
            ) ?: return MoveTargetReadResult.Error
            val items = mutableListOf<ObservedMoveMedia>()
            cursor.use {
                while (it.moveToNext()) {
                    val observed = it.readObserved(
                        collection.toString(),
                        query.target.volumeName,
                        query.mediaKind,
                        uriAlreadyIdentifiesItem = false,
                    ) ?: return MoveTargetReadResult.Error
                    items += observed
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
        mediaKind: MediaKind,
        uriAlreadyIdentifiesItem: Boolean,
    ): ObservedMoveMedia? {
        val id = getLong(getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
        val volume = getString(getColumnIndexOrThrow(MediaStore.MediaColumns.VOLUME_NAME))
            ?: return null
        if (volume != expectedVolume) return null
        val itemUri = if (uriAlreadyIdentifiesItem) {
            baseUri
        } else {
            Uri.withAppendedPath(Uri.parse(baseUri), id.toString()).toString()
        }
        val generationColumn = getColumnIndexOrThrow(MediaStore.MediaColumns.GENERATION_MODIFIED)
        val mimeType = nullableString(MediaStore.MediaColumns.MIME_TYPE)
        val displayName = getString(getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME))
            ?: return null
        val relativePath = getString(getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH))
            ?: return null
        val sizeBytes = getLong(getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE))
        val ownerPackageName = nullableString(MediaStore.MediaColumns.OWNER_PACKAGE_NAME)
        val parsedItemUri = Uri.parse(itemUri)
        val fixture = M0SyntheticMovePolicy.all.singleOrNull {
            it.mediaKind == mediaKind &&
                it.mimeType == mimeType &&
                it.displayName == displayName &&
                it.sizeBytes == sizeBytes &&
                ownerPackageName == M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID &&
                M0SyntheticMovePolicy.allowedRelativePaths(it).contains(relativePath)
        }
        return ObservedMoveMedia(
            contentUri = itemUri,
            mediaStoreId = id,
            volumeName = volume,
            mediaKind = mediaKind,
            mimeType = mimeType,
            displayName = displayName,
            relativePath = relativePath,
            sizeBytes = sizeBytes,
            modifiedEpochSeconds = getLong(
                getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED),
            ),
            generationModified = if (isNull(generationColumn)) null else getLong(generationColumn),
            syntheticContentSha256 = fixture?.let { fixtureSha256Reader(parsedItemUri) },
            ownerPackageName = ownerPackageName,
        )
    }

    private fun Cursor.nullableString(column: String): String? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getString(it) }

    private fun collectionUri(kind: MediaKind, volumeName: String): Uri = when (kind) {
        MediaKind.IMAGE -> MediaStore.Images.Media.getContentUri(volumeName)
        MediaKind.VIDEO -> MediaStore.Video.Media.getContentUri(volumeName)
    }

    private fun mediaKindForItemUri(uri: Uri, volumeName: String): MediaKind? {
        val id = try {
            ContentUris.parseId(uri)
        } catch (_: RuntimeException) {
            return null
        }
        if (id < 0) return null
        return MediaKind.entries.singleOrNull { kind ->
            ContentUris.withAppendedId(collectionUri(kind, volumeName), id) == uri
        }
    }

    private companion object {
        val PROJECTION = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.VOLUME_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.GENERATION_MODIFIED,
            MediaStore.MediaColumns.OWNER_PACKAGE_NAME,
        )
    }
}
