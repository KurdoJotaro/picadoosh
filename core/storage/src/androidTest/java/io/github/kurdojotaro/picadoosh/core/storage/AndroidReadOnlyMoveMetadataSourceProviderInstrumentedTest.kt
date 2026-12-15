package io.github.kurdojotaro.picadoosh.core.storage

import android.database.Cursor
import android.database.MatrixCursor
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.MoveMediaReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetQuery
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetReadResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Query-fake tests only. They are not evidence of real MediaStore provider behavior. */
@RunWith(AndroidJUnit4::class)
class AndroidReadOnlyMoveMetadataSourceProviderInstrumentedTest {
    @Test
    fun providerSecurityFailureIsAccessDenied() {
        val source = sourceWithProvider { throw SecurityException("synthetic denial") }

        assertEquals(MoveMediaReadResult.AccessDenied, source.readItem(ITEM_URI))
    }

    @Test
    fun unexpectedProviderFailureIsError() {
        val source = sourceWithProvider { throw IllegalStateException("synthetic failure") }

        assertEquals(MoveMediaReadResult.Error, source.readItem(ITEM_URI))
    }

    @Test
    fun providerCursorIsClosedOnMissingResult() {
        val cursor = MatrixCursor(PROJECTION)
        val source = sourceWithProvider { cursor }

        assertEquals(MoveMediaReadResult.Missing, source.readItem(ITEM_URI))
        assertTrue(cursor.isClosed)
    }

    @Test
    fun unparseableTargetRowIsNotReportedAsCompleteEmptyTarget() {
        val cursor = MatrixCursor(PROJECTION).apply {
            addRow(arrayOf<Any?>(7L, "other_volume", "image/jpeg", "same.jpg",
                "DCIM/Silinecekler/", 10L, 1L, 1L, "other.package"))
        }
        val source = sourceWithProvider { cursor }

        val result = source.readTarget(
            MoveTargetQuery(
                MediaKind.IMAGE,
                MoveTarget("external_primary", "DCIM/Silinecekler/", "same.jpg"),
                MediaPermissionSnapshot(fullImageAccess = true),
            ),
        )

        assertEquals(MoveTargetReadResult.Error, result)
        assertTrue(cursor.isClosed)
    }

    private fun sourceWithProvider(query: () -> Cursor?): AndroidReadOnlyMoveMetadataSource {
        return AndroidReadOnlyMoveMetadataSource(
            InstrumentationRegistry.getInstrumentation().targetContext,
        ) { _, _, _, _, _ -> query() }
    }

    private companion object {
        const val ITEM_URI = "content://media/external_primary/images/media/1"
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
