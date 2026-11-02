package io.github.kurdojotaro.picadoosh.feature.ai

import java.io.File

sealed interface EmbeddingInput {
    data class Text(val value: String) : EmbeddingInput {
        init {
            require(value.isNotBlank()) { "Embedding text must not be blank" }
            require(value.length <= MAX_QUERY_CHARACTERS) { "Embedding text is too long" }
        }
    }

    class ImageBytes(bytes: ByteArray) : EmbeddingInput {
        private val storage = bytes.copyOf()

        init {
            require(bytes.isNotEmpty()) { "Image bytes must not be empty" }
            require(bytes.size <= MAX_IMAGE_BYTES) { "Image input is too large" }
        }

        fun copyBytes(): ByteArray = storage.copyOf()

        override fun equals(other: Any?): Boolean =
            other is ImageBytes && storage.contentEquals(other.storage)

        override fun hashCode(): Int = storage.contentHashCode()

        override fun toString(): String = "ImageBytes(size=${storage.size})"
    }

    private companion object {
        const val MAX_QUERY_CHARACTERS = 2_048
        const val MAX_IMAGE_BYTES = 24 * 1024 * 1024
    }
}

interface OfflineEmbeddingRuntime : AutoCloseable {
    val manifest: ModelSpaceManifest

    fun initialize(verifiedModel: ModelArtifactVerification.Verified, cacheDirectory: File)

    fun embed(input: EmbeddingInput): EmbeddingVector

    override fun close()
}
