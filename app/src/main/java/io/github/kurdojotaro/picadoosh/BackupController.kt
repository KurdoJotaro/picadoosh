package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryStore
import io.github.kurdojotaro.picadoosh.core.storage.EncryptedMetadataSnapshotCodec
import io.github.kurdojotaro.picadoosh.core.storage.UserCategoryBackupDecodeResult
import io.github.kurdojotaro.picadoosh.core.storage.UserCategoryBackupDecoder
import io.github.kurdojotaro.picadoosh.core.storage.UserCategoryRestoreApplyResult
import io.github.kurdojotaro.picadoosh.core.storage.UserCategoryRestorePlan
import io.github.kurdojotaro.picadoosh.core.storage.UserCategoryRestorePlanResult
import io.github.kurdojotaro.picadoosh.core.storage.UserCategoryRestorePlanner
import io.github.kurdojotaro.picadoosh.core.storage.UserCategoryRestoreTarget
import io.github.kurdojotaro.picadoosh.core.storage.UserCategorySnapshotResult
import io.github.kurdojotaro.picadoosh.core.storage.UserCategorySnapshotService
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class BackupPhase {
    IDLE,
    WAITING_FOR_EXPORT_DESTINATION,
    EXPORTING,
    EXPORT_SUCCEEDED,
    WAITING_FOR_RESTORE_DOCUMENT,
    VERIFYING_RESTORE,
    PREVIEW_READY,
    RESTORING,
    RESTORE_SUCCEEDED,
    ERROR,
}

enum class BackupFailure {
    PASSWORD_INVALID,
    PASSWORDS_DO_NOT_MATCH,
    DOCUMENT_CANCELLED,
    DOCUMENT_IO,
    BACKUP_DATA_UNAVAILABLE,
    MEDIA_SCOPE_CHANGED,
    AUTHENTICATION_FAILED,
    UNSUPPORTED_BACKUP,
    MALFORMED_BACKUP,
    RESTORE_CONFLICT,
    RESTORE_STORAGE_FAILURE,
}

data class BackupExportSummary(
    val categoryCount: Int,
    val decisionCount: Int,
    val verifiedDecisionCount: Int,
    val reviewNeededCount: Int,
)

data class BackupRestorePreviewUi(
    val categoriesToAdd: Int,
    val decisionsToAdd: Int,
    val unchangedCount: Int,
    val conflictCount: Int,
    val reviewNeededCount: Int,
    val moveHistoryToAdd: Int = 0,
) {
    val hasApplicableChanges: Boolean
        get() = categoriesToAdd + decisionsToAdd + moveHistoryToAdd > 0
}

data class BackupRestoreSummary(
    val appliedCategoryCount: Int,
    val appliedDecisionCount: Int,
    val skippedCount: Int,
    val errorCount: Int,
    val appliedMoveHistoryCount: Int = 0,
)

data class BackupUiState(
    val phase: BackupPhase = BackupPhase.IDLE,
    val failure: BackupFailure? = null,
    val exportSummary: BackupExportSummary? = null,
    val restorePreview: BackupRestorePreviewUi? = null,
    val restoreSummary: BackupRestoreSummary? = null,
) {
    val busy: Boolean
        get() = phase == BackupPhase.EXPORTING ||
            phase == BackupPhase.VERIFYING_RESTORE ||
            phase == BackupPhase.RESTORING
}

sealed interface BackupDocumentReadResult {
    data class Success(val bytes: ByteArray) : BackupDocumentReadResult

    data object MissingOrUnreadable : BackupDocumentReadResult

    data object TooLarge : BackupDocumentReadResult
}

interface BackupDocumentStore {
    fun write(documentId: String, bytes: ByteArray): Boolean

    fun read(documentId: String): BackupDocumentReadResult
}

sealed interface BackupMediaProofResult {
    data class Success(val sha256ByStableKey: Map<String, String>) : BackupMediaProofResult

    data object PermissionOrCatalogChanged : BackupMediaProofResult

    data object Failure : BackupMediaProofResult
}

