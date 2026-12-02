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
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryStore
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.Base64

sealed interface UserCategorySnapshotResult {
    data class Success(val snapshot: MetadataSnapshot) : UserCategorySnapshotResult

    data object Corrupt : UserCategorySnapshotResult

    data object StorageFailure : UserCategorySnapshotResult
}

/**
 * Exports user-owned categories for encrypted backup. Decisions without a content hash are marked
 * incomplete and require review during restore.
 */
class UserCategorySnapshotService(private val store: UserCategoryStore) {
    fun createSnapshot(
        createdAtEpochMillis: Long,
        sourceInstallationId: String,
        contentHashesByStableKey: Map<String, String> = emptyMap(),
    ): UserCategorySnapshotResult {
        val snapshot = when (val result = store.readAll()) {
            is UserCategoryReadResult.Success -> result.snapshot
            UserCategoryReadResult.Corrupt -> return UserCategorySnapshotResult.Corrupt
            UserCategoryReadResult.Failure -> return UserCategorySnapshotResult.StorageFailure
        }
        return createSnapshot(
            snapshot, createdAtEpochMillis, sourceInstallationId, contentHashesByStableKey,
        )
    }

    fun createSnapshot(
        snapshot: UserCategorySnapshot,
        createdAtEpochMillis: Long,
        sourceInstallationId: String,
        contentHashesByStableKey: Map<String, String> = emptyMap(),
    ): UserCategorySnapshotResult {
        return try {
            UserCategorySnapshotResult.Success(
                MetadataSnapshot(
                    schemaVersion = CURRENT_METADATA_SCHEMA_VERSION,
                    createdAtEpochMillis = createdAtEpochMillis,
                    sourceInstallationId = sourceInstallationId,
                    records = snapshot.categories.map(UserCategoryMetadataMapper::categoryRecord) +
                        snapshot.decisions.map { decision ->
                            UserCategoryMetadataMapper.decisionRecord(
                                decision,
                                contentHashesByStableKey[decision.media.stableKey],
                            )
                        },
                ),
            )
        } catch (_: RuntimeException) {
            UserCategorySnapshotResult.Corrupt
        }
    }
}

internal object UserCategoryMetadataMapper {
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

    fun decisionRecord(decision: CategoryDecision, contentSha256: String?) = MetadataBackupRecord(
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
            mediaUuid = contentSha256?.let { "sha256:$it" }
                ?: "unresolved:${decision.media.volumeName}:${decision.media.mediaStoreId}",
            volumeName = decision.media.volumeName,
            mediaStoreIdAtBackup = decision.media.mediaStoreId,
            contentSha256 = contentSha256,
            status = if (contentSha256 == null) {
                BackupIdentityStatus.INCOMPLETE_IDENTITY
            } else {
                BackupIdentityStatus.VERIFIED
            },
        ),
    )

    fun decodeCategory(record: MetadataBackupRecord): UserCategory = decode(record.payload) {
        require(readInt() == FORMAT_VERSION)
        val category = UserCategory(
            id = io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId(readUTF()),
            displayName = readUTF(),
            normalizedName = readUTF(),
            createdAtEpochMillis = readLong(),
            updatedAtEpochMillis = readLong(),
            revision = record.revision,
        )
        require(category.id.value == record.entityId)
        require(category.revision == record.revision)
        category
    }

    fun decodeDecision(record: MetadataBackupRecord): CategoryDecision = decode(record.payload) {
        require(readInt() == FORMAT_VERSION)
        val decision = CategoryDecision(
            categoryId = io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId(readUTF()),
            media = io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity(
                volumeName = readUTF(),
                mediaStoreId = readLong(),
                contentUri = readUTF(),
                kind = enumValueOf(readUTF()),
                modifiedEpochSeconds = readLong(),
                sizeBytes = readLong(),
            ),
            kind = enumValueOf(readUTF()),
            evidenceVectorSpaceId = if (readBoolean()) readUTF() else null,
            createdAtEpochMillis = readLong(),
            updatedAtEpochMillis = readLong(),
            revision = record.revision,
        )
        require(
            record.entityId == listOf(
                decision.categoryId.value,
                decision.media.volumeName,
                decision.media.mediaStoreId.toString(),
            ).joinToString("/"),
        )
        require(record.revision == decision.revision)
        record.mediaIdentity?.let { identity ->
            require(identity.volumeName == decision.media.volumeName)
            require(identity.mediaStoreIdAtBackup == decision.media.mediaStoreId)
        } ?: error("Category decision backup is missing media identity")
        decision
    }

    private fun encode(write: DataOutputStream.() -> Unit): String =
        ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output -> output.write() }
            Base64.getEncoder().encodeToString(bytes.toByteArray())
        }

    private fun <T> decode(payload: String, read: DataInputStream.() -> T): T {
        val bytes = Base64.getDecoder().decode(payload)
        return DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            val value = input.run(read)
            require(input.available() == 0) { "Trailing category backup payload" }
            value
        }
    }

    private const val FORMAT_VERSION = 1
}
