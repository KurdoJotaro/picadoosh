package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.AtomicMetadataRestoreStore
import io.github.kurdojotaro.picadoosh.core.contracts.BackupIdentityStatus
import io.github.kurdojotaro.picadoosh.core.contracts.BackupMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.CURRENT_METADATA_SCHEMA_VERSION
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreListResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaStoreVolumeSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataEntityType
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataStoreReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataStoreReplaceResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveCheckEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveEvidenceOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveFailureReason
import io.github.kurdojotaro.picadoosh.core.contracts.MoveFingerprintVerification
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemPhase
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalAtomicRestoreResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalAtomicRestoreTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecordValidator
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalStore
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationLink
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MovePreconditions
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetOptionId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveUnknownReason
import io.github.kurdojotaro.picadoosh.core.contracts.PostUpdateResolution
import io.github.kurdojotaro.picadoosh.core.contracts.SafeMoveRequest
import io.github.kurdojotaro.picadoosh.core.contracts.UpdateInvocationObservation
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64

sealed interface MoveJournalSnapshotResult {
    data class Success(val snapshot: MetadataSnapshot) : MoveJournalSnapshotResult

    data object Corrupt : MoveJournalSnapshotResult

    data object StorageFailure : MoveJournalSnapshotResult
}

class MoveJournalSnapshotService(
    private val journalStore: MoveJournalStore,
) {
    fun createSnapshot(
        createdAtEpochMillis: Long,
        sourceInstallationId: String,
    ): MoveJournalSnapshotResult {
        val records = when (val result = journalStore.readAll()) {
            is JournalStoreListResult.Found -> result.records
            JournalStoreListResult.Corrupt -> return MoveJournalSnapshotResult.Corrupt
            JournalStoreListResult.Failure -> return MoveJournalSnapshotResult.StorageFailure
        }
        return try {
            val metadataRecords = records.map(MoveJournalMetadataMapper::toMetadataRecord)
            MoveJournalSnapshotResult.Success(
                MetadataSnapshot(
                    schemaVersion = CURRENT_METADATA_SCHEMA_VERSION,
                    createdAtEpochMillis = createdAtEpochMillis,
                    sourceInstallationId = sourceInstallationId,
                    records = metadataRecords,
                ),
            )
        } catch (_: RuntimeException) {
            MoveJournalSnapshotResult.Corrupt
        }
    }
}

class MoveJournalMetadataRestoreStore(
    private val journalStore: MoveJournalStore,
    private val restoreTarget: MoveJournalAtomicRestoreTarget,
) : AtomicMetadataRestoreStore {
    override fun readAll(): MetadataStoreReadResult = when (val result = journalStore.readAll()) {
        is JournalStoreListResult.Found -> try {
            MetadataStoreReadResult.Success(
                result.records.map(MoveJournalMetadataMapper::toMetadataRecord),
            )
        } catch (_: RuntimeException) {
            MetadataStoreReadResult.Failure
        }
        JournalStoreListResult.Corrupt,
        JournalStoreListResult.Failure,
        -> MetadataStoreReadResult.Failure
    }

    override fun replaceAllAtomically(
        expectedCurrent: List<MetadataBackupRecord>,
        replacement: List<MetadataBackupRecord>,
    ): MetadataStoreReplaceResult {
        val expected = expectedCurrent.decodeJournalRecords() ?: return MetadataStoreReplaceResult.Failure
        val restored = replacement.decodeJournalRecords() ?: return MetadataStoreReplaceResult.Failure
        return when (restoreTarget.restoreAllAtomically(expected, restored)) {
            MoveJournalAtomicRestoreResult.Applied -> MetadataStoreReplaceResult.Applied
            MoveJournalAtomicRestoreResult.NoChanges -> MetadataStoreReplaceResult.NoChanges
            MoveJournalAtomicRestoreResult.Conflict -> MetadataStoreReplaceResult.Conflict
            MoveJournalAtomicRestoreResult.Failure -> MetadataStoreReplaceResult.Failure
        }
    }
}

private fun List<MetadataBackupRecord>.decodeJournalRecords(): List<MoveJournalRecord>? {
    return try {
        if (any { it.entityType != MetadataEntityType.MOVE_JOURNAL }) return null
        map { metadata ->
            val record = MoveJournalPortableCodec.decode(metadata.payload)
            if (
                metadata.entityId != record.scope.portableId() ||
                metadata.revision != record.recordVersion
            ) {
                return null
            }
            record
        }
    } catch (_: RuntimeException) {
        null
    }
}

