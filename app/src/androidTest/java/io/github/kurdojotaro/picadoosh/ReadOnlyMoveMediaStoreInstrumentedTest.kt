package io.github.kurdojotaro.picadoosh

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveMediaReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetQuery
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveVolumeReadResult
import io.github.kurdojotaro.picadoosh.core.storage.AndroidReadOnlyMoveMetadataSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Reads only two user-installed synthetic fixtures by exact name/path. It never enumerates the
 * general collection and never creates, modifies, opens, or deletes media bytes.
 */
@RunWith(AndroidJUnit4::class)
class ReadOnlyMoveMediaStoreInstrumentedTest {
    private lateinit var context: Context
    private lateinit var resolver: ContentResolver
    private lateinit var source: AndroidReadOnlyMoveMetadataSource

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        resolver = context.contentResolver
        source = AndroidReadOnlyMoveMetadataSource(context)
    }

    @Test
    fun concreteVolumeVersionGenerationAndMissingUriAreClassified() {
        val volume = source.readVolume(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            as MoveVolumeReadResult.Available
        assertEquals(MediaStore.VOLUME_EXTERNAL_PRIMARY, volume.snapshot.volumeName)
        assertTrue(volume.snapshot.version.isNotBlank())
        assertTrue(volume.snapshot.generation >= 0)

        val missing = ContentUris.withAppendedId(
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
            Long.MAX_VALUE,
        )
        assertEquals(MoveMediaReadResult.Missing, source.readItem(missing.toString()))
    }

    @Test
    fun restrictedVisibilityNeverClaimsClearTarget() {
        val result = source.readTarget(
            MoveTargetQuery(
                MediaKind.IMAGE,
                MoveTarget(
                    MediaStore.VOLUME_EXTERNAL_PRIMARY,
                    FIXTURE_RELATIVE_PATH,
                    IMAGE_FIXTURE_NAME,
                ),
                MediaPermissionSnapshot(selectedVisualAccess = true),
            ),
        ) as MoveTargetReadResult.Available
        assertEquals(MoveQueryVisibility.RESTRICTED, result.visibility)
        assertTrue(result.items.isEmpty())
    }

    @Test
    fun exactSyntheticImageMetadataAndCollisionQueryAreReadOnly() {
        assumeTrue(hasPermission(Manifest.permission.READ_MEDIA_IMAGES))
        val uri = exactFixtureUri(MediaKind.IMAGE, IMAGE_FIXTURE_NAME)
        val item = (source.readItem(uri.toString()) as MoveMediaReadResult.Found).item
        assertEquals(MediaKind.IMAGE, item.mediaKind)
        assertEquals(MediaStore.VOLUME_EXTERNAL_PRIMARY, item.volumeName)
        assertEquals(IMAGE_FIXTURE_NAME, item.displayName)
        assertEquals(FIXTURE_RELATIVE_PATH, item.relativePath)
        assertTrue(item.mimeType?.startsWith("image/") == true)
        assertTrue(item.generationModified != null)

        val collision = source.readTarget(
            MoveTargetQuery(
                MediaKind.IMAGE,
                MoveTarget(item.volumeName, item.relativePath, item.displayName),
                MediaPermissionSnapshot(fullImageAccess = true),
            ),
        ) as MoveTargetReadResult.Available
        assertEquals(MoveQueryVisibility.COMPLETE, collision.visibility)
        assertEquals(listOf(item.mediaStoreId), collision.items.map { it.mediaStoreId })
    }

    @Test
    fun exactSyntheticVideoMetadataIsReadOnlyAndMalformedItemIsInvalidUri() {
        assumeTrue(hasPermission(Manifest.permission.READ_MEDIA_VIDEO))
        val uri = exactFixtureUri(MediaKind.VIDEO, VIDEO_FIXTURE_NAME)
        val item = (source.readItem(uri.toString()) as MoveMediaReadResult.Found).item
        assertEquals(MediaKind.VIDEO, item.mediaKind)
        assertEquals(VIDEO_FIXTURE_NAME, item.displayName)
        assertEquals(FIXTURE_RELATIVE_PATH, item.relativePath)
        assertTrue(item.mimeType?.startsWith("video/") == true)
        assertTrue(item.generationModified != null)

        val malformed = Uri.parse(
            "content://media/${MediaStore.VOLUME_EXTERNAL_PRIMARY}/video/media/not-a-number",
        )
        assertEquals(MoveMediaReadResult.InvalidUri, source.readItem(malformed.toString()))
    }

    private fun hasPermission(permission: String): Boolean =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun exactFixtureUri(kind: MediaKind, displayName: String): Uri {
        val collection = when (kind) {
            MediaKind.IMAGE -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            MediaKind.VIDEO -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val matches = resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND " +
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
            arrayOf(FIXTURE_RELATIVE_PATH, displayName),
            null,
        )?.use { cursor ->
            buildList {
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                while (cursor.moveToNext()) add(cursor.getLong(idColumn))
            }
        } ?: emptyList()
        assumeTrue("Exactly one approved synthetic fixture is required", matches.size == 1)
        return ContentUris.withAppendedId(collection, matches.single())
    }

    private companion object {
        const val FIXTURE_RELATIVE_PATH = "Download/"
        const val IMAGE_FIXTURE_NAME = "PICADOOSH_M0_02D0_IMAGE.jpg"
        const val VIDEO_FIXTURE_NAME = "PICADOOSH_M0_02D0_VIDEO.mp4"
    }
}
