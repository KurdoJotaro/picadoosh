package io.github.kurdojotaro.picadoosh.feature.ai

import java.nio.file.Files
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelArtifactVerifierTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun acceptsOnlyExactNameSizeAndHash() {
        val bytes = "verified-model".toByteArray()
        val file = temporaryFolder.newFile("model.litertlm").apply { writeBytes(bytes) }
        val expected = ModelArtifactExpectation(file.name, bytes.size.toLong(), sha256(bytes))

        val result = ModelArtifactVerifier.verify(file, expected)

        assertTrue(result is ModelArtifactVerification.Verified)
        assertEquals(sha256(bytes), (result as ModelArtifactVerification.Verified).sha256)
    }

    @Test
    fun failsClosedForSizeHashAndNameMismatch() {
        val bytes = "verified-model".toByteArray()
        val file = temporaryFolder.newFile("model.litertlm").apply { writeBytes(bytes) }

        assertTrue(
            ModelArtifactVerifier.verify(
                file,
                ModelArtifactExpectation(file.name, bytes.size + 1L, sha256(bytes)),
            ) is ModelArtifactVerification.SizeMismatch,
        )
        assertTrue(
            ModelArtifactVerifier.verify(
                file,
                ModelArtifactExpectation(file.name, bytes.size.toLong(), "0".repeat(64)),
            ) is ModelArtifactVerification.HashMismatch,
        )
        assertEquals(
            ModelArtifactVerification.FileNameMismatch,
            ModelArtifactVerifier.verify(
                file,
                ModelArtifactExpectation("other.litertlm", bytes.size.toLong(), sha256(bytes)),
            ),
        )
    }

    @Test
    fun rejectsSymbolicLinkWhenSupported() {
        val target = temporaryFolder.newFile("target.litertlm").apply { writeText("model") }
        val link = temporaryFolder.root.toPath().resolve("model.litertlm")
        try {
            Files.createSymbolicLink(link, target.toPath())
        } catch (_: Exception) {
            return
        }
        val expected = ModelArtifactExpectation("model.litertlm", target.length(), sha256(target.readBytes()))
        assertEquals(
            ModelArtifactVerification.SymbolicLinkRejected,
            ModelArtifactVerifier.verify(link.toFile(), expected),
        )
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString(separator = "") { byte -> "%02x".format(byte) }
}
