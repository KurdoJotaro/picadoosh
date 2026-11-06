package io.github.kurdojotaro.picadoosh

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingGemma2ProductConfig
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingInput
import io.github.kurdojotaro.picadoosh.feature.ai.ModelArtifactVerification
import io.github.kurdojotaro.picadoosh.feature.ai.ModelArtifactVerifier
import io.github.kurdojotaro.picadoosh.feature.ai.runtime.LiteRtOfflineEmbeddingRuntime
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Exercises the production runtime with one in-memory synthetic image. It never opens MediaStore,
 * shared storage, user media, or a network connection.
 */
@RunWith(AndroidJUnit4::class)
class EmbeddingGemmaProductRuntimeInstrumentedTest {
    @Test
    fun exactModelProducesCompatibleFiniteImageAndTurkishTextEmbeddings() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val modelFile = File(
            checkNotNull(context.getExternalFilesDir("models")),
            EmbeddingGemma2ProductConfig.MODEL_FILE_NAME,
        )
        val verified = ModelArtifactVerifier.verify(
            modelFile,
            EmbeddingGemma2ProductConfig.artifactExpectation,
        ) as? ModelArtifactVerification.Verified
            ?: error("Exact app-private model artifact was not verified")
        val cache = File(context.codeCacheDir, "m0-04-product-runtime-test")
        val runtime = LiteRtOfflineEmbeddingRuntime(EmbeddingGemma2ProductConfig.manifest)

        try {
            runtime.initialize(verified, cache)
            val image = runtime.embed(EmbeddingInput.ImageBytes(syntheticRedCircleJpeg()))
            val text = runtime.embed(EmbeddingInput.Text("kırmızı daire"))

            assertEquals(EmbeddingGemma2ProductConfig.EMBEDDING_DIMENSION, image.dimension)
            assertEquals(EmbeddingGemma2ProductConfig.EMBEDDING_DIMENSION, text.dimension)
            assertTrue(image.copyValues().all(Float::isFinite))
            assertTrue(text.copyValues().all(Float::isFinite))
            assertTrue(image.dot(text).isFinite())
        } finally {
            runtime.close()
        }
    }

    private fun syntheticRedCircleJpeg(): ByteArray {
        val bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            canvas.drawCircle(128f, 128f, 72f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.RED
            })
            ByteArrayOutputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output))
                output.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }
}