sealed interface BackupMediaVerificationResult {
    data class Success(val verifiedDecisionEntityIds: Set<String>) :
        BackupMediaVerificationResult

    data object PermissionOrCatalogChanged : BackupMediaVerificationResult

    data object Failure : BackupMediaVerificationResult
}

interface BackupMediaIdentityResolver {
    fun createProofs(decisions: List<CategoryDecision>): BackupMediaProofResult

    fun verify(
        decisions: List<CategoryDecision>,
        sha256ByDecisionEntityId: Map<String, String>,
    ): BackupMediaVerificationResult
}

sealed interface BackupSnapshotAssemblyResult {
    data class Success(
        val snapshot: io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot,
        val summary: BackupExportSummary,
    ) : BackupSnapshotAssemblyResult

    data object MediaScopeChanged : BackupSnapshotAssemblyResult

    data object Failure : BackupSnapshotAssemblyResult
}

/** Reads category metadata once so proof generation, encrypted payload and summary stay aligned. */
class BackupSnapshotAssembler(
    private val store: UserCategoryStore,
    private val mediaIdentityResolver: BackupMediaIdentityResolver,
    private val installationIdProvider: () -> String,
    private val now: () -> Long = System::currentTimeMillis,
    private val moveHistoryProvider: (Long, String) ->
        List<io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord>? = { _, _ -> emptyList() },
) {
    fun assemble(): BackupSnapshotAssemblyResult {
        val current = when (val read = store.readAll()) {
            is UserCategoryReadResult.Success -> read.snapshot
            UserCategoryReadResult.Corrupt,
            UserCategoryReadResult.Failure,
            -> return BackupSnapshotAssemblyResult.Failure
        }
        val proofs = when (val result = mediaIdentityResolver.createProofs(current.decisions)) {
            is BackupMediaProofResult.Success -> result.sha256ByStableKey
            BackupMediaProofResult.PermissionOrCatalogChanged ->
                return BackupSnapshotAssemblyResult.MediaScopeChanged
            BackupMediaProofResult.Failure -> return BackupSnapshotAssemblyResult.Failure
        }
        val timestamp = now()
        val installationId = installationIdProvider()
        val snapshot = when (
            val result = UserCategorySnapshotService(store).createSnapshot(
                snapshot = current,
                createdAtEpochMillis = timestamp,
                sourceInstallationId = installationId,
                contentHashesByStableKey = proofs,
            )
        ) {
            is UserCategorySnapshotResult.Success -> result.snapshot
            UserCategorySnapshotResult.Corrupt,
            UserCategorySnapshotResult.StorageFailure,
            -> return BackupSnapshotAssemblyResult.Failure
        }
        val moveHistory = moveHistoryProvider(timestamp, installationId)
            ?: return BackupSnapshotAssemblyResult.Failure
        val combined = try {
            snapshot.copy(records = snapshot.records + moveHistory)
        } catch (_: IllegalArgumentException) {
            return BackupSnapshotAssemblyResult.Failure
        }
        return BackupSnapshotAssemblyResult.Success(
            snapshot = combined,
            summary = BackupExportSummary(
                categoryCount = current.categories.size,
                decisionCount = current.decisions.size,
                verifiedDecisionCount = current.decisions.count {
                    it.media.stableKey in proofs
                },
                reviewNeededCount = current.decisions.count {
                    it.media.stableKey !in proofs
                },
            ),
        )
    }
}

