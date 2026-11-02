package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Test

class BackupRetentionContractTest {
    @Test
    fun `retention keeps three operations seven daily and four weekly checkpoints`() {
        val now = 35L * DAY
        val operations = (0..4).map { index -> checkpoint("op-$index", now - index, BackupCheckpointKind.IMPORTANT_OPERATION) }
        val daily = (0..8).map { index -> checkpoint("day-$index", now - index * DAY, BackupCheckpointKind.DAILY) }
        val weekly = (0..5).map { index -> checkpoint("week-$index", now - index * WEEK, BackupCheckpointKind.WEEKLY) }

        val retained = BackupRetentionPlanner.retainedIds(operations + daily + weekly, now)

        assertEquals((0..2).map { "op-$it" }.toSet(), retained.filter { it.startsWith("op-") }.toSet())
        assertEquals((0..6).map { "day-$it" }.toSet(), retained.filter { it.startsWith("day-") }.toSet())
        assertEquals((0..3).map { "week-$it" }.toSet(), retained.filter { it.startsWith("week-") }.toSet())
    }

    @Test
    fun `future and duplicate-day checkpoints are not promoted incorrectly`() {
        val now = 10L * DAY
        val older = checkpoint("older", now - 100, BackupCheckpointKind.DAILY)
        val newer = checkpoint("newer", now - 10, BackupCheckpointKind.DAILY)
        val future = checkpoint("future", now + 1, BackupCheckpointKind.DAILY)

        assertEquals(
            setOf("newer"),
            BackupRetentionPlanner.retainedIds(listOf(older, newer, future), now),
        )
    }

    companion object {
        private const val DAY = 24L * 60 * 60 * 1_000
        private const val WEEK = 7 * DAY

        private fun checkpoint(id: String, time: Long, kind: BackupCheckpointKind) =
            VerifiedBackupCheckpoint(id, time, kind)
    }
}
