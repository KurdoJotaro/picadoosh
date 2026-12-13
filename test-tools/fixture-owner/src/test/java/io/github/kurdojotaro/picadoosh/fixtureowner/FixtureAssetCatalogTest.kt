package io.github.kurdojotaro.picadoosh.fixtureowner

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class FixtureAssetCatalogTest {
    private val assetsDirectory = File(
        requireNotNull(System.getProperty("picadoosh.fixture.assetsDirectory")) {
            "Fixture assets directory was not supplied by Gradle"
        },
    )

    @Test
    fun assetsAreProjectOwnedLockedPayloads() {
        val actualNames = assetsDirectory.listFiles()
            .orEmpty()
            .filter(File::isFile)
            .map(File::getName)
            .sorted()

        assertEquals(FixtureAssetCatalog.all.map { it.assetFileName }.sorted(), actualNames)

        FixtureAssetCatalog.all.forEach { fixture ->
            val bytes = File(assetsDirectory, fixture.assetFileName).readBytes()
            assertEquals(fixture.sizeBytes, bytes.size.toLong())
            assertEquals(fixture.sha256, bytes.sha256())
        }
    }

    @Test
    fun payloadsHaveExpectedMediaSignatures() {
        val jpeg = File(assetsDirectory, FixtureAssetCatalog.image.assetFileName).readBytes()
        assertArrayEquals(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()), jpeg.copyOf(3))
        assertArrayEquals(byteArrayOf(0xFF.toByte(), 0xD9.toByte()), jpeg.takeLast(2).toByteArray())

        val mp4 = File(assetsDirectory, FixtureAssetCatalog.video.assetFileName).readBytes()
        assertEquals("ftyp", mp4.copyOfRange(4, 8).decodeToString())
    }

    @Test
    fun fixtureOwnerIsNotThePicadooshApplication() {
        assertEquals(
            setOf(
                "io.github.kurdojotaro.picadoosh",
                "io.github.kurdojotaro.picadoosh.st01",
            ),
            FixtureAssetCatalog.allowedPeerApplicationIds,
        )
        FixtureAssetCatalog.allowedPeerApplicationIds.forEach {
            assertNotEquals(it, FixtureAssetCatalog.OWNER_APPLICATION_ID)
        }
    }

    private fun ByteArray.sha256(): String = MessageDigest.getInstance("SHA-256")
        .digest(this)
        .joinToString(separator = "") { byte -> "%02X".format(byte) }
}
