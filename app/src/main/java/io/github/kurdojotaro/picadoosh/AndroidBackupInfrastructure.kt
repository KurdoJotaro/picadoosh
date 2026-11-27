package io.github.kurdojotaro.picadoosh

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.storage.EncryptedMetadataSnapshotCodec
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

internal class AndroidBackupDocumentStore(
    private val contentResolver: ContentResolver,
    private val approvedAuthorities: Set<String> = APPROVED_LOCAL_BACKUP_AUTHORITIES,
) : BackupDocumentStore {
    override fun write(documentId: String, bytes: ByteArray): Boolean {
        return try {
            val uri = Uri.parse(documentId)
            if (!uri.isApprovedLocalBackupDocument(approvedAuthorities)) return false
            val descriptor = contentResolver.openFileDescriptor(uri, "rwt") ?: return false
            ParcelFileDescriptor.AutoCloseOutputStream(descriptor).use { output ->
                var offset = 0
                while (offset < bytes.size) {
                    if (Thread.currentThread().isInterrupted) return false
                    val count = minOf(DEFAULT_BUFFER_SIZE, bytes.size - offset)
                    output.write(bytes, offset, count)
                    offset += count
                }
                output.flush()
                output.fd.sync()
            }
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    override fun read(documentId: String): BackupDocumentReadResult {
        return try {
            val uri = Uri.parse(documentId)
            if (!uri.isApprovedLocalBackupDocument(approvedAuthorities)) {
                return BackupDocumentReadResult.MissingOrUnreadable
            }
            val input = contentResolver.openInputStream(uri)
                ?: return BackupDocumentReadResult.MissingOrUnreadable
            input.use { stream ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0
                while (true) {
                    if (Thread.currentThread().isInterrupted) {
                        return BackupDocumentReadResult.MissingOrUnreadable
                    }
                    val count = stream.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > EncryptedMetadataSnapshotCodec.MAX_ENVELOPE_BYTES) {
                        return BackupDocumentReadResult.TooLarge
                    }
                    output.write(buffer, 0, count)
                }
                BackupDocumentReadResult.Success(output.toByteArray())
            }
        } catch (_: IOException) {
            BackupDocumentReadResult.MissingOrUnreadable
        } catch (_: SecurityException) {
            BackupDocumentReadResult.MissingOrUnreadable
        } catch (_: IllegalArgumentException) {
            BackupDocumentReadResult.MissingOrUnreadable
        }
    }
}

internal class AndroidBackupMediaIdentityResolver(
    private val contentResolver: ContentResolver,
    private val permissionProvider: () -> MediaPermissionSnapshot,
    private val inventoryProvider: (MediaPermissionSnapshot, () -> Boolean) ->
        CategoryCatalogInventoryResult,
) : BackupMediaIdentityResolver {
    override fun createProofs(decisions: List<CategoryDecision>): BackupMediaProofResult {
        if (decisions.isEmpty()) return BackupMediaProofResult.Success(emptyMap())
        val inventory = when (val result = inventory()) {
            is BackupInventoryResult.Available -> result.items
            BackupInventoryResult.ScopeUnavailable -> {
                return BackupMediaProofResult.Success(emptyMap())
            }
            BackupInventoryResult.Failure -> return BackupMediaProofResult.Failure
        }
        val items = inventory.associateBy(MediaCatalogItem::backupStableKey)
        val hashes = linkedMapOf<String, String>()
        decisions.distinctBy { it.media.stableKey }.forEach { decision ->
            if (Thread.currentThread().isInterrupted) {
                return BackupMediaProofResult.Failure
            }
            val item = items[decision.media.stableKey] ?: return@forEach
            if (!item.matches(decision.media)) return@forEach
            hashExact(item)?.let { hashes[decision.media.stableKey] = it }
        }
        return BackupMediaProofResult.Success(hashes)
    }

    override fun verify(
        decisions: List<CategoryDecision>,
        sha256ByDecisionEntityId: Map<String, String>,
    ): BackupMediaVerificationResult {
        if (decisions.isEmpty()) return BackupMediaVerificationResult.Success(emptySet())
        val inventory = when (val result = inventory()) {
            is BackupInventoryResult.Available -> result.items
            BackupInventoryResult.ScopeUnavailable -> {
                return BackupMediaVerificationResult.Success(emptySet())
            }
            BackupInventoryResult.Failure -> return BackupMediaVerificationResult.Failure
        }
        val items = inventory.associateBy(MediaCatalogItem::backupStableKey)
        val verified = linkedSetOf<String>()
        decisions.forEach { decision ->
            if (Thread.currentThread().isInterrupted) {
                return BackupMediaVerificationResult.Failure
            }
            val entityId = decision.backupEntityId()
            val expectedHash = sha256ByDecisionEntityId[entityId] ?: return@forEach
            val item = items[decision.media.stableKey] ?: return@forEach
            if (!item.matches(decision.media)) return@forEach
            if (hashExact(item)?.equals(expectedHash, ignoreCase = true) == true) {
                verified += entityId
            }
        }
        return BackupMediaVerificationResult.Success(verified)
    }

    private fun inventory(): BackupInventoryResult {
        val permissionAtStart = permissionProvider()
        if (!permissionAtStart.canReadVisualMedia) {
            return BackupInventoryResult.ScopeUnavailable
        }
        return when (
            val result = inventoryProvider(permissionAtStart) {
                Thread.currentThread().isInterrupted
            }
        ) {
            is CategoryCatalogInventoryResult.Complete -> BackupInventoryResult.Available(
                result.items,
            )
            CategoryCatalogInventoryResult.PermissionChanged,
            CategoryCatalogInventoryResult.RefreshRequired,
            -> BackupInventoryResult.ScopeUnavailable
            CategoryCatalogInventoryResult.QueryFailed,
            CategoryCatalogInventoryResult.CapacityExceeded,
            CategoryCatalogInventoryResult.Cancelled,
            -> BackupInventoryResult.Failure
        }
    }

    private fun hashExact(item: MediaCatalogItem): String? = try {
        val input = contentResolver.openInputStream(Uri.parse(item.contentUri)) ?: return null
        input.use { stream ->
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0L
            while (true) {
                if (Thread.currentThread().isInterrupted) return null
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                if (total > item.sizeBytes) return null
                digest.update(buffer, 0, count)
            }
            if (total != item.sizeBytes) return null
            digest.digest().joinToString("") { byte -> "%02X".format(byte) }
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

private sealed interface BackupInventoryResult {
    data class Available(val items: List<MediaCatalogItem>) : BackupInventoryResult

    data object ScopeUnavailable : BackupInventoryResult

    data object Failure : BackupInventoryResult
}

internal class InstallationIdentityStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun getOrCreate(): String {
        preferences.getString(KEY, null)?.let { existing ->
            if (existing.matches(UUID_PATTERN)) return existing
        }
        val created = UUID.randomUUID().toString()
        check(preferences.edit().putString(KEY, created).commit()) {
            "Installation identity could not be persisted"
        }
        return created
    }

    private companion object {
        const val PREFERENCES = "picadoosh_backup_identity"
        const val KEY = "installation_id"
        val UUID_PATTERN = Regex("[0-9a-fA-F-]{36}")
    }
}

private fun MediaCatalogItem.backupStableKey(): String = "$volumeName:$mediaStoreId"

private val APPROVED_LOCAL_BACKUP_AUTHORITIES = setOf(
    "com.android.externalstorage.documents",
    "com.android.providers.downloads.documents",
    "com.android.providers.media.documents",
)

private fun Uri.isApprovedLocalBackupDocument(approvedAuthorities: Set<String>): Boolean =
    authority in approvedAuthorities

private fun MediaCatalogItem.matches(identity: CategoryMediaIdentity): Boolean =
    volumeName == identity.volumeName &&
        mediaStoreId == identity.mediaStoreId &&
        contentUri == identity.contentUri &&
        kind == identity.kind &&
        modifiedEpochSeconds == identity.modifiedEpochSeconds &&
        sizeBytes == identity.sizeBytes