internal object MoveJournalMetadataMapper {
    fun decodeHistory(metadata: MetadataBackupRecord): MoveJournalRecord {
        val record = MoveJournalPortableCodec.decode(metadata.payload)
        require(toMetadataRecord(record) == metadata)
        return record
    }

    fun fromHistoryPayload(payload: String): MetadataBackupRecord =
        toMetadataRecord(MoveJournalPortableCodec.decode(payload))

    fun toMetadataRecord(record: MoveJournalRecord): MetadataBackupRecord {
        MoveJournalRecordValidator.validate(record)
        val approval = record.approvalEvidence
        val fingerprint = approval?.syntheticContentSha256
        val verified = fingerprint != null &&
            approval.syntheticFingerprintVerified == true
        return MetadataBackupRecord(
            entityType = MetadataEntityType.MOVE_JOURNAL,
            entityId = record.scope.portableId(),
            revision = record.recordVersion,
            payload = MoveJournalPortableCodec.encode(record),
            mediaIdentity = BackupMediaIdentity(
                mediaUuid = record.scope.itemId.value,
                volumeName = record.request.source.volumeName,
                mediaStoreIdAtBackup = record.request.source.mediaStoreId,
                contentSha256 = fingerprint.takeIf { verified },
                status = if (verified) {
                    BackupIdentityStatus.VERIFIED
                } else {
                    BackupIdentityStatus.INCOMPLETE_IDENTITY
                },
            ),
        )
    }
}

private fun io.github.kurdojotaro.picadoosh.core.contracts.MoveScope.portableId(): String =
    "${operationId.value}/${itemId.value}"

internal object MoveJournalPortableCodec {
    private const val FORMAT_VERSION = 1
    private const val MAX_ENCODED_BYTES = 2 * 1024 * 1024
    private const val MAX_STRING_BYTES = 1024 * 1024

    fun encode(record: MoveJournalRecord): String {
        MoveJournalRecordValidator.validate(record)
        val bytes = ByteArrayOutputStream().use { buffer ->
            DataOutputStream(buffer).use { output ->
                output.writeInt(FORMAT_VERSION)
                output.writeRequest(record.request)
                output.writeApprovalEvidence(record.approvalEvidence)
                output.writeCheckEvidence(record.preflightEvidence)
                output.writeCheckEvidence(record.postflightEvidence)
                output.writeEnum(record.phase)
                output.writeEnum(record.itemOutcome)
                output.writeEnum(record.operationOutcome)
                output.writeNullableBoolean(record.userApproved)
                output.writeNullableLong(record.userApprovalAtEpochMillis)
                output.writeNullableBoolean(record.writeAuthorized)
                output.writeNullableLong(record.writeAuthorizationAtEpochMillis)
                output.writePreconditions(record.checkedPreconditions)
                output.writeNullableLong(record.preconditionsCheckedAtEpochMillis)
                output.writeNullableLong(record.journalPersistedAtEpochMillis)
                output.writeNullableLong(record.journalPersistenceFailedAtEpochMillis)
                output.writeNullableLong(record.updateDispatchedAtEpochMillis)
                output.writeNullableEnum(record.updateInvocationObservation)
                output.writeNullableInt(record.updateAffectedRows)
                output.writeNullableLong(record.updateInvocationObservedAtEpochMillis)
                output.writeNullableEnum(record.postUpdateResolution)
                output.writeNullableLong(record.postUpdateResolvedAtEpochMillis)
                output.writeNullableEnum(record.failureReason)
                output.writeNullableEnum(record.unknownReason)
                output.writeLong(record.createdAtEpochMillis)
                output.writeLong(record.updatedAtEpochMillis)
                output.writeString(record.lastProcessSessionId)
                output.writeLong(record.recordVersion)
            }
            buffer.toByteArray()
        }
        require(bytes.size <= MAX_ENCODED_BYTES)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun decode(encoded: String): MoveJournalRecord {
        val bytes = Base64.getDecoder().decode(encoded)
        require(bytes.size <= MAX_ENCODED_BYTES)
        val record = DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            require(input.readInt() == FORMAT_VERSION)
            val request = input.readRequest()
            MoveJournalRecord(
                request = request,
                approvalEvidence = input.readApprovalEvidence(request),
                preflightEvidence = input.readCheckEvidence(request.scope),
                postflightEvidence = input.readCheckEvidence(request.scope),
                phase = input.readEnum(),
                itemOutcome = input.readEnum(),
                operationOutcome = input.readEnum(),
                userApproved = input.readNullableBoolean(),
                userApprovalAtEpochMillis = input.readNullableLong(),
                writeAuthorized = input.readNullableBoolean(),
                writeAuthorizationAtEpochMillis = input.readNullableLong(),
                checkedPreconditions = input.readPreconditions(),
                preconditionsCheckedAtEpochMillis = input.readNullableLong(),
                journalPersistedAtEpochMillis = input.readNullableLong(),
                journalPersistenceFailedAtEpochMillis = input.readNullableLong(),
                updateDispatchedAtEpochMillis = input.readNullableLong(),
                updateInvocationObservation = input.readNullableEnum<UpdateInvocationObservation>(),
                updateAffectedRows = input.readNullableInt(),
                updateInvocationObservedAtEpochMillis = input.readNullableLong(),
                postUpdateResolution = input.readNullableEnum<PostUpdateResolution>(),
                postUpdateResolvedAtEpochMillis = input.readNullableLong(),
                failureReason = input.readNullableEnum<MoveFailureReason>(),
                unknownReason = input.readNullableEnum<MoveUnknownReason>(),
                createdAtEpochMillis = input.readLong(),
                updatedAtEpochMillis = input.readLong(),
                lastProcessSessionId = input.readString(),
                recordVersion = input.readLong(),
            ).also {
                require(input.available() == 0)
            }
        }
        MoveJournalRecordValidator.validate(record)
        return record
    }

