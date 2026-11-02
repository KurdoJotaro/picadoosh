package io.github.kurdojotaro.picadoosh.core.contracts

const val CURRENT_METADATA_SCHEMA_VERSION = 1

enum class MetadataEntityType {
    MOVE_JOURNAL,
    USER_LABEL,
    CATEGORY,
    SETTING,
}

enum class BackupIdentityStatus {
    VERIFIED,
    INCOMPLETE_IDENTITY,
    AMBIGUOUS,
    CHANGED,
}

data class BackupMediaIdentity(
    val mediaUuid: String,
    val volumeName: String,
    val mediaStoreIdAtBackup: Long?,
    val contentSha256: String?,
    val status: BackupIdentityStatus,
) {
    init {
        require(mediaUuid.isNotBlank()) { "Media UUID must not be blank" }
        require(volumeName.isNotBlank()) { "Media volume must not be blank" }
        require(mediaStoreIdAtBackup == null || mediaStoreIdAtBackup >= 0)
        require(contentSha256 == null || contentSha256.matches(SHA_256_PATTERN))
        require((status == BackupIdentityStatus.VERIFIED) == (contentSha256 != null)) {
            "Verified media identity requires exactly one SHA-256 proof"
        }
    }
}

/** Canonical application metadata. Payload is UTF-8 text, never media bytes or a password. */
data class MetadataBackupRecord(
    val entityType: MetadataEntityType,
    val entityId: String,
    val revision: Long,
    val payload: String,
    val mediaIdentity: BackupMediaIdentity? = null,
) {
    init {
        require(entityId.isNotBlank()) { "Metadata entity id must not be blank" }
        require(revision >= 0) { "Metadata revision must not be negative" }
        require(payload.length <= MAX_METADATA_PAYLOAD_CHARS) { "Metadata payload is too large" }
    }
}

data class MetadataSnapshot(
    val schemaVersion: Int,
    val createdAtEpochMillis: Long,
    val sourceInstallationId: String,
    val records: List<MetadataBackupRecord>,
) {
    init {
        require(schemaVersion > 0) { "Metadata schema version must be positive" }
        require(createdAtEpochMillis >= 0) { "Snapshot time must not be negative" }
        require(sourceInstallationId.isNotBlank()) { "Source installation id must not be blank" }
        require(records.size <= MAX_METADATA_RECORDS) { "Snapshot contains too many records" }
        require(records.map { it.entityType to it.entityId }.distinct().size == records.size) {
            "Snapshot cannot contain duplicate entity identities"
        }
    }

    fun canonicalRecords(): List<MetadataBackupRecord> = records.sortedWith(
        compareBy<MetadataBackupRecord> { it.entityType.name }.thenBy { it.entityId },
    )
}

enum class MetadataSnapshotIssue {
    UNSUPPORTED_FORMAT,
    UNSUPPORTED_SCHEMA,
    MALFORMED,
    AUTHENTICATION_FAILED,
    MISSING_FILE,
    IO_FAILURE,
}

sealed interface MetadataSnapshotReadResult {
    data class Success(val snapshot: MetadataSnapshot) : MetadataSnapshotReadResult

    data class Rejected(val issue: MetadataSnapshotIssue) : MetadataSnapshotReadResult
}

enum class MetadataRestoreDisposition {
    READY,
    NO_CHANGES,
    CONFLICT,
    REVIEW_NEEDED,
    INVALID_SNAPSHOT,
}

data class MetadataRestorePreview(
    val disposition: MetadataRestoreDisposition,
    val currentRecordCount: Int,
    val incomingRecordCount: Int,
    val conflictEntityIds: List<String> = emptyList(),
    val reviewEntityIds: List<String> = emptyList(),
)

sealed interface MetadataStoreReadResult {
    data class Success(val records: List<MetadataBackupRecord>) : MetadataStoreReadResult

    data object Failure : MetadataStoreReadResult
}

sealed interface MetadataStoreReplaceResult {
    data object Applied : MetadataStoreReplaceResult

    data object NoChanges : MetadataStoreReplaceResult

    data object Conflict : MetadataStoreReplaceResult

    data object Failure : MetadataStoreReplaceResult
}

/** Implementations must compare and replace in one storage transaction. */
interface AtomicMetadataRestoreStore {
    fun readAll(): MetadataStoreReadResult

    fun replaceAllAtomically(
        expectedCurrent: List<MetadataBackupRecord>,
        replacement: List<MetadataBackupRecord>,
    ): MetadataStoreReplaceResult
}

sealed interface MetadataRestoreResult {
    data object Applied : MetadataRestoreResult

