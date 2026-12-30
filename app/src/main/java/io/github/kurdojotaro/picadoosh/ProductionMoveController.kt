package io.github.kurdojotaro.picadoosh

import android.app.PendingIntent
import android.content.Context
import android.content.pm.ApplicationInfo
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreListResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.ApprovedMoveTargetPolicy
import io.github.kurdojotaro.picadoosh.core.contracts.ExactRelativePathUpdater
import io.github.kurdojotaro.picadoosh.core.contracts.MovePreparation
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMoveMetadataSource
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalStore
import io.github.kurdojotaro.picadoosh.core.contracts.MoveCoordinatorResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecordValidator
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalService
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveRecoveryScanResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveScope
import io.github.kurdojotaro.picadoosh.core.contracts.ProductionMovePolicy
import io.github.kurdojotaro.picadoosh.core.contracts.ProductionMovePreparation
import io.github.kurdojotaro.picadoosh.core.contracts.ProductionMovePreparationResult
import io.github.kurdojotaro.picadoosh.core.contracts.ProductionMoveSession
import io.github.kurdojotaro.picadoosh.core.contracts.SingleItemMoveCoordinator
import io.github.kurdojotaro.picadoosh.core.storage.AndroidMoveWriteAccessChecker
import io.github.kurdojotaro.picadoosh.core.storage.AndroidProductionExactRelativePathUpdater
import io.github.kurdojotaro.picadoosh.core.storage.AndroidProductionMoveMetadataSource
import io.github.kurdojotaro.picadoosh.core.storage.AndroidProductionMoveWriteRequestFactory
import io.github.kurdojotaro.picadoosh.core.storage.AndroidSelectedMoveContentReader
import io.github.kurdojotaro.picadoosh.core.storage.SQLiteMoveJournalStore
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

enum class ProductionMovePhase {
    IDLE, PREPARING, PREVIEW, AWAITING_ANDROID, EXECUTING, SUCCEEDED, FAILED, UNKNOWN, BLOCKED,
}

data class ProductionMoveHistoryItem(
    val scope: MoveScope,
    val displayName: String,
    val sourcePath: String,
    val targetPath: String,
    val outcome: MoveItemOutcome,
    val isUndo: Boolean,
    val canReconcile: Boolean,
)

data class ProductionMoveUiState(
    val phase: ProductionMovePhase = ProductionMovePhase.IDLE,
    val message: String = "Taşıma seçilmedi.",
    val itemName: String? = null,
    val sourcePath: String? = null,
    val targetPath: String? = null,
    val volumeName: String? = null,
    val mediaStoreId: Long? = null,
    val ownerPackageName: String? = null,
    val history: List<ProductionMoveHistoryItem> = emptyList(),
) {
    val canConfirm: Boolean get() = phase == ProductionMovePhase.PREVIEW
    val canDecline: Boolean get() = phase == ProductionMovePhase.PREVIEW
}

/** Implemented only by the isolated st01 source set; never accepted by the release package. */
internal interface MoveAcceptanceRuntime {
    val metadata: ReadOnlyMoveMetadataSource
    val updater: ExactRelativePathUpdater
    fun targetPolicyFor(store: MoveJournalStore): (MoveApprovalEvidence) -> ApprovedMoveTargetPolicy?
    fun preparation(journal: MoveJournalService, store: MoveJournalStore): MovePreparation
    fun createWriteRequest(approval: MoveApprovalEvidence): PendingIntent
}

/**
 * Foreground-only production orchestration. Not connected to a release screen while T-14 and
 * real-media acceptance remain open. All journal/MediaStore work runs on one background executor.
 */
