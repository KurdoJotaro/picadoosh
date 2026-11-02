package io.github.kurdojotaro.picadoosh.feature.ai

import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.sqrt

enum class VectorNormalization {
    L2,
}

data class ModelSpaceManifest(
    val modelId: String,
    val modelRevision: String,
    val artifactSha256: String,
    val runtimeId: String,
    val runtimeVersion: String,
    val tokenizerRevision: String,
    val preprocessingRevision: String,
    val embeddingDimension: Int,
    val normalization: VectorNormalization,
) {
    init {
        require(modelId.isNotBlank()) { "modelId must not be blank" }
        require(modelRevision.isNotBlank()) { "modelRevision must not be blank" }
        require(SHA256_PATTERN.matches(artifactSha256)) { "artifactSha256 must be 64 hex characters" }
        require(runtimeId.isNotBlank()) { "runtimeId must not be blank" }
        require(runtimeVersion.isNotBlank()) { "runtimeVersion must not be blank" }
        require(tokenizerRevision.isNotBlank()) { "tokenizerRevision must not be blank" }
        require(preprocessingRevision.isNotBlank()) { "preprocessingRevision must not be blank" }
        require(embeddingDimension in MIN_DIMENSION..MAX_DIMENSION) {
            "embeddingDimension is outside the accepted safety range"
        }
    }

    val vectorSpaceId: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val canonical = listOf(
            modelId,
            modelRevision,
            artifactSha256.uppercase(),
            runtimeId,
            runtimeVersion,
            tokenizerRevision,
            preprocessingRevision,
            embeddingDimension.toString(),
            normalization.name,
        ).joinToString(separator = "\u001f")
        MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    private companion object {
        val SHA256_PATTERN = Regex("[A-Fa-f0-9]{64}")
        const val MIN_DIMENSION = 8
        const val MAX_DIMENSION = 4_096
    }
}

class EmbeddingVector private constructor(private val storage: FloatArray) {
    val dimension: Int
        get() = storage.size

    fun copyValues(): FloatArray = storage.copyOf()

    fun dot(other: EmbeddingVector): Float {
        require(dimension == other.dimension) { "Embedding dimensions do not match" }
        var total = 0.0
        for (index in storage.indices) {
            total += storage[index].toDouble() * other.storage[index].toDouble()
        }
        return total.toFloat()
    }

    override fun equals(other: Any?): Boolean =
        other is EmbeddingVector && storage.contentEquals(other.storage)

    override fun hashCode(): Int = storage.contentHashCode()

    override fun toString(): String = "EmbeddingVector(dimension=$dimension)"

    companion object {
        private const val UNIT_LENGTH_TOLERANCE = 0.002

        fun checked(
            values: FloatArray,
            expectedDimension: Int,
            normalization: VectorNormalization,
        ): EmbeddingVector {
            require(values.size == expectedDimension) { "Unexpected embedding dimension" }
            require(values.all(Float::isFinite)) { "Embedding contains a non-finite value" }
            if (normalization == VectorNormalization.L2) {
                val norm = sqrt(values.sumOf { value -> value.toDouble() * value.toDouble() })
                require(abs(norm - 1.0) <= UNIT_LENGTH_TOLERANCE) {
                    "Embedding is not L2 normalized"
                }
            }
            return EmbeddingVector(values.copyOf())
        }
    }
}

data class ModelArtifactExpectation(
    val fileName: String,
    val byteSize: Long,
    val sha256: String,
) {
    init {
        require(fileName.isNotBlank() && '/' !in fileName && '\\' !in fileName) {
            "fileName must be a plain file name"
        }
        require(byteSize > 0) { "byteSize must be positive" }
        require(Regex("[A-Fa-f0-9]{64}").matches(sha256)) {
            "sha256 must be 64 hex characters"
        }
    }
}