    data object NoChanges : MetadataRestoreResult

    data object UserConfirmationRequired : MetadataRestoreResult

    data class Rejected(val disposition: MetadataRestoreDisposition) : MetadataRestoreResult

    data object StorageFailure : MetadataRestoreResult
}

class MetadataRestoreCoordinator(
    private val store: AtomicMetadataRestoreStore,
) {
    fun preview(snapshot: MetadataSnapshot): MetadataRestorePreview {
        if (snapshot.schemaVersion != CURRENT_METADATA_SCHEMA_VERSION) {
            return MetadataRestorePreview(
                disposition = MetadataRestoreDisposition.INVALID_SNAPSHOT,
                currentRecordCount = 0,
                incomingRecordCount = snapshot.records.size,
            )
        }
        val incoming = snapshot.canonicalRecords()
        val reviewIds = incoming.filter { record ->
            record.mediaIdentity?.status != null &&
                record.mediaIdentity.status != BackupIdentityStatus.VERIFIED
        }.map { it.entityId }
        val current = when (val read = store.readAll()) {
            is MetadataStoreReadResult.Success -> read.records.sortedRecords()
            MetadataStoreReadResult.Failure -> return MetadataRestorePreview(
                disposition = MetadataRestoreDisposition.INVALID_SNAPSHOT,
                currentRecordCount = 0,
                incomingRecordCount = incoming.size,
            )
        }
        if (reviewIds.isNotEmpty()) {
            return MetadataRestorePreview(
                disposition = MetadataRestoreDisposition.REVIEW_NEEDED,
                currentRecordCount = current.size,
                incomingRecordCount = incoming.size,
                reviewEntityIds = reviewIds,
            )
        }
        if (current == incoming) {
            return MetadataRestorePreview(
                disposition = MetadataRestoreDisposition.NO_CHANGES,
                currentRecordCount = current.size,
                incomingRecordCount = incoming.size,
            )
        }
        if (current.isNotEmpty()) {
            val incomingById = incoming.associateBy { it.entityType to it.entityId }
            val conflicts = current.filter { existing ->
                incomingById[existing.entityType to existing.entityId] != existing
            }.map { it.entityId }
            return MetadataRestorePreview(
                disposition = MetadataRestoreDisposition.CONFLICT,
                currentRecordCount = current.size,
                incomingRecordCount = incoming.size,
                conflictEntityIds = conflicts.ifEmpty { current.map { it.entityId } },
            )
        }
        return MetadataRestorePreview(
            disposition = MetadataRestoreDisposition.READY,
            currentRecordCount = 0,
            incomingRecordCount = incoming.size,
        )
    }

    fun restore(snapshot: MetadataSnapshot, userConfirmed: Boolean): MetadataRestoreResult {
        val preview = preview(snapshot)
        return when (preview.disposition) {
            MetadataRestoreDisposition.NO_CHANGES -> MetadataRestoreResult.NoChanges
            MetadataRestoreDisposition.READY -> {
                if (!userConfirmed) return MetadataRestoreResult.UserConfirmationRequired
                val current = when (val read = store.readAll()) {
                    is MetadataStoreReadResult.Success -> read.records.sortedRecords()
                    MetadataStoreReadResult.Failure -> return MetadataRestoreResult.StorageFailure
                }
                when (
                    store.replaceAllAtomically(
                        expectedCurrent = current,
                        replacement = snapshot.canonicalRecords(),
                    )
                ) {
                    MetadataStoreReplaceResult.Applied -> MetadataRestoreResult.Applied
                    MetadataStoreReplaceResult.NoChanges -> MetadataRestoreResult.NoChanges
                    MetadataStoreReplaceResult.Conflict -> MetadataRestoreResult.Rejected(
                        MetadataRestoreDisposition.CONFLICT,
                    )
                    MetadataStoreReplaceResult.Failure -> MetadataRestoreResult.StorageFailure
                }
            }
            MetadataRestoreDisposition.CONFLICT,
            MetadataRestoreDisposition.REVIEW_NEEDED,
            MetadataRestoreDisposition.INVALID_SNAPSHOT,
            -> MetadataRestoreResult.Rejected(preview.disposition)
        }
    }
}

private fun List<MetadataBackupRecord>.sortedRecords(): List<MetadataBackupRecord> = sortedWith(
    compareBy<MetadataBackupRecord> { it.entityType.name }.thenBy { it.entityId },
)

private val SHA_256_PATTERN = Regex("[0-9a-fA-F]{64}")
private const val MAX_METADATA_RECORDS = 100_000
private const val MAX_METADATA_PAYLOAD_CHARS = 4 * 1024 * 1024
