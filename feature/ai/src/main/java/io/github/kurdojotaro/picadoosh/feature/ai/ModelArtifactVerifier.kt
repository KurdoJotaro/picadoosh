package io.github.kurdojotaro.picadoosh.feature.ai

import java.io.File
import java.io.FileInputStream
import java.nio.file.Files
import java.security.MessageDigest

sealed interface ModelArtifactVerification {
    data class Verified(val file: File, val sha256: String) : ModelArtifactVerification

    data object Missing : ModelArtifactVerification

    data object NotRegularFile : ModelArtifactVerification

    data object SymbolicLinkRejected : ModelArtifactVerification

    data object FileNameMismatch : ModelArtifactVerification

    data class SizeMismatch(val actualBytes: Long) : ModelArtifactVerification

    data class HashMismatch(val actualSha256: String) : ModelArtifactVerification

    data object ReadFailure : ModelArtifactVerification
}

object ModelArtifactVerifier {
    fun verify(file: File, expectation: ModelArtifactExpectation): ModelArtifactVerification {
        if (!file.exists()) return ModelArtifactVerification.Missing
        if (Files.isSymbolicLink(file.toPath())) return ModelArtifactVerification.SymbolicLinkRejected
        if (!file.isFile) return ModelArtifactVerification.NotRegularFile
        if (file.name != expectation.fileName) return ModelArtifactVerification.FileNameMismatch
        if (file.length() != expectation.byteSize) {
            return ModelArtifactVerification.SizeMismatch(file.length())
        }
        val actualHash = try {
            sha256(file)
        } catch (_: Exception) {
            return ModelArtifactVerification.ReadFailure
        }
        return if (actualHash.equals(expectation.sha256, ignoreCase = true)) {
            ModelArtifactVerification.Verified(file, actualHash)
        } else {
            ModelArtifactVerification.HashMismatch(actualHash)
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        FileInputStream(file).use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                if (read > 0) digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    private const val BUFFER_SIZE = 1024 * 1024
}
