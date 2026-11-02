package io.github.kurdojotaro.picadoosh.feature.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ModelSpaceContractTest {
    @Test
    fun vectorSpaceIdentityIncludesEveryCompatibilityField() {
        val baseline = manifest()
        assertNotEquals(baseline.vectorSpaceId, manifest(modelRevision = "other").vectorSpaceId)
        assertNotEquals(baseline.vectorSpaceId, manifest(embeddingDimension = 512).vectorSpaceId)
        assertNotEquals(baseline.vectorSpaceId, manifest(preprocessingRevision = "other").vectorSpaceId)
        assertEquals(baseline.vectorSpaceId, manifest().vectorSpaceId)
    }

    @Test
    fun rejectsMalformedManifestAndNonFiniteOrUnnormalizedVectors() {
        assertThrows(IllegalArgumentException::class.java) {
            manifest(artifactSha256 = "unknown")
        }
        assertThrows(IllegalArgumentException::class.java) {
            EmbeddingVector.checked(floatArrayOf(Float.NaN, 0f), 2, VectorNormalization.L2)
        }
        assertThrows(IllegalArgumentException::class.java) {
            EmbeddingVector.checked(floatArrayOf(1f, 1f), 2, VectorNormalization.L2)
        }
    }

    @Test
    fun acceptedVectorDefensivelyCopiesValues() {
        val values = floatArrayOf(1f, 0f)
        val vector = EmbeddingVector.checked(values, 2, VectorNormalization.L2)
        values[0] = 0f
        assertEquals(1f, vector.copyValues()[0])
    }

    private fun manifest(
        modelRevision: String = "revision",
        artifactSha256: String = "A".repeat(64),
        preprocessingRevision: String = "preprocess-v1",
        embeddingDimension: Int = 256,
    ) = ModelSpaceManifest(
        modelId = "model",
        modelRevision = modelRevision,
        artifactSha256 = artifactSha256,
        runtimeId = "runtime",
        runtimeVersion = "1",
        tokenizerRevision = "tokenizer-v1",
        preprocessingRevision = preprocessingRevision,
        embeddingDimension = embeddingDimension,
        normalization = VectorNormalization.L2,
    )
}