    private fun DataOutputStream.writeRequest(request: SafeMoveRequest) {
        writeString(request.operation.operationId.value)
        writeNullableString(request.operation.undoOf?.value)
        writeString(request.source.itemId.value)
        writeString(request.source.contentUri)
        writeString(request.source.volumeName)
        writeLong(request.source.mediaStoreId)
        writeString(request.approvedRevision.displayName)
        writeString(request.approvedRevision.relativePath)
        writeLong(request.approvedRevision.sizeBytes)
        writeLong(request.approvedRevision.modifiedEpochSeconds)
        writeNullableLong(request.approvedRevision.generationModified)
        writeString(request.target.volumeName)
        writeString(request.target.relativePath)
        writeString(request.target.displayName)
    }

    private fun DataInputStream.readRequest(): SafeMoveRequest {
        val operationId = MoveOperationId(readString())
        val undoOf = readNullableString()?.let(::MoveOperationId)
        val itemId = MoveItemId(readString())
        val uri = readString()
        val volume = readString()
        val mediaStoreId = readLong()
        val revision = MoveSourceRevision(
            displayName = readString(),
            relativePath = readString(),
            sizeBytes = readLong(),
            modifiedEpochSeconds = readLong(),
            generationModified = readNullableLong(),
        )
        val target = MoveTarget(readString(), readString(), readString())
        return SafeMoveRequest(
            operation = MoveOperationLink(operationId, undoOf),
            source = MoveSourceIdentity(itemId, uri, volume, mediaStoreId),
            approvedRevision = revision,
            target = target,
        )
    }

    private fun DataOutputStream.writeApprovalEvidence(evidence: MoveApprovalEvidence?) {
        writeBoolean(evidence != null)
        if (evidence == null) return
        writeString(evidence.approvedTargetOptionId.value)
        writeEnum(evidence.mediaKind)
        writeString(evidence.mimeType)
        writeVolume(evidence.approvedVolume)
        writeNullableString(evidence.syntheticContentSha256)
        writeNullableBoolean(evidence.syntheticFingerprintVerified)
        writeNullableString(evidence.expectedOwnerPackageName)
    }

    private fun DataInputStream.readApprovalEvidence(request: SafeMoveRequest): MoveApprovalEvidence? {
        if (!readBoolean()) return null
        return MoveApprovalEvidence(
            request = request,
            approvedTargetOptionId = MoveTargetOptionId(readString()),
            mediaKind = readEnum(),
            mimeType = readString(),
            approvedVolume = readVolume(),
            syntheticContentSha256 = readNullableString(),
            syntheticFingerprintVerified = readNullableBoolean(),
            expectedOwnerPackageName = readNullableString(),
        )
    }

    private fun DataOutputStream.writeCheckEvidence(evidence: MoveCheckEvidence?) {
        writeBoolean(evidence != null)
        if (evidence == null) return
        writeEnum(evidence.outcome)
        writeBoolean(evidence.volume != null)
        evidence.volume?.let { writeVolume(it) }
        writeNullableLong(evidence.itemGenerationModified)
        writeEnum(evidence.targetVisibility)
        writeNullableInt(evidence.targetCandidateCount)
        writeEnum(evidence.fingerprintVerification)
        writeNullableString(evidence.syntheticContentSha256)
        writeNullableString(evidence.observedRelativePath)
        writeNullableString(evidence.observedDisplayName)
        writeLong(evidence.checkedAtEpochMillis)
        writeNullableString(evidence.observedOwnerPackageName)
    }

