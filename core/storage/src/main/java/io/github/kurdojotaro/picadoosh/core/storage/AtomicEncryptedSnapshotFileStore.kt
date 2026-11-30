package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotIssue
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotReadResult
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

enum class SnapshotWritePhase {
    AFTER_PARTIAL_WRITE,
    AFTER_PARTIAL_VERIFY,
    BEFORE_ATOMIC_REPLACE,
}

internal fun interface SnapshotWriteFaultInjector {
    fun failAt(phase: SnapshotWritePhase)
}

sealed interface SnapshotFileWriteResult {
    data object Verified : SnapshotFileWriteResult

    data object PreviousSnapshotPreserved : SnapshotFileWriteResult

    data object Failure : SnapshotFileWriteResult
}

/**
 * App-private staging store. External export must copy only a VERIFIED file through a
 * user-selected Storage Access Framework destination; this class never requests broad storage.
 */
class AtomicEncryptedSnapshotFileStore internal constructor(
    private val codec: EncryptedMetadataSnapshotCodec,
    private val faultInjector: SnapshotWriteFaultInjector = SnapshotWriteFaultInjector {},
) {
    constructor(
        codec: EncryptedMetadataSnapshotCodec = EncryptedMetadataSnapshotCodec(),
    ) : this(codec, SnapshotWriteFaultInjector {})

    fun write(
        destination: File,
        snapshot: MetadataSnapshot,
        recoveryPassword: CharArray,
    ): SnapshotFileWriteResult {
        val parent = destination.absoluteFile.parentFile ?: return SnapshotFileWriteResult.Failure
        if ((!parent.exists() && !parent.mkdirs()) || !parent.isDirectory) {
            return SnapshotFileWriteResult.Failure
        }
        val partial = File(parent, destination.name + PARTIAL_SUFFIX)
        val previousExists = destination.isFile
        val canonicalSnapshot = snapshot.copy(records = snapshot.canonicalRecords())
        return try {
            if (partial.exists() && !partial.delete()) return SnapshotFileWriteResult.Failure
            val encrypted = codec.encrypt(snapshot, recoveryPassword)
            FileOutputStream(partial).use { output ->
                output.write(encrypted)
                output.flush()
                output.fd.sync()
            }
            faultInjector.failAt(SnapshotWritePhase.AFTER_PARTIAL_WRITE)
            val verification = codec.decrypt(partial.readBytes(), recoveryPassword)
            if (verification !is MetadataSnapshotReadResult.Success || verification.snapshot != canonicalSnapshot) {
                partial.delete()
                return if (previousExists) {
                    SnapshotFileWriteResult.PreviousSnapshotPreserved
                } else {
                    SnapshotFileWriteResult.Failure
                }
            }
            faultInjector.failAt(SnapshotWritePhase.AFTER_PARTIAL_VERIFY)
            faultInjector.failAt(SnapshotWritePhase.BEFORE_ATOMIC_REPLACE)
            Files.move(
                partial.toPath(),
                destination.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
            val committed = codec.decrypt(destination.readBytes(), recoveryPassword)
            if (committed is MetadataSnapshotReadResult.Success && committed.snapshot == canonicalSnapshot) {
                SnapshotFileWriteResult.Verified
            } else {
                SnapshotFileWriteResult.Failure
            }
        } catch (_: AtomicMoveNotSupportedException) {
            partial.delete()
            if (previousExists) {
                SnapshotFileWriteResult.PreviousSnapshotPreserved
            } else {
                SnapshotFileWriteResult.Failure
            }
        } catch (_: IOException) {
            partial.delete()
            if (previousExists) {
                SnapshotFileWriteResult.PreviousSnapshotPreserved
            } else {
                SnapshotFileWriteResult.Failure
            }
        } catch (_: RuntimeException) {
            partial.delete()
            if (previousExists) {
                SnapshotFileWriteResult.PreviousSnapshotPreserved
            } else {
                SnapshotFileWriteResult.Failure
            }
        }
    }

    fun read(destination: File, recoveryPassword: CharArray): MetadataSnapshotReadResult {
        if (!destination.isFile) {
            return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MISSING_FILE)
        }
        return try {
            codec.decrypt(destination.readBytes(), recoveryPassword)
        } catch (_: IOException) {
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.IO_FAILURE)
        }
    }

    /** A leftover partial is never promoted or reported as a verified backup. */
    fun hasInterruptedPartial(destination: File): Boolean =
        File(destination.absoluteFile.parentFile, destination.name + PARTIAL_SUFFIX).exists()

    private companion object {
        const val PARTIAL_SUFFIX = ".partial"
    }
}
