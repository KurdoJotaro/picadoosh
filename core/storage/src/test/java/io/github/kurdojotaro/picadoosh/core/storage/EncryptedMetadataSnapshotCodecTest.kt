package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.BackupIdentityStatus
import io.github.kurdojotaro.picadoosh.core.contracts.BackupMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.CURRENT_METADATA_SCHEMA_VERSION
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataEntityType
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotIssue
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotReadResult
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EncryptedMetadataSnapshotCodecTest {
    @Test
    fun `deterministic fixture entropy produces stable canonical round trip`() {
        val codec = testCodec(seed = 3)
        val snapshot = snapshot(records = listOf(record("b"), record("a")))
        val password = "correct horse battery".toCharArray()

        val encrypted = codec.encrypt(snapshot, password)
        val restored = codec.decrypt(encrypted, password)

        assertEquals(
            snapshot.copy(records = snapshot.canonicalRecords()),
            (restored as MetadataSnapshotReadResult.Success).snapshot,
        )
    }

    @Test
    fun `fresh entropy never reuses salt nonce or data key`() {
        val codec = testCodec(seed = 11)
        val password = "a sufficiently long password".toCharArray()

        val first = codec.encrypt(snapshot(), password)
        val second = codec.encrypt(snapshot(), password)

        assertFalse(first.contentEquals(second))
        assertTrue(codec.decrypt(first, password) is MetadataSnapshotReadResult.Success)
        assertTrue(codec.decrypt(second, password) is MetadataSnapshotReadResult.Success)
    }

    @Test
    fun `wrong password is rejected without plaintext`() {
        val codec = testCodec()
        val encrypted = codec.encrypt(snapshot(), "correct password phrase".toCharArray())

        assertEquals(
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.AUTHENTICATION_FAILED),
            codec.decrypt(encrypted, "incorrect password text".toCharArray()),
        )
    }

    @Test
    fun `ciphertext manipulation is rejected by authenticated encryption`() {
        val codec = testCodec()
        val password = "correct password phrase".toCharArray()
        val encrypted = codec.encrypt(snapshot(), password)
        encrypted[encrypted.lastIndex - 2] = (encrypted[encrypted.lastIndex - 2].toInt() xor 1).toByte()

        assertEquals(
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.AUTHENTICATION_FAILED),
            codec.decrypt(encrypted, password),
        )
    }

    @Test
    fun `truncated snapshot is malformed and never partially restored`() {
        val codec = testCodec()
        val password = "correct password phrase".toCharArray()
        val encrypted = codec.encrypt(snapshot(), password)

        assertEquals(
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED),
            codec.decrypt(encrypted.copyOf(encrypted.size / 2), password),
        )
    }

    @Test
    fun `unknown envelope version is rejected before key use`() {
        val codec = testCodec()
        val password = "correct password phrase".toCharArray()
        val encrypted = codec.encrypt(snapshot(), password)
        ByteBuffer.wrap(encrypted, 12, 4).putInt(99)

        assertEquals(
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.UNSUPPORTED_FORMAT),
            codec.decrypt(encrypted, password),
        )
    }

    @Test
    fun `future metadata schema decrypts but is not accepted`() {
        val codec = testCodec()
        val password = "correct password phrase".toCharArray()
        val encrypted = codec.encryptUnsupportedSchemaForTest(
            snapshot().copy(schemaVersion = CURRENT_METADATA_SCHEMA_VERSION + 1),
            password,
        )

        assertEquals(
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.UNSUPPORTED_SCHEMA),
            codec.decrypt(encrypted, password),
        )
    }

    @Test
    fun `production policy uses the reviewed PBKDF2 work factor`() {
        assertEquals(600_000, EncryptedMetadataSnapshotCodec.PRODUCTION_PBKDF2_ITERATIONS)
    }

    @Test
    fun `hybrid snapshot opens with local master key and password-only recovery`() {
        val codec = testCodec(seed = 41)
        val password = "independent recovery phrase".toCharArray()
        val setup = codec.createHybridSetup(password)
        val source = snapshot(records = listOf(record("two"), record("one")))

        val encrypted = codec.encryptHybrid(source, setup.masterKey, setup.recoveryMaterial)
        val local = codec.decryptHybridWithMasterKey(encrypted, setup.masterKey)
        val recovered = codec.decrypt(encrypted, password)

        val expected = source.copy(records = source.canonicalRecords())
        assertEquals(expected, (local as MetadataSnapshotReadResult.Success).snapshot)
        assertEquals(expected, (recovered as MetadataSnapshotReadResult.Success).snapshot)
        setup.masterKey.fill(0)
        password.fill('\u0000')
    }

    @Test
    fun `hybrid wrong password and wrong local key fail closed`() {
        val codec = testCodec(seed = 53)
        val setup = codec.createHybridSetup("correct recovery phrase".toCharArray())
        val encrypted = codec.encryptHybrid(snapshot(), setup.masterKey, setup.recoveryMaterial)

        assertEquals(
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.AUTHENTICATION_FAILED),
            codec.decrypt(encrypted, "wrong recovery phrase".toCharArray()),
        )
        val wrongKey = setup.masterKey.copyOf().also { it[0] = (it[0].toInt() xor 1).toByte() }
        assertEquals(
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.AUTHENTICATION_FAILED),
            codec.decryptHybridWithMasterKey(encrypted, wrongKey),
        )
    }

    @Test
    fun `hybrid payload and wrapped keys are authenticated`() {
        val codec = testCodec(seed = 67)
        val setup = codec.createHybridSetup("correct recovery phrase".toCharArray())
        val encrypted = codec.encryptHybrid(snapshot(), setup.masterKey, setup.recoveryMaterial)
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()

        assertEquals(
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.AUTHENTICATION_FAILED),
            codec.decryptHybridWithMasterKey(encrypted, setup.masterKey),
        )
    }

    @Test
    fun `password rotation creates a new recovery series without invalidating old files`() {
        val codec = testCodec(seed = 79)
        val oldPassword = "old recovery password".toCharArray()
        val newPassword = "new recovery password".toCharArray()
        val oldSetup = codec.createHybridSetup(oldPassword)
        val newSetup = codec.createHybridSetup(newPassword)
        val oldBackup = codec.encryptHybrid(snapshot(), oldSetup.masterKey, oldSetup.recoveryMaterial)
        val newBackup = codec.encryptHybrid(snapshot(), newSetup.masterKey, newSetup.recoveryMaterial)

        assertTrue(codec.decrypt(oldBackup, oldPassword) is MetadataSnapshotReadResult.Success)
        assertTrue(codec.decrypt(newBackup, newPassword) is MetadataSnapshotReadResult.Success)
        assertEquals(
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.AUTHENTICATION_FAILED),
            codec.decrypt(oldBackup, newPassword),
        )
        assertFalse(oldSetup.recoveryMaterial.profileId == newSetup.recoveryMaterial.profileId)
    }

    private fun testCodec(seed: Int = 1): EncryptedMetadataSnapshotCodec {
        var next = seed
        return EncryptedMetadataSnapshotCodec(
            policy = MetadataCryptoPolicy(
                pbkdf2Iterations = 10_000,
                minimumAcceptedIterations = 10_000,
            ),
            entropy = SnapshotEntropySource { size ->
                ByteArray(size) { index -> (next + index).toByte() }.also { next += size + 1 }
            },
        )
    }

    companion object {
        private fun snapshot(records: List<MetadataBackupRecord> = listOf(record("one"))) =
            MetadataSnapshot(
                schemaVersion = CURRENT_METADATA_SCHEMA_VERSION,
                createdAtEpochMillis = 1_234,
                sourceInstallationId = "synthetic-installation",
                records = records,
            )

        private fun record(id: String) = MetadataBackupRecord(
            entityType = MetadataEntityType.USER_LABEL,
            entityId = id,
            revision = 2,
            payload = "synthetic-payload-$id",
            mediaIdentity = BackupMediaIdentity(
                mediaUuid = "media-$id",
                volumeName = "external_primary",
                mediaStoreIdAtBackup = 44,
                contentSha256 = "cd".repeat(32),
                status = BackupIdentityStatus.VERIFIED,
            ),
        )
    }
}