    private fun DataInputStream.readCheckEvidence(
        scope: io.github.kurdojotaro.picadoosh.core.contracts.MoveScope,
    ): MoveCheckEvidence? {
        if (!readBoolean()) return null
        return MoveCheckEvidence(
            scope = scope,
            outcome = readEnum<MoveEvidenceOutcome>(),
            volume = if (readBoolean()) readVolume() else null,
            itemGenerationModified = readNullableLong(),
            targetVisibility = readEnum<MoveQueryVisibility>(),
            targetCandidateCount = readNullableInt(),
            fingerprintVerification = readEnum<MoveFingerprintVerification>(),
            syntheticContentSha256 = readNullableString(),
            observedRelativePath = readNullableString(),
            observedDisplayName = readNullableString(),
            checkedAtEpochMillis = readLong(),
            observedOwnerPackageName = readNullableString(),
        )
    }

    private fun DataOutputStream.writeVolume(volume: MediaStoreVolumeSnapshot) {
        writeString(volume.volumeName)
        writeString(volume.version)
        writeLong(volume.generation)
    }

    private fun DataInputStream.readVolume() = MediaStoreVolumeSnapshot(
        volumeName = readString(),
        version = readString(),
        generation = readLong(),
    )

    private fun DataOutputStream.writePreconditions(value: MovePreconditions?) {
        writeBoolean(value != null)
        if (value == null) return
        writeBoolean(value.writeAccessStillValid)
        writeBoolean(value.sourceIsReadable)
        writeBoolean(value.sourceIdentityMatches)
        writeBoolean(value.sourceRevisionMatches)
        writeBoolean(value.sourceAndTargetShareVolume)
        writeBoolean(value.targetPathIsCompatible)
        writeBoolean(value.targetNameIsAvailable)
    }

    private fun DataInputStream.readPreconditions(): MovePreconditions? {
        if (!readBoolean()) return null
        return MovePreconditions(
            writeAccessStillValid = readBoolean(),
            sourceIsReadable = readBoolean(),
            sourceIdentityMatches = readBoolean(),
            sourceRevisionMatches = readBoolean(),
            sourceAndTargetShareVolume = readBoolean(),
            targetPathIsCompatible = readBoolean(),
            targetNameIsAvailable = readBoolean(),
        )
    }

    private fun DataOutputStream.writeString(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= MAX_STRING_BYTES)
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readString(): String {
        val size = readInt()
        require(size in 0..MAX_STRING_BYTES)
        return String(ByteArray(size).also(::readFully), StandardCharsets.UTF_8)
    }

    private fun DataOutputStream.writeNullableString(value: String?) {
        writeBoolean(value != null)
        if (value != null) writeString(value)
    }

    private fun DataInputStream.readNullableString(): String? =
        if (readBoolean()) readString() else null

    private fun DataOutputStream.writeNullableLong(value: Long?) {
        writeBoolean(value != null)
        if (value != null) writeLong(value)
    }

    private fun DataInputStream.readNullableLong(): Long? = if (readBoolean()) readLong() else null

    private fun DataOutputStream.writeNullableInt(value: Int?) {
        writeBoolean(value != null)
        if (value != null) writeInt(value)
    }

    private fun DataInputStream.readNullableInt(): Int? = if (readBoolean()) readInt() else null

    private fun DataOutputStream.writeNullableBoolean(value: Boolean?) {
        writeByte(
            when (value) {
                null -> 0
                false -> 1
                true -> 2
            },
        )
    }

    private fun DataInputStream.readNullableBoolean(): Boolean? = when (readByte().toInt()) {
        0 -> null
        1 -> false
        2 -> true
        else -> error("Invalid nullable boolean")
    }

    private fun <T : Enum<T>> DataOutputStream.writeEnum(value: T) = writeString(value.name)

    private inline fun <reified T : Enum<T>> DataInputStream.readEnum(): T = enumValueOf(readString())

    private fun <T : Enum<T>> DataOutputStream.writeNullableEnum(value: T?) {
        writeBoolean(value != null)
        if (value != null) writeEnum(value)
    }

    private inline fun <reified T : Enum<T>> DataInputStream.readNullableEnum(): T? =
        if (readBoolean()) readEnum<T>() else null
}
