package io.github.kurdojotaro.picadoosh.core.storage

import android.database.MatrixCursor
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveMediaReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetQuery
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveVolumeReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.ObservedMoveMedia
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMoveMetadataSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Intercepted queries only; no real provider write or physical collision guarantee. */
@RunWith(AndroidJUnit4::class)
class AndroidProductionMoveMetadataSourceInstrumentedTest {
    private val target = MoveTarget("external_primary", "DCIM/Silinecekler/", "same.jpg")
    private val full = MediaPermissionSnapshot(fullImageAccess = true, fullVideoAccess = true)

    @Test
    fun otherCollectionCollisionCannotBeReportedAsEmpty() {
        val fake = FakeSource(videoItems = listOf(video(9)))
        val source = AndroidProductionMoveMetadataSource(fake) { files(9) }

        val result = source.readTarget(MoveTargetQuery(MediaKind.IMAGE, target, full))

        assertTrue(result is MoveTargetReadResult.Available)
        assertEquals(9L, (result as MoveTargetReadResult.Available).items.single().mediaStoreId)
        assertEquals(2, fake.targetReads)
    }

    @Test
    fun partialPermissionNeverClaimsCompletePhysicalTarget() {
        val fake = FakeSource()
        val source = AndroidProductionMoveMetadataSource(fake) { error("Files query must not run") }

        val result = source.readTarget(MoveTargetQuery(
            MediaKind.IMAGE, target, MediaPermissionSnapshot(fullImageAccess = true),
        ))

        assertEquals(
            MoveTargetReadResult.Available(emptyList(), MoveQueryVisibility.RESTRICTED), result,
        )
        assertEquals(0, fake.targetReads)
    }

    @Test
    fun hiddenFileOrCollectionDisagreementFailsClosed() {
        val fake = FakeSource()
        val source = AndroidProductionMoveMetadataSource(fake) { files(11) }

        assertEquals(
            MoveTargetReadResult.Error,
            source.readTarget(MoveTargetQuery(MediaKind.IMAGE, target, full)),
        )
    }

    @Test
    fun providerFailureFailsClosed() {
        val fake = FakeSource()
        val source = AndroidProductionMoveMetadataSource(fake) { throw SecurityException() }

        assertEquals(
            MoveTargetReadResult.AccessDenied,
            source.readTarget(MoveTargetQuery(MediaKind.IMAGE, target, full)),
        )
    }

    private fun files(vararg ids: Long) = MatrixCursor(
        arrayOf(MediaStore.Files.FileColumns._ID),
    ).apply { ids.forEach { addRow(arrayOf<Any>(it)) } }

    private fun video(id: Long) = ObservedMoveMedia(
        "content://media/external_primary/video/media/$id", id, "external_primary",
        MediaKind.VIDEO, "video/mp4", "same.jpg", target.relativePath, 10, 1, 1,
        ownerPackageName = "other.package",
    )

    private class FakeSource(
        private val videoItems: List<ObservedMoveMedia> = emptyList(),
    ) : ReadOnlyMoveMetadataSource {
        var targetReads = 0

        override fun readVolume(volumeName: String): MoveVolumeReadResult =
            MoveVolumeReadResult.Unavailable

        override fun readItem(contentUri: String): MoveMediaReadResult =
            MoveMediaReadResult.Missing

        override fun readTarget(query: MoveTargetQuery): MoveTargetReadResult {
            targetReads++
            return MoveTargetReadResult.Available(
                if (query.mediaKind == MediaKind.VIDEO) videoItems else emptyList(),
                MoveQueryVisibility.COMPLETE,
            )
        }
    }
}
