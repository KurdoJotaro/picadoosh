package io.github.kurdojotaro.picadoosh.core.contracts

enum class BackupCheckpointKind {
    IMPORTANT_OPERATION,
    DAILY,
    WEEKLY,
}

data class VerifiedBackupCheckpoint(
    val backupId: String,
    val completedAtEpochMillis: Long,
    val kind: BackupCheckpointKind,
) {
    init {
        require(backupId.isNotBlank())
        require(completedAtEpochMillis >= 0)
    }
}

/** Selects retention candidates only; callers must never delete an unverified/active file. */
object BackupRetentionPlanner {
    fun retainedIds(
        checkpoints: List<VerifiedBackupCheckpoint>,
        nowEpochMillis: Long,
    ): Set<String> {
        require(nowEpochMillis >= 0)
        val valid = checkpoints.filter { it.completedAtEpochMillis <= nowEpochMillis }
        val operationIds = valid
            .filter { it.kind == BackupCheckpointKind.IMPORTANT_OPERATION }
            .sortedByDescending { it.completedAtEpochMillis }
            .take(3)
            .map { it.backupId }
        val currentDay = nowEpochMillis.floorBucket(DAY_MILLIS)
        val dailyIds = valid
            .filter { it.kind == BackupCheckpointKind.DAILY }
            .filter { currentDay - it.completedAtEpochMillis.floorBucket(DAY_MILLIS) in 0..6 }
            .groupBy { it.completedAtEpochMillis.floorBucket(DAY_MILLIS) }
            .values
            .mapNotNull { day -> day.maxByOrNull { it.completedAtEpochMillis }?.backupId }
        val currentWeek = nowEpochMillis.floorBucket(WEEK_MILLIS)
        val weeklyIds = valid
            .filter { it.kind == BackupCheckpointKind.WEEKLY }
            .filter { currentWeek - it.completedAtEpochMillis.floorBucket(WEEK_MILLIS) in 0..3 }
            .groupBy { it.completedAtEpochMillis.floorBucket(WEEK_MILLIS) }
            .values
            .mapNotNull { week -> week.maxByOrNull { it.completedAtEpochMillis }?.backupId }
        return (operationIds + dailyIds + weeklyIds).toSet()
    }
}

private fun Long.floorBucket(size: Long): Long = this / size

private const val DAY_MILLIS = 24L * 60 * 60 * 1_000
private const val WEEK_MILLIS = 7 * DAY_MILLIS
