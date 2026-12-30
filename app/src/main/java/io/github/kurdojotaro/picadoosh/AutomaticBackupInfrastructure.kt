package io.github.kurdojotaro.picadoosh

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PersistableBundle
import android.provider.DocumentsContract
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupRetention
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupRunState
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupStatusSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupTrigger
import io.github.kurdojotaro.picadoosh.core.contracts.BackupCheckpointKind
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.OwnedVerifiedBackup
import io.github.kurdojotaro.picadoosh.core.storage.AutomaticBackupProfileState
import io.github.kurdojotaro.picadoosh.core.storage.AutomaticBackupStateCodec
import io.github.kurdojotaro.picadoosh.core.storage.EncryptedMetadataSnapshotCodec
import io.github.kurdojotaro.picadoosh.core.storage.SealedLocalBackupKey
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.FutureTask
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal interface AutomaticBackupStateStore {
    fun load(): AutomaticBackupProfileState?
    fun save(state: AutomaticBackupProfileState): Boolean
    fun clear(): Boolean
}

internal object AutomaticBackupProcessLock {
    val monitor = Any()
}

internal class AndroidAutomaticBackupStateStore(
    context: Context,
    statePath: String = STATE_PATH,
) : AutomaticBackupStateStore {
    private val file = AtomicFile(File(context.noBackupFilesDir, statePath))

    override fun load(): AutomaticBackupProfileState? = try {
        if (!file.baseFile.isFile) null else AutomaticBackupStateCodec.decode(file.readFully())
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        null
    }

    override fun save(state: AutomaticBackupProfileState): Boolean {
        val parent = file.baseFile.parentFile ?: return false
        if ((!parent.exists() && !parent.mkdirs()) || !parent.isDirectory) return false
        val output = try {
            file.startWrite()
        } catch (_: IOException) {
            return false
        }
        return try {
            output.write(AutomaticBackupStateCodec.encode(state))
            output.flush()
            file.finishWrite(output)
            true
        } catch (_: IOException) {
            file.failWrite(output)
            false
        } catch (_: RuntimeException) {
            file.failWrite(output)
            false
        }
    }

    override fun clear(): Boolean {
        if (!file.baseFile.exists()) return true
        file.delete()
        return !file.baseFile.exists()
    }

    private companion object {
        const val STATE_PATH = "backup/automatic_backup_state.bin"
    }
}

internal interface LocalBackupKeyVault {
    fun seal(masterKey: ByteArray): SealedLocalBackupKey?
    fun open(sealed: SealedLocalBackupKey): ByteArray?
    fun delete(): Boolean
}

internal class AndroidLocalBackupKeyVault(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : LocalBackupKeyVault {
    override fun seal(masterKey: ByteArray): SealedLocalBackupKey? = try {
        require(masterKey.size == MASTER_KEY_BYTES)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(KEY_AAD)
        SealedLocalBackupKey(cipher.iv, cipher.doFinal(masterKey))
    } catch (_: Exception) {
        null
    }

    override fun open(sealed: SealedLocalBackupKey): ByteArray? = try {
        val key = keyStore().getKey(keyAlias, null) as? SecretKey ?: return null
        Cipher.getInstance(AES_GCM).run {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, sealed.nonce))
            updateAAD(KEY_AAD)
            doFinal(sealed.ciphertext).takeIf { it.size == MASTER_KEY_BYTES }
        }
    } catch (_: Exception) {
        null
    }

    override fun delete(): Boolean = try {
        keyStore().deleteEntry(keyAlias)
        true
    } catch (_: Exception) {
        false
    }

    private fun getOrCreateKey(): SecretKey {
        val store = keyStore()
        (store.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(false)
                .build(),
        )
        return generator.generateKey()
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val DEFAULT_KEY_ALIAS = "picadoosh.automatic_backup.master.v1"
        const val AES_GCM = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val MASTER_KEY_BYTES = 32
        val KEY_AAD = "PICADOOSH-LOCAL-BACKUP-MASTER".toByteArray(Charsets.UTF_8)
    }
}

