package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.BackupIdentityStatus
import io.github.kurdojotaro.picadoosh.core.contracts.BackupMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.CURRENT_METADATA_SCHEMA_VERSION
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataEntityType
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryStore
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.Base64

sealed interface UserCategorySnapshotResult {
    data class Success(val snapshot: MetadataSnapshot) : UserCategorySnapshotResult

    data object Corrupt : UserCategorySnapshotResult

    data object StorageFailure : UserCategorySnapshotResult
}

/**
 * Exports user-owned categories into the existing encrypted metadata snapshot contract. Restore is
 * intentionally not automatic: category decisions lack a content hash and are marked incomplete,
 * so the shared restore coordinator requires human review instead of rebinding by MediaStore ID.
 */
class UserCategorySnapshotService(private val store: UserCategoryStore) {
    fun createSnapshot(
        createdAtEpochMillis: Long,
        sourceInstallationId: String,
    ): UserCategorySnapshotResult {
        val snapshot = when (val result = store.readAll()) {
            is UserCategoryReadResult.Success -> result.snapshot
            UserCategoryReadResult.Corrupt -> return UserCategorySnapshotResult.Corrupt
            UserCategoryReadResult.Failure -> return UserCategorySnapshotResult.StorageFailure
        }
        return try {
            UserCategorySnapshotResult.Success(
                MetadataSnapshot(
                    schemaVersion = CURRENT_METADATA_SCHEMA_VERSION,
                    createdAtEpochMillis = createdAtEpochMillis,
                    sourceInstallationId = sourceInstallationId,
                    records = snapshot.categories.map(UserCategoryMetadataMapper::categoryRecord) +
                        snapshot.decisions.map(UserCategoryMetadataMapper::decisionRecord),
                ),
            )
        } catch (_: RuntimeException) {
            UserCategorySnapshotResult.Corrupt
        }
    }
}

private object UserCategoryMetadataMapper {
    fun categoryRecord(category: UserCategory) = MetadataBackupRecord(
        entityType = MetadataEntityType.CATEGORY,
        entityId = category.id.value,
        revision = category.revision,
        payload = encode {
            writeInt(FORMAT_VERSION)
            writeUTF(category.id.value)
            writeUTF(category.displayName)
            writeUTF(category.normalizedName)
            writeLong(category.createdAtEpochMillis)
            writeLong(category.updatedAtEpochMillis)
        },
    )

    fun decisionRecord(decision: CategoryDecision) = MetadataBackupRecord(
        entityType = MetadataEntityType.USER_LABEL,
        entityId = listOf(
            decision.categoryId.value,
            decision.media.volumeName,
            decision.media.mediaStoreId.toString(),
        ).joinToString("/"),
        revision = decision.revision,
        payload = encode {
            writeInt(FORMAT_VERSION)
            writeUTF(decision.categoryId.value)
            writeUTF(decision.media.volumeName)
            writeLong(decision.media.mediaStoreId)
            writeUTF(decision.media.contentUri)
            writeUTF(decision.media.kind.name)
            writeLong(decision.media.modifiedEpochSeconds)
            writeLong(decision.media.sizeBytes)
            writeUTF(decision.kind.name)
            writeBoolean(decision.evidenceVectorSpaceId != null)
            decision.evidenceVectorSpaceId?.let(::writeUTF)
            writeLong(decision.createdAtEpochMillis)
            writeLong(decision.updatedAtEpochMillis)
        },
        mediaIdentity = BackupMediaIdentity(
            mediaUuid = "unresolved:${decision.media.volumeName}:${decision.media.mediaStoreId}",
            volumeName = decision.media.volumeName,
            mediaStoreIdAtBackup = decision.media.mediaStoreId,
            contentSha256 = null,
            status = BackupIdentityStatus.INCOMPLETE_IDENTITY,
        ),
    )

    private fun encode(write: DataOutputStream.() -> Unit): String =
        ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output -> output.write() }
            Base64.getEncoder().encodeToString(bytes.toByteArray())
        }

    private const val FORMAT_VERSION = 1
}