class BackupController(
    private val store: UserCategoryStore,
    private val restoreTarget: UserCategoryRestoreTarget,
    private val documentStore: BackupDocumentStore,
    private val mediaIdentityResolver: BackupMediaIdentityResolver,
    private val installationIdProvider: () -> String,
    private val publishState: (BackupUiState) -> Unit,
    private val onRestoreApplied: () -> Unit,
    private val codec: EncryptedMetadataSnapshotCodec = EncryptedMetadataSnapshotCodec(),
    private val now: () -> Long = System::currentTimeMillis,
    private val executor: Executor = Executors.newSingleThreadExecutor(),
    private val moveHistoryProvider: (Long, String) ->
        List<io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord>? = { _, _ -> emptyList() },
    private val snapshotAssembler: BackupSnapshotAssembler = BackupSnapshotAssembler(
        store,
        mediaIdentityResolver,
        installationIdProvider,
        now,
        moveHistoryProvider,
    ),
) : AutoCloseable {
    private val closed = AtomicBoolean(false)
    private val operationSequence = AtomicLong(0)
    private val operationContext = ThreadLocal<Long?>()

    @Volatile
    private var state = BackupUiState()

    @Volatile
    private var pendingPassword: CharArray? = null

    @Volatile
    private var pendingRestorePlan: UserCategoryRestorePlan? = null

    @Volatile
    private var activeOperationId = 0L

    @Volatile
    private var activeThread: Thread? = null

    fun prepareExport(password: CharArray, confirmation: CharArray): Boolean {
        if (!isPasswordValid(password)) {
            password.clearSensitive()
            confirmation.clearSensitive()
            publishFailure(BackupFailure.PASSWORD_INVALID)
            return false
        }
        if (!password.contentEquals(confirmation)) {
            password.clearSensitive()
            confirmation.clearSensitive()
            publishFailure(BackupFailure.PASSWORDS_DO_NOT_MATCH)
            return false
        }
        replacePendingPassword(password)
        confirmation.clearSensitive()
        publish(BackupUiState(phase = BackupPhase.WAITING_FOR_EXPORT_DESTINATION))
        return true
    }

    fun exportTo(documentId: String) {
        val password = takePendingPassword() ?: run {
            publishFailure(BackupFailure.PASSWORD_INVALID)
            return
        }
        publish(BackupUiState(phase = BackupPhase.EXPORTING))
        execute {
            try {
                val assembled = when (val result = snapshotAssembler.assemble()) {
                    is BackupSnapshotAssemblyResult.Success -> result
                    BackupSnapshotAssemblyResult.MediaScopeChanged ->
                        return@execute publishFailure(BackupFailure.MEDIA_SCOPE_CHANGED)
                    BackupSnapshotAssemblyResult.Failure ->
                        return@execute publishFailure(BackupFailure.BACKUP_DATA_UNAVAILABLE)
                }
                val snapshot = assembled.snapshot
                val encrypted = codec.encrypt(snapshot, password)
                if (!documentStore.write(documentId, encrypted)) {
                    return@execute publishFailure(BackupFailure.DOCUMENT_IO)
                }
                val verified = when (val readBack = documentStore.read(documentId)) {
                    is BackupDocumentReadResult.Success -> codec.decrypt(readBack.bytes, password)
                    BackupDocumentReadResult.MissingOrUnreadable,
                    BackupDocumentReadResult.TooLarge,
                    -> return@execute publishFailure(BackupFailure.DOCUMENT_IO)
                }
                if (verified !is MetadataSnapshotReadResult.Success ||
                    verified.snapshot != snapshot.copy(records = snapshot.canonicalRecords())
                ) {
                    return@execute publishFailure(BackupFailure.DOCUMENT_IO)
                }
                publish(
                    BackupUiState(
                        phase = BackupPhase.EXPORT_SUCCEEDED,
                        exportSummary = BackupExportSummary(
                            categoryCount = assembled.summary.categoryCount,
                            decisionCount = assembled.summary.decisionCount,
                            verifiedDecisionCount = assembled.summary.verifiedDecisionCount,
                            reviewNeededCount = assembled.summary.reviewNeededCount,
                        ),
                    ),
                )
            } catch (_: RuntimeException) {
                publishFailure(BackupFailure.BACKUP_DATA_UNAVAILABLE)
            } finally {
                password.clearSensitive()
            }
        }
    }

    fun prepareRestore(password: CharArray): Boolean {
        if (!isPasswordValid(password)) {
            password.clearSensitive()
            publishFailure(BackupFailure.PASSWORD_INVALID)
            return false
        }
        replacePendingPassword(password)
        pendingRestorePlan = null
        publish(BackupUiState(phase = BackupPhase.WAITING_FOR_RESTORE_DOCUMENT))
        return true
    }

    fun previewRestore(documentId: String) {
        val password = takePendingPassword() ?: run {
            publishFailure(BackupFailure.PASSWORD_INVALID)
            return
        }
        publish(BackupUiState(phase = BackupPhase.VERIFYING_RESTORE))
        execute {
            try {
                val encrypted = when (val result = documentStore.read(documentId)) {
                    is BackupDocumentReadResult.Success -> result.bytes
                    BackupDocumentReadResult.MissingOrUnreadable ->
                        return@execute publishFailure(BackupFailure.DOCUMENT_IO)
                    BackupDocumentReadResult.TooLarge ->
                        return@execute publishFailure(BackupFailure.MALFORMED_BACKUP)
                }
                val snapshot = when (val result = codec.decrypt(encrypted, password)) {
                    is MetadataSnapshotReadResult.Success -> result.snapshot
                    is MetadataSnapshotReadResult.Rejected -> {
                        val failure = when (result.issue) {
                            io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotIssue.AUTHENTICATION_FAILED ->
                                BackupFailure.AUTHENTICATION_FAILED
                            io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotIssue.UNSUPPORTED_FORMAT,
                            io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotIssue.UNSUPPORTED_SCHEMA,
                            -> BackupFailure.UNSUPPORTED_BACKUP
                            else -> BackupFailure.MALFORMED_BACKUP
                        }
                        return@execute publishFailure(failure)
                    }
                }
                val decoded = when (val result = UserCategoryBackupDecoder.decode(snapshot)) {
                    is UserCategoryBackupDecodeResult.Success -> result
                    UserCategoryBackupDecodeResult.UnsupportedContent ->
                        return@execute publishFailure(BackupFailure.UNSUPPORTED_BACKUP)
                    UserCategoryBackupDecodeResult.Malformed ->
                        return@execute publishFailure(BackupFailure.MALFORMED_BACKUP)
                }
                val verified = when (
                    val result = mediaIdentityResolver.verify(
                        decoded.snapshot.decisions,
                        decoded.decisionProofs,
                    )
                ) {
                    is BackupMediaVerificationResult.Success -> result.verifiedDecisionEntityIds
                    BackupMediaVerificationResult.PermissionOrCatalogChanged ->
                        return@execute publishFailure(BackupFailure.MEDIA_SCOPE_CHANGED)
                    BackupMediaVerificationResult.Failure ->
                        return@execute publishFailure(BackupFailure.BACKUP_DATA_UNAVAILABLE)
                }
                when (val result = UserCategoryRestorePlanner(store).preview(snapshot, verified)) {
                    is UserCategoryRestorePlanResult.Ready -> {
                        pendingRestorePlan = result.plan
                        publish(
                            BackupUiState(
                                phase = BackupPhase.PREVIEW_READY,
                                restorePreview = result.plan.toUiPreview(),
                            ),
                        )
                    }
                    is UserCategoryRestorePlanResult.Rejected -> publishFailure(
                        when (result.issue) {
                            io.github.kurdojotaro.picadoosh.core.storage.UserCategoryRestoreIssue.UNSUPPORTED_CONTENT ->
                                BackupFailure.UNSUPPORTED_BACKUP
                            io.github.kurdojotaro.picadoosh.core.storage.UserCategoryRestoreIssue.MALFORMED_CONTENT ->
                                BackupFailure.MALFORMED_BACKUP
                            io.github.kurdojotaro.picadoosh.core.storage.UserCategoryRestoreIssue.STORAGE_UNAVAILABLE ->
                                BackupFailure.BACKUP_DATA_UNAVAILABLE
                        },
                    )
                }
            } catch (_: RuntimeException) {
                publishFailure(BackupFailure.MALFORMED_BACKUP)
            } finally {
                password.clearSensitive()
            }
        }
    }

    fun confirmRestore() {
        val plan = pendingRestorePlan ?: run {
            publishFailure(BackupFailure.RESTORE_CONFLICT)
            return
        }
        pendingRestorePlan = null
        publish(state.copy(phase = BackupPhase.RESTORING, failure = null))
        execute {
            when (val result = restoreTarget.applyRestorePlan(plan)) {
                is UserCategoryRestoreApplyResult.Applied -> {
                    onRestoreApplied()
                    publish(
                        BackupUiState(
                            phase = BackupPhase.RESTORE_SUCCEEDED,
                            restoreSummary = BackupRestoreSummary(
                                appliedCategoryCount = result.categoryCount,
                                appliedDecisionCount = result.decisionCount,
                                appliedMoveHistoryCount = result.moveHistoryCount,
                                skippedCount = plan.skippedCount,
                                errorCount = 0,
                            ),
                        ),
                    )
                }
                UserCategoryRestoreApplyResult.NoChanges -> publish(
                    BackupUiState(
                        phase = BackupPhase.RESTORE_SUCCEEDED,
                        restoreSummary = BackupRestoreSummary(
                            appliedCategoryCount = 0,
                            appliedDecisionCount = 0,
                            skippedCount = plan.skippedCount,
                            errorCount = 0,
                        ),
                    ),
                )
                UserCategoryRestoreApplyResult.Conflict ->
                    publishFailure(BackupFailure.RESTORE_CONFLICT)
                UserCategoryRestoreApplyResult.Failure ->
                    publishFailure(BackupFailure.RESTORE_STORAGE_FAILURE)
            }
        }
    }

    fun cancelPendingAction() {
        if (state.phase == BackupPhase.RESTORING) return
        if (state.busy) {
            activeOperationId = operationSequence.incrementAndGet()
            activeThread?.interrupt()
        }
        takePendingPassword()?.clearSensitive()
        pendingRestorePlan = null
        publish(BackupUiState(failure = BackupFailure.DOCUMENT_CANCELLED))
    }

    fun dismissStatus() {
        if (!state.busy) {
            pendingRestorePlan = null
            publish(BackupUiState())
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        takePendingPassword()?.clearSensitive()
        pendingRestorePlan = null
        activeOperationId = operationSequence.incrementAndGet()
        activeThread?.interrupt()
        (executor as? ExecutorService)?.shutdownNow()
        store.close()
    }

    private fun execute(action: () -> Unit) {
        if (closed.get()) return
        val operationId = operationSequence.incrementAndGet()
        activeOperationId = operationId
        executor.execute {
            operationContext.set(operationId)
            activeThread = Thread.currentThread()
            try {
                if (!closed.get() && operationId == activeOperationId) action()
            } finally {
                if (activeOperationId == operationId) activeThread = null
                operationContext.remove()
            }
        }
    }

    private fun replacePendingPassword(password: CharArray) {
        pendingPassword?.clearSensitive()
        pendingPassword = password.copyOf()
        password.clearSensitive()
    }

    private fun takePendingPassword(): CharArray? = pendingPassword.also {
        pendingPassword = null
    }

    private fun publishFailure(failure: BackupFailure) {
        pendingRestorePlan = null
        publish(BackupUiState(phase = BackupPhase.ERROR, failure = failure))
    }

    private fun publish(next: BackupUiState) {
        if (closed.get()) return
        val operationId = operationContext.get()
        if (operationId != null && operationId != activeOperationId) return
        state = next
        publishState(next)
    }

    private fun isPasswordValid(password: CharArray): Boolean =
        password.size in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH &&
            password.any { !it.isWhitespace() }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 12
        const val MAX_PASSWORD_LENGTH = 1024
    }
}

private fun UserCategoryRestorePlan.toUiPreview() = BackupRestorePreviewUi(
    categoriesToAdd = categoriesToAdd.size,
    decisionsToAdd = decisionsToAdd.size,
    unchangedCount = unchangedCount,
    conflictCount = conflictEntityIds.size,
    reviewNeededCount = reviewEntityIds.size,
    moveHistoryToAdd = moveHistoryToAdd.size,
)

internal fun CategoryDecision.backupEntityId(): String = listOf(
    categoryId.value,
    media.volumeName,
    media.mediaStoreId.toString(),
).joinToString("/")

private fun CharArray.clearSensitive() = fill('\u0000')
