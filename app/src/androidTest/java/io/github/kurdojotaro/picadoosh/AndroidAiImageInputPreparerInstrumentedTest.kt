package io.github.kurdojotaro.picadoosh

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidAiImageInputPreparerInstrumentedTest {
    @Test
    fun jpegAndWebpBecomeBoundedRgbJpegInputs() {
        listOf(Bitmap.CompressFormat.JPEG, Bitmap.CompressFormat.WEBP_LOSSLESS).forEach { format ->
            val source = Bitmap.createBitmap(2_500, 1_250, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.MAGENTA)
            }
            val encoded = ByteArrayOutputStream().use { output ->
                assertTrue(source.compress(format, 92, output))
                output.toByteArray()
            }
            source.recycle()

            val prepared = AndroidAiImageInputPreparer.prepare(encoded)
            assertEquals(0xFF.toByte(), prepared[0])
            assertEquals(0xD8.toByte(), prepared[1])
            val decoded = BitmapFactory.decodeByteArray(prepared, 0, prepared.size)
            assertNotNull(decoded)
            assertTrue(decoded.width <= 2_048)
            assertTrue(decoded.height <= 2_048)
            decoded.recycle()
        }
    }
}
