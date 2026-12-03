package io.github.kurdojotaro.picadoosh.core.contracts

enum class AutomaticBackupTrigger {
    IMPORTANT_OPERATION,
    DAILY,
}

enum class AutomaticBackupRunState {
    DISABLED,
    READY,
    PENDING,
    RUNNING,
    SUCCEEDED,
    FAILED,
    TARGET_PERMISSION_LOST,
    KEY_UNAVAILABLE,
}

data class AutomaticBackupStatusSnapshot(
    val enabled: Boolean = false,
    val runState: AutomaticBackupRunState = AutomaticBackupRunState.DISABLED,
    val scheduledAtEpochMillis: Long? = null,
    val lastCompletedAtEpochMillis: Long? = null,
    val lastFailedAtEpochMillis: Long? = null,
    val lastFailureCode: String? = null,
) {
    init {
        require(scheduledAtEpochMillis == null || scheduledAtEpochMillis >= 0)
        require(lastCompletedAtEpochMillis == null || lastCompletedAtEpochMillis >= 0)
        require(lastFailedAtEpochMillis == null || lastFailedAtEpochMillis >= 0)
        require(lastFailureCode == null || lastFailureCode.matches(FAILURE_CODE))
        require(enabled || runState == AutomaticBackupRunState.DISABLED)
    }

    fun isLate(nowEpochMillis: Long, lateAfterMillis: Long = DEFAULT_LATE_AFTER_MILLIS): Boolean {
        require(nowEpochMillis >= 0)
        require(lateAfterMillis > 0)
        if (!enabled) return false
        val reference = lastCompletedAtEpochMillis ?: scheduledAtEpochMillis ?: return false
        return nowEpochMillis - reference > lateAfterMillis
    }

    companion object {
        const val DEFAULT_LATE_AFTER_MILLIS = 48L * 60L * 60L * 1_000L
        private val FAILURE_CODE = Regex("[A-Z0-9_]{1,64}")
    }
}

data class OwnedVerifiedBackup(
    val backupId: String,
    val documentUri: String,
    val profileId: String,
    val sha256: String,
    val completedAtEpochMillis: Long,
    val kinds: Set<BackupCheckpointKind>,
) {
    init {
        require(backupId.matches(SAFE_ID))
        require(documentUri.startsWith("content://"))
        require(profileId.matches(SHA_256))
        require(sha256.matches(SHA_256))
        require(completedAtEpochMillis >= 0)
        require(kinds.isNotEmpty())
    }

    companion object {
        private val SAFE_ID = Regex("[A-Za-z0-9_-]{1,96}")
        private val SHA_256 = Regex("[A-F0-9]{64}")
    }
}

/**
 * Produces safe prune candidates only from the active recovery profile's verified ownership
 * registry. Callers must re-read, authenticate and digest-check every candidate before deletion.
 */
object AutomaticBackupRetention {
    fun deletionCandidates(
        records: List<OwnedVerifiedBackup>,
        activeProfileId: String,
        nowEpochMillis: Long,
        activeBackupId: String?,
        lastKnownGoodBackupId: String?,
    ): Set<String> {
        val activeProfile = records.filter { it.profileId == activeProfileId }
        val checkpoints = activeProfile.flatMap { record ->
            record.kinds.map { kind ->
                VerifiedBackupCheckpoint(record.backupId, record.completedAtEpochMillis, kind)
            }
        }
        val retained = BackupRetentionPlanner.retainedIds(checkpoints, nowEpochMillis) +
            listOfNotNull(activeBackupId, lastKnownGoodBackupId)
        return activeProfile.asSequence()
            .map { it.backupId }
            .filterNot(retained::contains)
            .toSet()
    }
}
