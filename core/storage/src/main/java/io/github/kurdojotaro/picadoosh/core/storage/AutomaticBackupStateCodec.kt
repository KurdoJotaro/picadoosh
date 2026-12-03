package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupRunState
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupStatusSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.BackupCheckpointKind
import io.github.kurdojotaro.picadoosh.core.contracts.OwnedVerifiedBackup
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets

data class SealedLocalBackupKey(
    val nonce: ByteArray,
    val ciphertext: ByteArray,
) {
    init {
        require(nonce.size == 12)
        require(ciphertext.size in 17..1024)
    }

    override fun equals(other: Any?): Boolean = other is SealedLocalBackupKey &&
        nonce.contentEquals(other.nonce) && ciphertext.contentEquals(other.ciphertext)

    override fun hashCode(): Int = 31 * nonce.contentHashCode() + ciphertext.contentHashCode()
}

data class AutomaticBackupProfileState(
    val treeUri: String,
    val recoveryMaterial: HybridRecoveryMaterial,
    val sealedLocalMasterKey: SealedLocalBackupKey,
    val verifiedBackups: List<OwnedVerifiedBackup> = emptyList(),
    val lastKnownGoodBackupId: String? = null,
    val status: AutomaticBackupStatusSnapshot,
) {
    init {
        require(treeUri.startsWith("content://"))
        require(verifiedBackups.size <= AutomaticBackupStateCodec.MAX_RECORDS)
        require(lastKnownGoodBackupId == null ||
            verifiedBackups.any { it.backupId == lastKnownGoodBackupId })
        require(status.enabled)
    }
}

object AutomaticBackupStateCodec {
    internal const val MAX_RECORDS = 128
    private const val FORMAT_VERSION = 1
    private const val MAX_STRING_BYTES = 16 * 1024
    private const val MAX_BLOB_BYTES = 4 * 1024

    fun encode(state: AutomaticBackupProfileState): ByteArray = ByteArrayOutputStream().use { buffer ->
        DataOutputStream(buffer).use { output ->
            output.writeInt(FORMAT_VERSION)
            output.writeString(state.treeUri)
            val recovery = state.recoveryMaterial
            output.writeString(recovery.kdfId)
            output.writeInt(recovery.iterations)
            output.writeBytes(recovery.salt)
            output.writeBytes(recovery.nonce)
            output.writeBytes(recovery.wrappedMasterKey)
            output.writeBytes(state.sealedLocalMasterKey.nonce)
            output.writeBytes(state.sealedLocalMasterKey.ciphertext)
            val records = state.verifiedBackups.sortedWith(
                compareBy<OwnedVerifiedBackup> { it.completedAtEpochMillis }.thenBy { it.backupId },
            )
            output.writeInt(records.size)
            records.forEach { record ->
                output.writeString(record.backupId)
                output.writeString(record.documentUri)
                output.writeString(record.profileId)
                output.writeString(record.sha256)
                output.writeLong(record.completedAtEpochMillis)
                output.writeInt(record.kinds.size)
                record.kinds.sortedBy(Enum<*>::ordinal).forEach { output.writeString(it.name) }
            }
            output.writeNullableString(state.lastKnownGoodBackupId)
            output.writeBoolean(state.status.enabled)
            output.writeString(state.status.runState.name)
            output.writeNullableLong(state.status.scheduledAtEpochMillis)
            output.writeNullableLong(state.status.lastCompletedAtEpochMillis)
            output.writeNullableLong(state.status.lastFailedAtEpochMillis)
            output.writeNullableString(state.status.lastFailureCode)
        }
        buffer.toByteArray()
    }

    fun decode(bytes: ByteArray): AutomaticBackupProfileState? = runCatching {
        require(bytes.size in 1..MAX_STATE_BYTES)
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            require(input.readInt() == FORMAT_VERSION)
            val treeUri = input.readString()
            val recovery = HybridRecoveryMaterial(
                kdfId = input.readString(),
                iterations = input.readInt(),
                salt = input.readBytes(),
                nonce = input.readBytes(),
                wrappedMasterKey = input.readBytes(),
            )
            val sealed = SealedLocalBackupKey(input.readBytes(), input.readBytes())
            val count = input.readInt()
            require(count in 0..MAX_RECORDS)
            val records = buildList(count) {
                repeat(count) {
                    val backupId = input.readString()
                    val documentUri = input.readString()
                    val profileId = input.readString()
                    val sha256 = input.readString()
                    val completedAt = input.readLong()
                    val kindCount = input.readInt()
                    require(kindCount in 1..BackupCheckpointKind.entries.size)
                    val kinds = buildSet {
                        repeat(kindCount) {
                            add(enumValueOf<BackupCheckpointKind>(input.readString()))
                        }
                    }
                    add(
                        OwnedVerifiedBackup(
                            backupId,
                            documentUri,
                            profileId,
                            sha256,
                            completedAt,
                            kinds,
                        ),
                    )
                }
            }
            val lastKnownGood = input.readNullableString()
            val status = AutomaticBackupStatusSnapshot(
                enabled = input.readBoolean(),
                runState = enumValueOf(input.readString()),
                scheduledAtEpochMillis = input.readNullableLong(),
                lastCompletedAtEpochMillis = input.readNullableLong(),
                lastFailedAtEpochMillis = input.readNullableLong(),
                lastFailureCode = input.readNullableString(),
            )
            require(input.available() == 0)
            AutomaticBackupProfileState(
                treeUri,
                recovery,
                sealed,
                records,
                lastKnownGood,
                status,
            )
        }
    }.getOrNull()

    private fun DataOutputStream.writeString(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= MAX_STRING_BYTES)
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataOutputStream.writeBytes(value: ByteArray) {
        require(value.size <= MAX_BLOB_BYTES)
        writeInt(value.size)
        write(value)
    }

    private fun DataOutputStream.writeNullableString(value: String?) {
        writeBoolean(value != null)
        if (value != null) writeString(value)
    }

    private fun DataOutputStream.writeNullableLong(value: Long?) {
        writeBoolean(value != null)
        if (value != null) writeLong(value)
    }

    private fun DataInputStream.readString(): String {
        val size = readInt()
        require(size in 0..MAX_STRING_BYTES)
        return String(ByteArray(size).also(::readFully), StandardCharsets.UTF_8)
    }

    private fun DataInputStream.readBytes(): ByteArray {
        val size = readInt()
        require(size in 0..MAX_BLOB_BYTES)
        return ByteArray(size).also(::readFully)
    }

    private fun DataInputStream.readNullableString(): String? =
        if (readBoolean()) readString() else null

    private fun DataInputStream.readNullableLong(): Long? = if (readBoolean()) readLong() else null

    private const val MAX_STATE_BYTES = 2 * 1024 * 1024
}
