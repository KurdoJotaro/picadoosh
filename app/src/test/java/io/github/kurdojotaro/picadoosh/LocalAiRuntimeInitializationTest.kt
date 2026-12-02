package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingGemma2ProductConfig
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingInput
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingVector
import io.github.kurdojotaro.picadoosh.feature.ai.ModelArtifactVerification
import io.github.kurdojotaro.picadoosh.feature.ai.OfflineEmbeddingRuntime
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class LocalAiRuntimeInitializationTest {
    private val verifiedModel = ModelArtifactVerification.Verified(File("synthetic-model"), "test")
    private val cacheDirectory = File("synthetic-cache")

    @Test
    fun completedInitializationTransfersOwnershipWithoutClosingRuntime() {
        val runtime = RecordingRuntime()
        val initialized = initializeLocalAiRuntime(runtime, verifiedModel, cacheDirectory) {
            assertEquals(1, runtime.initializations)
        }

        assertSame(runtime, initialized)
        assertEquals(0, runtime.closes)
    }

    @Test
    fun failedInitializationClosesTheRuntimeAndPreservesTheOriginalCause() {
        val failure = IllegalStateException("initialization failed")
        val cleanupFailure = IllegalStateException("close failed")
        val runtime = RecordingRuntime(failure, cleanupFailure)

        val thrown = assertThrows(IllegalStateException::class.java) {
            initializeLocalAiRuntime(runtime, verifiedModel, cacheDirectory) {
                error("Ownership check ran after failed initialization")
            }
        }

        assertEquals(1, runtime.closes)
        assertSame(failure, thrown)
        assertEquals(listOf(cleanupFailure), thrown.suppressed.toList())
    }

    @Test
    fun invalidatedOwnerClosesRuntimeThatFinishedInitializing() {
        val runtime = RecordingRuntime()
        val invalidated = IllegalStateException("owner invalidated")

        val thrown = assertThrows(IllegalStateException::class.java) {
            initializeLocalAiRuntime(runtime, verifiedModel, cacheDirectory) { throw invalidated }
        }

        assertSame(invalidated, thrown)
        assertEquals(1, runtime.initializations)
        assertEquals(1, runtime.closes)
    }

    private class RecordingRuntime(
        private val initializeFailure: Throwable? = null,
        private val cleanupFailure: Throwable? = null,
    ) : OfflineEmbeddingRuntime {
        override val manifest = EmbeddingGemma2ProductConfig.manifest
        var initializations = 0
            private set
        var closes = 0
            private set

        override fun initialize(
            verifiedModel: ModelArtifactVerification.Verified,
            cacheDirectory: File,
        ) {
            initializations++
            initializeFailure?.let { throw it }
        }

        override fun embed(input: EmbeddingInput): EmbeddingVector = error("Unexpected inference")

        override fun close() {
            closes++
            cleanupFailure?.let { throw it }
        }
    }
}
