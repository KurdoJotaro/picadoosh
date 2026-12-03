package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupRunState
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupStatusSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.BackupCheckpointKind
import io.github.kurdojotaro.picadoosh.core.contracts.OwnedVerifiedBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutomaticBackupStateCodecTest {
    @Test
    fun `profile state round trips with verified ownership and status`() {
        val state = state()

        assertEquals(state, AutomaticBackupStateCodec.decode(AutomaticBackupStateCodec.encode(state)))
    }

    @Test
    fun `truncated or future state fails closed`() {
        val encoded = AutomaticBackupStateCodec.encode(state())
        assertNull(AutomaticBackupStateCodec.decode(encoded.copyOf(encoded.size / 2)))
        encoded[3] = 2
        assertNull(AutomaticBackupStateCodec.decode(encoded))
    }

    private fun state(): AutomaticBackupProfileState {
        val profile = "AA".repeat(32)
        val backup = OwnedVerifiedBackup(
            backupId = "backup-1",
            documentUri = "content://synthetic/backup-1",
            profileId = profile,
            sha256 = "BB".repeat(32),
            completedAtEpochMillis = 1234,
            kinds = setOf(BackupCheckpointKind.DAILY, BackupCheckpointKind.WEEKLY),
        )
        return AutomaticBackupProfileState(
            treeUri = "content://synthetic/tree/root",
            recoveryMaterial = HybridRecoveryMaterial(
                kdfId = EncryptedMetadataSnapshotCodec.KDF_ID,
                iterations = EncryptedMetadataSnapshotCodec.PRODUCTION_PBKDF2_ITERATIONS,
                salt = ByteArray(16) { 1 },
                nonce = ByteArray(12) { 2 },
                wrappedMasterKey = ByteArray(48) { 3 },
            ),
            sealedLocalMasterKey = SealedLocalBackupKey(
                nonce = ByteArray(12) { 4 },
                ciphertext = ByteArray(48) { 5 },
            ),
            verifiedBackups = listOf(backup),
            lastKnownGoodBackupId = backup.backupId,
            status = AutomaticBackupStatusSnapshot(
                enabled = true,
                runState = AutomaticBackupRunState.SUCCEEDED,
                scheduledAtEpochMillis = 1000,
                lastCompletedAtEpochMillis = 1234,
            ),
        )
    }
}
