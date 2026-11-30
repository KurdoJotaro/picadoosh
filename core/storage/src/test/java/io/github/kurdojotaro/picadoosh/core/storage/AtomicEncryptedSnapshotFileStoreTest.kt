package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.CURRENT_METADATA_SCHEMA_VERSION
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataEntityType
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotIssue
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotReadResult
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AtomicEncryptedSnapshotFileStoreTest {
    @Test
    fun `unordered records survive verified atomic commit`() {
        val directory = Files.createTempDirectory("picadoosh-snapshot-order-").toFile()
        try {
            val original = snapshot("v1")
            val unordered = original.copy(records = listOf(
                original.records.single().copy(entityId = "z"),
                original.records.single().copy(entityId = "a"),
            ))
            val file = directory.resolve("metadata.picadoosh")
            val store = AtomicEncryptedSnapshotFileStore(testCodec())
            assertEquals(SnapshotFileWriteResult.Verified, store.write(file, unordered, password()))
            assertEquals(
                unordered.copy(records = unordered.canonicalRecords()),
                (store.read(file, password()) as MetadataSnapshotReadResult.Success).snapshot,
            )
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `verified snapshot is committed and readable`() {
        val directory = Files.createTempDirectory("picadoosh-snapshot-").toFile()
        try {
            val file = directory.resolve("metadata.picadoosh")
            val store = AtomicEncryptedSnapshotFileStore(testCodec())

            assertEquals(SnapshotFileWriteResult.Verified, store.write(file, snapshot("v1"), password()))
            assertEquals(
                snapshot("v1"),
                (store.read(file, password()) as MetadataSnapshotReadResult.Success).snapshot,
            )
            assertFalse(store.hasInterruptedPartial(file))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `interrupted replacement preserves previous verified snapshot`() {
        val directory = Files.createTempDirectory("picadoosh-snapshot-").toFile()
        try {
            val file = directory.resolve("metadata.picadoosh")
            val initialStore = AtomicEncryptedSnapshotFileStore(testCodec())
            assertEquals(
                SnapshotFileWriteResult.Verified,
                initialStore.write(file, snapshot("old"), password()),
            )
            val failingStore = AtomicEncryptedSnapshotFileStore(
                codec = testCodec(seed = 40),
                faultInjector = SnapshotWriteFaultInjector { phase ->
                    if (phase == SnapshotWritePhase.BEFORE_ATOMIC_REPLACE) error("synthetic interruption")
                },
            )

            assertEquals(
                SnapshotFileWriteResult.PreviousSnapshotPreserved,
                failingStore.write(file, snapshot("new"), password()),
            )
            assertEquals(
                snapshot("old"),
                (initialStore.read(file, password()) as MetadataSnapshotReadResult.Success).snapshot,
            )
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `missing snapshot and leftover partial are not reported as verified`() {
        val directory = Files.createTempDirectory("picadoosh-snapshot-").toFile()
        try {
            val file = directory.resolve("metadata.picadoosh")
            file.resolveSibling(file.name + ".partial").writeBytes(byteArrayOf(1, 2, 3))
            val store = AtomicEncryptedSnapshotFileStore(testCodec())

            assertTrue(store.hasInterruptedPartial(file))
            assertEquals(
                MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MISSING_FILE),
                store.read(file, password()),
            )
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun testCodec(seed: Int = 1): EncryptedMetadataSnapshotCodec {
        var next = seed
        return EncryptedMetadataSnapshotCodec(
            MetadataCryptoPolicy(10_000, 10_000),
            SnapshotEntropySource { size ->
                ByteArray(size) { index -> (next + index).toByte() }.also { next += size + 1 }
            },
        )
    }

    companion object {
        private fun password() = "correct password phrase".toCharArray()

        private fun snapshot(value: String) = MetadataSnapshot(
            schemaVersion = CURRENT_METADATA_SCHEMA_VERSION,
            createdAtEpochMillis = 10,
            sourceInstallationId = "synthetic-installation",
            records = listOf(
                MetadataBackupRecord(
                    entityType = MetadataEntityType.SETTING,
                    entityId = "setting",
                    revision = 1,
                    payload = value,
                ),
            ),
        )
    }
}
