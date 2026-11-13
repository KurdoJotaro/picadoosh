package io.github.kurdojotaro.picadoosh

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import java.io.ByteArrayOutputStream

/** Produces a bounded, ordinary RGB JPEG so LiteRT does not depend on source codec variants. */
internal object AndroidAiImageInputPreparer {
    fun prepare(encoded: ByteArray): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(encoded, 0, encoded.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw ImageDecodeException()
        val sample = calculateSampleSize(bounds.outWidth, bounds.outHeight)
        val decoded = BitmapFactory.decodeByteArray(
            encoded,
            0,
            encoded.size,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        ) ?: throw ImageDecodeException()
        return decoded.useBitmap { bitmap ->
            val rgb = if (bitmap.hasAlpha()) {
                Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also {
                    Canvas(it).apply {
                        drawColor(Color.WHITE)
                        drawBitmap(bitmap, 0f, 0f, null)
                    }
                }
            } else {
                bitmap
            }
            try {
                ByteArrayOutputStream().use { output ->
                    if (!rgb.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                        throw ImageDecodeException()
                    }
                    output.toByteArray()
                }
            } finally {
                if (rgb !== bitmap) rgb.recycle()
            }
        }
    }

    internal fun calculateSampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (width / sample > MAX_EDGE || height / sample > MAX_EDGE) sample *= 2
        return sample
    }

    private inline fun <T> Bitmap.useBitmap(block: (Bitmap) -> T): T = try {
        block(this)
    } finally {
        recycle()
    }

    class ImageDecodeException : Exception()

    private const val MAX_EDGE = 2_048
    private const val JPEG_QUALITY = 92
}
