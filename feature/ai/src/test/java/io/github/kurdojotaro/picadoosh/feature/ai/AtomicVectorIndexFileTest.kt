package io.github.kurdojotaro.picadoosh.feature.ai

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AtomicVectorIndexFileTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun survivesCloseAndReopenWithExactRevisionData() {
        val file = temporaryFolder.newFolder("index").resolve("vectors.bin")
        val store = AtomicVectorIndexFile(file, "space", 8)
        store.replace(entry(1, revision = 10))

        val reopened = AtomicVectorIndexFile(file, "space", 8).loadAll().single()

        assertEquals(1L, reopened.identity.mediaStoreId)
        assertEquals(10L, reopened.identity.modifiedEpochSeconds)
        assertEquals(8, reopened.vector.dimension)
        assertFalse(File(file.parentFile, ".${file.name}.partial").exists())
    }

    @Test
    fun replacementIsKeyedByVolumeAndMediaId() {
        val file = temporaryFolder.newFolder("replace").resolve("vectors.bin")
        val store = AtomicVectorIndexFile(file, "space", 8)
        store.replace(entry(1, revision = 10))
        store.replace(entry(1, revision = 11))

        assertEquals(listOf(11L), store.loadAll().map { it.identity.modifiedEpochSeconds })
    }

    @Test
    fun corruptedOrWrongSpaceIndexFailsClosedWithoutReset() {
        val file = temporaryFolder.newFolder("corrupt").resolve("vectors.bin")
        val store = AtomicVectorIndexFile(file, "space", 8)
        store.replace(entry(1, revision = 10))
        val originalSize = file.length()
        val bytes = Files.readAllBytes(file.toPath())
        bytes[12] = (bytes[12].toInt() xor 0x01).toByte()
        Files.write(file.toPath(), bytes)

        assertThrows(VectorIndexFormatException::class.java) { store.loadAll() }
        assertEquals(originalSize, file.length())
        assertThrows(VectorIndexFormatException::class.java) {
            AtomicVectorIndexFile(file, "other", 8).loadAll()
        }
    }

    @Test
    fun batchUpsertPreservesExistingEntriesAndReplacesOnlyMatchingIdentity() {
        val file = temporaryFolder.newFolder("batch").resolve("vectors.bin")
        val store = AtomicVectorIndexFile(file, "space", 8)
        store.replace(entry(1, revision = 10))

        val count = store.replaceBatch(
            listOf(
                entry(1, revision = 11),
                entry(2, revision = 20),
                entry(3, revision = 30),
            ),
        )

        assertEquals(3, count)
        assertEquals(
            listOf(1L to 11L, 2L to 20L, 3L to 30L),
            store.loadAll()
                .sortedBy { it.identity.mediaStoreId }
                .map { it.identity.mediaStoreId to it.identity.modifiedEpochSeconds },
        )
    }

    @Test
    fun failedStagingWriteLeavesThePreviousChecksumValidIndexUntouched() {
        val file = temporaryFolder.newFolder("failed-write").resolve("vectors.bin")
        val store = AtomicVectorIndexFile(file, "space", 8)
        store.replace(entry(1, revision = 10))
        val original = Files.readAllBytes(file.toPath())
        val staging = File(file.parentFile, ".${file.name}.partial")
        assertEquals(true, staging.mkdir())

        assertThrows(Exception::class.java) {
            store.replaceBatch(listOf(entry(2, revision = 20)))
        }

        assertEquals(true, original.contentEquals(Files.readAllBytes(file.toPath())))
        assertEquals(listOf(1L), store.loadAll().map { it.identity.mediaStoreId })
    }

    private fun entry(id: Long, revision: Long): VectorIndexEntry {
        val value = (1.0 / kotlin.math.sqrt(8.0)).toFloat()
        return VectorIndexEntry(
            identity = MediaIndexIdentity(
                contentUri = "content://media/external_primary/images/media/$id",
                volumeName = "external_primary",
                mediaStoreId = id,
                modifiedEpochSeconds = revision,
                sizeBytes = 100,
            ),
            vectorSpaceId = "space",
            vector = EmbeddingVector.checked(FloatArray(8) { value }, 8, VectorNormalization.L2),
        )
    }
}