internal interface AutomaticBackupTreeStore {
    fun hasPersistedWritePermission(treeUri: String): Boolean
    fun isWithinTree(treeUri: String, documentUri: String): Boolean
    fun createPartial(treeUri: String, displayName: String): String?
    fun write(documentUri: String, bytes: ByteArray): Boolean
    fun read(documentUri: String): BackupDocumentReadResult
    fun rename(documentUri: String, displayName: String): String?
    fun delete(documentUri: String): Boolean
}

internal class AndroidAutomaticBackupTreeStore(
    private val contentResolver: ContentResolver,
    private val approvedAuthorities: Set<String> = APPROVED_LOCAL_BACKUP_AUTHORITIES,
) : AutomaticBackupTreeStore {
    private val documentStore = AndroidBackupDocumentStore(contentResolver, approvedAuthorities)

    override fun hasPersistedWritePermission(treeUri: String): Boolean = try {
        val uri = Uri.parse(treeUri)
        DocumentsContract.isTreeUri(uri) && uri.authority in approvedAuthorities &&
            contentResolver.persistedUriPermissions.any { permission ->
                permission.uri == uri && permission.isReadPermission && permission.isWritePermission
            }
    } catch (_: RuntimeException) {
        false
    }

    override fun isWithinTree(treeUri: String, documentUri: String): Boolean = try {
        val tree = Uri.parse(treeUri)
        val document = Uri.parse(documentUri)
        if (tree.authority !in approvedAuthorities || tree.authority != document.authority) {
            false
        } else {
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val documentId = DocumentsContract.getDocumentId(document)
            documentId == treeId || documentId.startsWith("$treeId/")
        }
    } catch (_: RuntimeException) {
        false
    }

    override fun createPartial(treeUri: String, displayName: String): String? {
        return try {
            val tree = Uri.parse(treeUri)
            if (!hasPersistedWritePermission(treeUri) || !displayName.matches(SAFE_FILE_NAME)) {
                null
            } else {
                val parent = DocumentsContract.buildDocumentUriUsingTree(
                    tree,
                    DocumentsContract.getTreeDocumentId(tree),
                )
                DocumentsContract.createDocument(
                    contentResolver,
                    parent,
                    BACKUP_MIME_TYPE,
                    displayName,
                )?.toString()
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun write(documentUri: String, bytes: ByteArray): Boolean =
        documentStore.write(documentUri, bytes)

    override fun read(documentUri: String): BackupDocumentReadResult =
        documentStore.read(documentUri)

    override fun rename(documentUri: String, displayName: String): String? {
        return try {
            val uri = Uri.parse(documentUri)
            if (!displayName.matches(SAFE_FILE_NAME) || uri.authority !in approvedAuthorities) {
                null
            } else {
                DocumentsContract.renameDocument(contentResolver, uri, displayName)?.toString()
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun delete(documentUri: String): Boolean = try {
        val uri = Uri.parse(documentUri)
        uri.authority in approvedAuthorities && DocumentsContract.deleteDocument(contentResolver, uri)
    } catch (_: Exception) {
        false
    }

    private companion object {
        const val BACKUP_MIME_TYPE = "application/vnd.picadoosh.metadata-backup"
        val SAFE_FILE_NAME = Regex("picadoosh-auto-[A-Za-z0-9_-]{1,96}\\.(partial|picadoosh)")
    }
}

internal enum class AutomaticBackupFailureCode {
    STATE_UNAVAILABLE,
    TARGET_PERMISSION_LOST,
    KEY_UNAVAILABLE,
    SNAPSHOT_UNAVAILABLE,
    MEDIA_SCOPE_CHANGED,
    DOCUMENT_IO,
    VERIFICATION_FAILED,
}

internal sealed interface AutomaticBackupRunResult {
    data class Success(val state: AutomaticBackupProfileState) : AutomaticBackupRunResult
    data class Failure(val code: AutomaticBackupFailureCode) : AutomaticBackupRunResult
}

internal class AutomaticBackupEngine(
    private val stateStore: AutomaticBackupStateStore,
    private val keyVault: LocalBackupKeyVault,
    private val treeStore: AutomaticBackupTreeStore,
    private val snapshotProvider: () -> BackupSnapshotAssemblyResult,
    private val codec: EncryptedMetadataSnapshotCodec = EncryptedMetadataSnapshotCodec(),
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString().replace("-", "") },
) {
    fun run(
        trigger: AutomaticBackupTrigger,
        recoveryPasswordForSetupVerification: CharArray? = null,
    ): AutomaticBackupRunResult = synchronized(AutomaticBackupProcessLock.monitor) {
        runExclusive(trigger, recoveryPasswordForSetupVerification)
    }

    private fun runExclusive(
        trigger: AutomaticBackupTrigger,
        recoveryPasswordForSetupVerification: CharArray?,
    ): AutomaticBackupRunResult {
        var state = stateStore.load()
            ?: return AutomaticBackupRunResult.Failure(AutomaticBackupFailureCode.STATE_UNAVAILABLE)
        state = updateStatus(state, AutomaticBackupRunState.RUNNING) ?: return failure(
            state,
            AutomaticBackupFailureCode.STATE_UNAVAILABLE,
        )
        if (!treeStore.hasPersistedWritePermission(state.treeUri)) {
            return failure(state, AutomaticBackupFailureCode.TARGET_PERMISSION_LOST)
        }
        val masterKey = keyVault.open(state.sealedLocalMasterKey)
            ?: return failure(state, AutomaticBackupFailureCode.KEY_UNAVAILABLE)
        return try {
            val assembled = when (val result = snapshotProvider()) {
                is BackupSnapshotAssemblyResult.Success -> result
                BackupSnapshotAssemblyResult.MediaScopeChanged ->
                    return failure(state, AutomaticBackupFailureCode.MEDIA_SCOPE_CHANGED)
                BackupSnapshotAssemblyResult.Failure ->
                    return failure(state, AutomaticBackupFailureCode.SNAPSHOT_UNAVAILABLE)
            }
            if (Thread.currentThread().isInterrupted) {
                return failure(state, AutomaticBackupFailureCode.SNAPSHOT_UNAVAILABLE)
            }
            val canonical = assembled.snapshot.copy(records = assembled.snapshot.canonicalRecords())
            val encrypted = codec.encryptHybrid(
                assembled.snapshot,
                masterKey,
                state.recoveryMaterial,
            )
            val id = newId()
            val partialName = "picadoosh-auto-$id.partial"
            val partialUri = treeStore.createPartial(state.treeUri, partialName)
                ?: return failure(state, AutomaticBackupFailureCode.DOCUMENT_IO)
            if (!treeStore.write(partialUri, encrypted)) {
                return failAndCleanPartial(
                    state,
                    partialUri,
                    AutomaticBackupFailureCode.DOCUMENT_IO,
                )
            }
            if (Thread.currentThread().isInterrupted) {
                return failAndCleanPartial(
                    state,
                    partialUri,
                    AutomaticBackupFailureCode.DOCUMENT_IO,
                )
            }
            if (!verifyDocument(partialUri, encrypted, masterKey, canonical)) {
                return failAndCleanPartial(
                    state,
                    partialUri,
                    AutomaticBackupFailureCode.VERIFICATION_FAILED,
                )
            }
            if (recoveryPasswordForSetupVerification != null) {
                val passwordCheck = codec.decrypt(encrypted, recoveryPasswordForSetupVerification)
                if (passwordCheck !is MetadataSnapshotReadResult.Success ||
                    passwordCheck.snapshot != canonical
                ) {
                    return failAndCleanPartial(
                        state,
                        partialUri,
                        AutomaticBackupFailureCode.VERIFICATION_FAILED,
                    )
                }
            }
            val finalUri = treeStore.rename(partialUri, "picadoosh-auto-$id.picadoosh")
                ?: return failAndCleanPartial(
                    state,
                    partialUri,
                    AutomaticBackupFailureCode.DOCUMENT_IO,
                )
            if (Thread.currentThread().isInterrupted) {
                return failure(state, AutomaticBackupFailureCode.DOCUMENT_IO)
            }
            if (!verifyDocument(finalUri, encrypted, masterKey, canonical)) {
                return failure(state, AutomaticBackupFailureCode.VERIFICATION_FAILED)
            }
            val completed = now()
            val kinds = when (trigger) {
                AutomaticBackupTrigger.IMPORTANT_OPERATION ->
                    setOf(BackupCheckpointKind.IMPORTANT_OPERATION)
                AutomaticBackupTrigger.DAILY ->
                    setOf(BackupCheckpointKind.DAILY, BackupCheckpointKind.WEEKLY)
            }
            val record = OwnedVerifiedBackup(
                backupId = id,
                documentUri = finalUri,
                profileId = state.recoveryMaterial.profileId,
                sha256 = encrypted.sha256(),
                completedAtEpochMillis = completed,
                kinds = kinds,
            )
            state = state.copy(
                verifiedBackups = (state.verifiedBackups + record).takeLast(MAX_REGISTRY_RECORDS),
                lastKnownGoodBackupId = id,
                status = state.status.copy(
                    runState = AutomaticBackupRunState.SUCCEEDED,
                    scheduledAtEpochMillis = if (trigger == AutomaticBackupTrigger.DAILY) {
                        completed + DAY_MILLIS
                    } else {
                        state.status.scheduledAtEpochMillis
                    },
                    lastCompletedAtEpochMillis = completed,
                    lastFailureCode = null,
                ),
            )
            if (!stateStore.save(state)) {
                return AutomaticBackupRunResult.Failure(AutomaticBackupFailureCode.STATE_UNAVAILABLE)
            }
            state = pruneVerifiedOwnedBackups(state, masterKey)
            AutomaticBackupRunResult.Success(state)
        } catch (_: RuntimeException) {
            failure(state, AutomaticBackupFailureCode.VERIFICATION_FAILED)
        } finally {
            masterKey.fill(0)
        }
    }

    private fun verifyDocument(
        documentUri: String,
        expectedBytes: ByteArray,
        masterKey: ByteArray,
        expectedSnapshot: io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot,
    ): Boolean {
        val bytes = (treeStore.read(documentUri) as? BackupDocumentReadResult.Success)?.bytes
            ?: return false
        if (!MessageDigest.isEqual(bytes.sha256Bytes(), expectedBytes.sha256Bytes())) return false
        val restored = codec.decryptHybridWithMasterKey(bytes, masterKey)
        return restored is MetadataSnapshotReadResult.Success && restored.snapshot == expectedSnapshot
    }

    private fun failAndCleanPartial(
        state: AutomaticBackupProfileState,
        partialUri: String,
        code: AutomaticBackupFailureCode,
    ): AutomaticBackupRunResult.Failure {
        if (treeStore.isWithinTree(state.treeUri, partialUri)) {
            treeStore.delete(partialUri)
        }
        return failure(state, code)
    }

    private fun pruneVerifiedOwnedBackups(
        state: AutomaticBackupProfileState,
        masterKey: ByteArray,
    ): AutomaticBackupProfileState {
        val candidates = AutomaticBackupRetention.deletionCandidates(
            records = state.verifiedBackups,
            activeProfileId = state.recoveryMaterial.profileId,
            nowEpochMillis = now(),
            activeBackupId = null,
            lastKnownGoodBackupId = state.lastKnownGoodBackupId,
        )
        if (candidates.isEmpty()) return state
        val deleted = linkedSetOf<String>()
        state.verifiedBackups.filter { it.backupId in candidates }.forEach { record ->
            if (!treeStore.isWithinTree(state.treeUri, record.documentUri)) return@forEach
            val bytes = (treeStore.read(record.documentUri) as? BackupDocumentReadResult.Success)?.bytes
                ?: return@forEach
            if (!record.sha256.equals(bytes.sha256(), ignoreCase = false)) return@forEach
            if (codec.decryptHybridWithMasterKey(bytes, masterKey) !is MetadataSnapshotReadResult.Success) {
                return@forEach
            }
            if (treeStore.delete(record.documentUri)) deleted += record.backupId
        }
        if (deleted.isEmpty()) return state
        val next = state.copy(verifiedBackups = state.verifiedBackups.filterNot {
            it.backupId in deleted
        })
        return if (stateStore.save(next)) next else state
    }

    private fun updateStatus(
        state: AutomaticBackupProfileState,
        runState: AutomaticBackupRunState,
    ): AutomaticBackupProfileState? {
        val next = state.copy(status = state.status.copy(runState = runState))
        return next.takeIf(stateStore::save)
    }

    private fun failure(
        state: AutomaticBackupProfileState,
        code: AutomaticBackupFailureCode,
    ): AutomaticBackupRunResult.Failure {
        stateStore.save(
            state.copy(
                status = state.status.copy(
                    runState = when (code) {
                        AutomaticBackupFailureCode.TARGET_PERMISSION_LOST ->
                            AutomaticBackupRunState.TARGET_PERMISSION_LOST
                        AutomaticBackupFailureCode.KEY_UNAVAILABLE ->
                            AutomaticBackupRunState.KEY_UNAVAILABLE
                        else -> AutomaticBackupRunState.FAILED
                    },
                    lastFailedAtEpochMillis = now(),
                    lastFailureCode = code.name,
                ),
            ),
        )
        return AutomaticBackupRunResult.Failure(code)
    }

    private companion object {
        const val MAX_REGISTRY_RECORDS = 128
        const val DAY_MILLIS = 24L * 60L * 60L * 1_000L
    }
}

internal class AutomaticBackupScheduler(private val context: Context) {
    private val scheduler = context.getSystemService(JobScheduler::class.java)

    fun scheduleDaily(): Boolean {
        if (scheduler.getPendingJob(DAILY_JOB_ID) != null) return true
        val scheduled = scheduler.schedule(
            JobInfo.Builder(
                DAILY_JOB_ID,
                ComponentName(context, AutomaticBackupJobService::class.java),
            )
                .setPersisted(false)
                .setPeriodic(DAY_MILLIS)
                .setRequiresStorageNotLow(true)
                .setExtras(bundle(AutomaticBackupTrigger.DAILY))
                .build(),
        ) == JobScheduler.RESULT_SUCCESS
        if (scheduled) {
            synchronized(AutomaticBackupProcessLock.monitor) {
                val store = AndroidAutomaticBackupStateStore(context)
                store.load()?.let { state ->
                    if (state.status.scheduledAtEpochMillis == null) {
                        store.save(
                            state.copy(
                                status = state.status.copy(
                                    scheduledAtEpochMillis = System.currentTimeMillis() + DAY_MILLIS,
                                ),
                            ),
                        )
                    }
                }
            }
        }
        return scheduled
    }

    fun requestImportant(): Boolean {
        return synchronized(AutomaticBackupProcessLock.monitor) {
            val store = AndroidAutomaticBackupStateStore(context)
            val state = store.load() ?: return@synchronized false
            val pending = state.copy(
                status = state.status.copy(
                    runState = AutomaticBackupRunState.PENDING,
                    scheduledAtEpochMillis = System.currentTimeMillis(),
                    lastFailureCode = null,
                ),
            )
            if (!store.save(pending)) return@synchronized false
            val scheduled = scheduler.schedule(
            JobInfo.Builder(
                IMPORTANT_JOB_ID,
                ComponentName(context, AutomaticBackupJobService::class.java),
            )
                .setPersisted(false)
                .setMinimumLatency(IMPORTANT_COALESCE_MILLIS)
                .setOverrideDeadline(IMPORTANT_DEADLINE_MILLIS)
                .setRequiresStorageNotLow(true)
                .setExtras(bundle(AutomaticBackupTrigger.IMPORTANT_OPERATION))
                .build(),
        ) == JobScheduler.RESULT_SUCCESS
            if (!scheduled) {
                store.save(
                    pending.copy(
                        status = pending.status.copy(
                            runState = AutomaticBackupRunState.FAILED,
                            lastFailedAtEpochMillis = System.currentTimeMillis(),
                            lastFailureCode = "SCHEDULE_FAILED",
                        ),
                    ),
                )
            }
            scheduled
        }
    }

    fun cancelAll() {
        scheduler.cancel(DAILY_JOB_ID)
        scheduler.cancel(IMPORTANT_JOB_ID)
    }

    private fun bundle(trigger: AutomaticBackupTrigger) = PersistableBundle().apply {
        putString(EXTRA_TRIGGER, trigger.name)
    }

    companion object {
        const val EXTRA_TRIGGER = "backup_trigger"
        const val DAILY_JOB_ID = 0x50424301
        const val IMPORTANT_JOB_ID = 0x50424302
        private const val DAY_MILLIS = 24L * 60L * 60L * 1_000L
        private const val IMPORTANT_COALESCE_MILLIS = 10_000L
        private const val IMPORTANT_DEADLINE_MILLIS = 5L * 60L * 1_000L
    }
}

class AutomaticBackupJobService : JobService() {
    private val executor = Executors.newSingleThreadExecutor()
    private val activeJobs = mutableMapOf<Int, ActiveBackupJob>()

    override fun onStartJob(params: JobParameters): Boolean {
        val trigger = params.extras.getString(AutomaticBackupScheduler.EXTRA_TRIGGER)
            ?.let { runCatching { enumValueOf<AutomaticBackupTrigger>(it) }.getOrNull() }
            ?: return false
        val active = ActiveBackupJob(params)
        val task = FutureTask<Unit> {
            try {
                AutomaticBackupRuntime.create(applicationContext).use { runtime ->
                    runtime.engine.run(trigger)
                }
            } finally {
                val shouldFinish = synchronized(activeJobs) {
                    val stillCurrent = activeJobs[params.jobId] === active
                    if (stillCurrent) activeJobs.remove(params.jobId)
                    stillCurrent && !active.stopped.get()
                }
                if (shouldFinish) jobFinished(params, false)
            }
        }
        active.task = task
        synchronized(activeJobs) {
            activeJobs.remove(params.jobId)?.stop()
            activeJobs[params.jobId] = active
        }
        executor.execute(task)
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        synchronized(activeJobs) {
            activeJobs.remove(params.jobId)?.stop()
        }
        return true
    }

    override fun onDestroy() {
        synchronized(activeJobs) {
            activeJobs.values.forEach(ActiveBackupJob::stop)
            activeJobs.clear()
        }
        executor.shutdownNow()
        super.onDestroy()
    }

    private class ActiveBackupJob(val params: JobParameters) {
        val stopped = AtomicBoolean(false)
        lateinit var task: FutureTask<Unit>

        fun stop() {
            stopped.set(true)
            if (::task.isInitialized) task.cancel(true)
        }
    }
}

internal data class AutomaticBackupRuntime(
    val engine: AutomaticBackupEngine,
    private val closeable: AutoCloseable,
) : AutoCloseable {
    override fun close() = closeable.close()

    companion object {
        fun create(context: Context): AutomaticBackupRuntime {
            val appContext = context.applicationContext
            val store = io.github.kurdojotaro.picadoosh.core.storage.SQLiteUserCategoryStore(appContext)
            val permissionReader = io.github.kurdojotaro.picadoosh.core.storage.AndroidMediaPermissionReader(appContext)
            val catalog = io.github.kurdojotaro.picadoosh.core.storage.AndroidReadOnlyMediaCatalog(
                appContext,
                appContext.contentResolver,
            )
            val source = MediaCatalogCategorySource(catalog, permissionReader::readCurrent)
            val resolver = AndroidBackupMediaIdentityResolver(
                appContext.contentResolver,
                permissionReader::readCurrent,
                source::enumerate,
            )
            val assembler = BackupSnapshotAssembler(
                store,
                resolver,
                InstallationIdentityStore(appContext)::getOrCreate,
                moveHistoryProvider = moveHistoryForBackup(appContext, store),
            )
            return AutomaticBackupRuntime(
                AutomaticBackupEngine(
                    AndroidAutomaticBackupStateStore(appContext),
                    AndroidLocalBackupKeyVault(),
                    AndroidAutomaticBackupTreeStore(appContext.contentResolver),
                    assembler::assemble,
                ),
                store,
            )
        }
    }
}

internal fun Context.requestImportantAutomaticBackup(): Boolean =
    AutomaticBackupScheduler(applicationContext).requestImportant()

internal fun ContentResolver.persistAutomaticBackupTree(uri: Uri): Boolean = try {
    takePersistableUriPermission(
        uri,
        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
    )
    true
} catch (_: SecurityException) {
    false
} catch (_: IllegalArgumentException) {
    false
}

private fun ByteArray.sha256Bytes(): ByteArray = MessageDigest.getInstance("SHA-256").digest(this)

private fun ByteArray.sha256(): String = sha256Bytes().joinToString("") { "%02X".format(it) }