class ProductionMoveController internal constructor(
    context: Context,
    private val permissionProvider: () -> MediaPermissionSnapshot,
    private val executor: ExecutorService = MOVE_EXECUTOR,
    private val postToMain: (() -> Unit) -> Unit,
    private val publishState: (ProductionMoveUiState) -> Unit,
    /** The UI launcher must bind its result to this exact scope, never infer it from current state. */
    private val launchWriteAuthorization: (MoveScope, PendingIntent) -> Unit,
    private val onVerifiedMove: () -> Unit,
    private val acceptanceRuntime: MoveAcceptanceRuntime? = null,
) : AutoCloseable {
    init {
        require(acceptanceRuntime == null ||
            (context.packageName == "io.github.kurdojotaro.picadoosh.st01" &&
                context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)) {
            "Acceptance runtime is restricted to the isolated st01 APK"
        }
    }
    private val closed = AtomicBoolean(false)
    private val applicationContext = context.applicationContext
    private val store = SQLiteMoveJournalStore(context)
    private val journal = MoveJournalService(store)
    private val metadata = acceptanceRuntime?.metadata ?: AndroidProductionMoveMetadataSource(context)
    private val policy = ProductionMovePolicy { operationId ->
        (store.readAll() as? JournalStoreListResult.Found)?.records
            ?.singleOrNull { it.request.operation.operationId == operationId }
    }
    private val activePolicyFor = acceptanceRuntime?.targetPolicyFor(store) ?: policy::policyFor
    private val session = ProductionMoveSession(
        acceptanceRuntime?.preparation(journal, store)
            ?: ProductionMovePreparation(metadata, journal, store),
        SingleItemMoveCoordinator(
            journal = journal,
            metadataSource = metadata,
            writeAccessChecker = AndroidMoveWriteAccessChecker(context),
            updater = acceptanceRuntime?.updater
                ?: AndroidProductionExactRelativePathUpdater(context.contentResolver, policy),
            nowEpochMillis = System::currentTimeMillis,
            processSessionId = PROCESS_SESSION_ID,
            targetPolicyFor = activePolicyFor,
            onVerifiedMutation = { applicationContext.requestImportantAutomaticBackup() },
            selectedContentReader = AndroidSelectedMoveContentReader(context.contentResolver),
        ),
    )
    private val writeRequestFactory =
        AndroidProductionMoveWriteRequestFactory(context.contentResolver, policy)
    private var state = ProductionMoveUiState()
    private var prepared: MoveApprovalEvidence? = null
    private var awaitingSystem: MoveScope? = null
    private var ownedAttempt: MoveScope? = null

    fun prepareForward(selected: MediaCatalogItem) = submit {
        if (awaitingSystem != null || state.phase == ProductionMovePhase.EXECUTING) return@submit
        session.discardUnsubmittedPreview()
        prepared = null
        update(ProductionMoveUiState(ProductionMovePhase.PREPARING, "Medya ve hedef doğrulanıyor…"))
        publishPrepared(session.prepareForward(
            selected, permissionProvider(), newOperationId(),
        ))
    }

    fun prepareUndo(previousScope: MoveScope) = submit {
        if (awaitingSystem != null || state.phase == ProductionMovePhase.EXECUTING) return@submit
        session.discardUnsubmittedPreview()
        prepared = null
        update(ProductionMoveUiState(ProductionMovePhase.PREPARING, "Geri alma yeniden doğrulanıyor…"))
        publishPrepared(session.prepareUndo(
            previousScope, permissionProvider(), newOperationId(),
        ))
    }

    fun confirmPreview() = submit {
        if (state.phase != ProductionMovePhase.PREVIEW) return@submit
        val approval = prepared ?: return@submit
        prepared = null
        ownedAttempt?.let(session::retireClosedAttempt)
        ownedAttempt = approval.request.scope
        val result = session.confirm()
        if (result !is MoveCoordinatorResult.AwaitingSystemAuthorization) {
            update(ProductionMoveUiState(ProductionMovePhase.BLOCKED,
                "Uygulama onayı journal'a kaydedilemedi."))
            return@submit
        }
        val pending = try {
            acceptanceRuntime?.createWriteRequest(approval) ?: writeRequestFactory.create(approval)
        } catch (_: RuntimeException) {
            session.systemAuthorizationResult(approval.request.scope, granted = false)
            update(ProductionMoveUiState(ProductionMovePhase.BLOCKED,
                "Android sistem onayı başlatılamadı; medya değiştirilmedi."))
            return@submit
        }
        awaitingSystem = approval.request.scope
        update(ProductionMoveUiState(
            ProductionMovePhase.AWAITING_ANDROID,
            "Ayrı Android sistem onayı bekleniyor.",
            approval.request.approvedRevision.displayName,
            approval.request.approvedRevision.relativePath,
            approval.request.target.relativePath,
            approval.request.source.volumeName,
            approval.request.source.mediaStoreId,
            approval.expectedOwnerPackageName,
        ))
        postIfOpen { launchWriteAuthorization(approval.request.scope, pending) }
    }

    fun declinePreview() = submit {
        if (state.phase != ProductionMovePhase.PREVIEW) return@submit
        val scope = prepared?.request?.scope ?: return@submit
        ownedAttempt?.let(session::retireClosedAttempt)
        ownedAttempt = scope
        prepared = null
        val result = session.decline()
        update(ProductionMoveUiState(
            if (result is MoveCoordinatorResult.UserDeclined) ProductionMovePhase.FAILED
            else ProductionMovePhase.BLOCKED,
            if (result is MoveCoordinatorResult.UserDeclined)
                "İşlemden vazgeçildi; medya değiştirilmedi."
            else "Vazgeçme kararı kaydedilemedi; işlem durduruldu.",
        ))
        refreshHistory()
    }

    /** The Activity result is only a signal; the exact post-consent preflight runs in background. */
    fun onSystemAuthorizationResult(scope: MoveScope, granted: Boolean) = submit {
        if (awaitingSystem != scope) return@submit
        awaitingSystem = null
        when (session.systemAuthorizationResult(scope, granted)) {
            is MoveCoordinatorResult.ReadyToExecute -> {
                update(ProductionMoveUiState(ProductionMovePhase.EXECUTING,
                    "Onay sonrası kimlik ve hedef yeniden doğrulanıyor…"))
                publishExecution(session.executeAuthorized(scope, permissionProvider()) { !closed.get() })
            }
            is MoveCoordinatorResult.SystemAuthorizationDenied -> update(ProductionMoveUiState(
                ProductionMovePhase.FAILED, "Android sistem onayı reddedildi; medya değiştirilmedi.",
            )).also { refreshHistory() }
            else -> update(ProductionMoveUiState(
                ProductionMovePhase.BLOCKED, "Sistem sonucu geçerli işlemle eşleşmedi.",
            ))
        }
    }

    fun reconcileOnly(scope: MoveScope) = submit {
        publishExecution(session.reconcileOnly(scope, permissionProvider()))
    }

    fun refreshHistory() = submit {
        val records = (store.readAll() as? JournalStoreListResult.Found)?.records
        if (records == null) {
            update(state.copy(phase = ProductionMovePhase.BLOCKED,
                message = "Taşıma geçmişi güvenle okunamadı; işlem kapalı."))
            return@submit
        }
        try {
            records.forEach(MoveJournalRecordValidator::validate)
        } catch (_: RuntimeException) {
            update(state.copy(phase = ProductionMovePhase.BLOCKED,
                message = "Taşıma geçmişi bozuk; otomatik sıfırlama yapılmadı."))
            return@submit
        }
        val history = records.filter { record ->
            record.approvalEvidence?.let { activePolicyFor(it) != null } == true
        }.sortedByDescending(MoveJournalRecord::createdAtEpochMillis).take(50).map { record ->
            ProductionMoveHistoryItem(
                record.scope,
                record.request.approvedRevision.displayName,
                record.request.approvedRevision.relativePath,
                record.request.target.relativePath,
                if (record.updateDispatchedAtEpochMillis != null &&
                    record.itemOutcome == MoveItemOutcome.PENDING
                ) MoveItemOutcome.UNKNOWN else record.itemOutcome,
                record.request.operation.undoOf != null,
                record.updateDispatchedAtEpochMillis != null &&
                    (record.itemOutcome == MoveItemOutcome.UNKNOWN ||
                        (record.itemOutcome == MoveItemOutcome.PENDING &&
                            record.lastProcessSessionId != PROCESS_SESSION_ID)),
            )
        }
        update(state.copy(history = history), preserveHistory = false)
    }

    fun refreshRecoveryStatus() = submit {
        when (session.recoveryStatus()) {
            is MoveRecoveryScanResult.Available -> refreshHistory()
            is MoveRecoveryScanResult.Corrupt -> update(state.copy(
                phase = ProductionMovePhase.BLOCKED,
                message = "Journal bozuk; otomatik kurtarma yapılmadı.",
            ))
            MoveRecoveryScanResult.StorageFailure -> update(state.copy(
                phase = ProductionMovePhase.BLOCKED,
                message = "Journal açılamadı; işlem kapalı.",
            ))
        }
    }

    private fun publishPrepared(result: ProductionMovePreparationResult) {
        when (result) {
            is ProductionMovePreparationResult.Ready -> {
                prepared = result.approval
                val request = result.approval.request
                update(ProductionMoveUiState(
                    ProductionMovePhase.PREVIEW,
                    "Yalnız bu öğenin kaynak ve hedefini inceleyip açıkça onaylayın.",
                    request.approvedRevision.displayName,
                    request.approvedRevision.relativePath,
                    request.target.relativePath,
                    request.source.volumeName,
                    request.source.mediaStoreId,
                    result.approval.expectedOwnerPackageName,
                ))
            }
            is ProductionMovePreparationResult.Blocked -> update(ProductionMoveUiState(
                ProductionMovePhase.BLOCKED,
                "Kimlik, izin, hedef veya journal doğrulanamadı: ${result.reason}.",
            ))
        }
    }

    private fun publishExecution(result: MoveCoordinatorResult) {
        when (result) {
            is MoveCoordinatorResult.Succeeded -> {
                update(ProductionMoveUiState(ProductionMovePhase.SUCCEEDED,
                    "Son konum ve kimlik sorgulanarak taşıma doğrulandı."))
                postIfOpen(onVerifiedMove)
                refreshHistory()
            }
            is MoveCoordinatorResult.FailedNoMutation -> update(ProductionMoveUiState(
                ProductionMovePhase.FAILED, "Mutasyon olmadığı doğrulandı.",
            )).also { refreshHistory() }
            is MoveCoordinatorResult.Unknown -> update(ProductionMoveUiState(
                ProductionMovePhase.UNKNOWN,
                "Son durum belirsiz. Otomatik yeniden deneme yapılmadı; yalnız sorgulama mümkün.",
            )).also { refreshHistory() }
            else -> update(ProductionMoveUiState(ProductionMovePhase.BLOCKED,
                "İşlem güvenlik kapısında durdu; yeniden yazma yapılmadı."))
        }
    }

    private fun update(next: ProductionMoveUiState, preserveHistory: Boolean = true) {
        state = if (preserveHistory) next.copy(history = state.history) else next
        val snapshot = state
        postIfOpen { publishState(snapshot) }
    }

    private fun submit(action: () -> Unit) {
        if (closed.get()) return
        try {
            executor.execute {
                if (!closed.get()) {
                    try {
                        action()
                    } catch (_: RuntimeException) {
                        // A provider or journal exception may occur after dispatch. Never imply no write.
                        update(ProductionMoveUiState(
                            ProductionMovePhase.UNKNOWN,
                            "İşlem beklenmedik biçimde durdu; journal salt-okunur uzlaştırılmalı.",
                        ))
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
            // A closed Activity cannot renew an authorization or dispatch a move.
        }
    }

    private fun postIfOpen(action: () -> Unit) {
        postToMain { if (!closed.get()) action() }
    }

    private fun newOperationId(): MoveOperationId = MoveOperationId(
        (if (acceptanceRuntime == null) "" else "product-st01-") + UUID.randomUUID(),
    )

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        try {
            executor.execute {
                try {
                    ownedAttempt?.let(session::retireClosedAttempt)
                } finally {
                    store.close()
                }
            }
        } catch (_: RejectedExecutionException) {
            store.close()
        }
    }

    private companion object {
        val PROCESS_SESSION_ID = UUID.randomUUID().toString()
        // A recreated screen queues behind cleanup and any already-dispatched update.
        val MOVE_EXECUTOR: ExecutorService = Executors.newSingleThreadExecutor()
    }
}
