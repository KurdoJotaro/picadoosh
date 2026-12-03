package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomaticBackupContractTest {
    @Test
    fun `disabled backup is never reported late`() {
        assertFalse(AutomaticBackupStatusSnapshot().isLate(10L * DAY))
    }

    @Test
    fun `enabled backup becomes late from the last real completion`() {
        val status = AutomaticBackupStatusSnapshot(
            enabled = true,
            runState = AutomaticBackupRunState.SUCCEEDED,
            scheduledAtEpochMillis = DAY,
            lastCompletedAtEpochMillis = 2L * DAY,
        )

        assertFalse(status.isLate(3L * DAY))
        assertTrue(status.isLate(5L * DAY))
    }

    @Test
    fun `retention never prunes another password profile active file or last good`() {
        val profile = "AA".repeat(32)
        val other = "BB".repeat(32)
        val records = buildList {
            repeat(7) { index ->
                add(record("op$index", profile, (index + 1L) * DAY, BackupCheckpointKind.IMPORTANT_OPERATION))
            }
            add(record("other", other, DAY, BackupCheckpointKind.IMPORTANT_OPERATION))
        }

        val candidates = AutomaticBackupRetention.deletionCandidates(
            records = records,
            activeProfileId = profile,
            nowEpochMillis = 10L * DAY,
            activeBackupId = "op0",
            lastKnownGoodBackupId = "op1",
        )

        assertFalse("other" in candidates)
        assertFalse("op0" in candidates)
        assertFalse("op1" in candidates)
        assertTrue("op2" in candidates)
    }

    private fun record(
        id: String,
        profile: String,
        completed: Long,
        kind: BackupCheckpointKind,
    ) = OwnedVerifiedBackup(
        backupId = id,
        documentUri = "content://synthetic/$id",
        profileId = profile,
        sha256 = "CC".repeat(32),
        completedAtEpochMillis = completed,
        kinds = setOf(kind),
    )

    private companion object {
        const val DAY = 24L * 60L * 60L * 1_000L
    }
}
