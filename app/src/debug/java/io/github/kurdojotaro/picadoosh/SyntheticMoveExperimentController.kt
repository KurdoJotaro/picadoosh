package io.github.kurdojotaro.picadoosh

import android.app.PendingIntent
import android.content.Context
import io.github.kurdojotaro.picadoosh.core.contracts.M0SyntheticMovePolicy
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveCoordinatorResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalLookupResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalService
import io.github.kurdojotaro.picadoosh.core.contracts.MoveMediaReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveRecoveryDisposition
import io.github.kurdojotaro.picadoosh.core.contracts.MoveRecoveryScanResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveScope
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetOptionId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveVolumeReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.SingleItemMoveCoordinator
import io.github.kurdojotaro.picadoosh.core.contracts.SyntheticFixtureCandidate
import io.github.kurdojotaro.picadoosh.core.contracts.SyntheticFixtureKey
import io.github.kurdojotaro.picadoosh.core.storage.AndroidExactRelativePathUpdater
import io.github.kurdojotaro.picadoosh.core.storage.AndroidMoveWriteAccessChecker
import io.github.kurdojotaro.picadoosh.core.storage.AndroidMoveWriteRequestFactory
import io.github.kurdojotaro.picadoosh.core.storage.AndroidReadOnlyMoveMetadataSource
import io.github.kurdojotaro.picadoosh.core.storage.AndroidSyntheticFixtureDiscovery
import io.github.kurdojotaro.picadoosh.core.storage.SQLiteMoveJournalStore
import io.github.kurdojotaro.picadoosh.core.storage.SyntheticFixtureDiscoveryResult
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

/** Owns only the explicit synthetic DEV-04A flow; ordinary gallery lifecycle stays separate. */
class SyntheticMoveExperimentController(
    context: Context,
    private val permissionProvider: () -> MediaPermissionSnapshot,
    private val executor: Executor,
    private val postToMain: (() -> Unit) -> Unit,
    private val publishState: (MoveExperimentUiState) -> Unit,
    private val launchWriteAuthorization: (PendingIntent) -> Unit,
) : AutoCloseable {
    private val closed = AtomicBoolean(false)
    private val journalStore = SQLiteMoveJournalStore(context)
    private val journal = MoveJournalService(journalStore)
    private val metadata = AndroidReadOnlyMoveMetadataSource(context)
    private val discovery = AndroidSyntheticFixtureDiscovery(metadata)
    private val writeRequestFactory = AndroidMoveWriteRequestFactory(context.contentResolver)
    private val coordinator = SingleItemMoveCoordinator(
        journal = journal,
        metadataSource = metadata,
        writeAccessChecker = AndroidMoveWriteAccessChecker(context),
        updater = AndroidExactRelativePathUpdater(context.contentResolver),
        nowEpochMillis = System::currentTimeMillis,
        processSessionId = UUID.randomUUID().toString(),
    )

    private var state = MoveExperimentUiState()
    private var selectedFixture: SyntheticFixtureCandidate? = null
    private var pendingApproval: MoveApprovalEvidence? = null
    private var lastSuccessfulApproval: MoveApprovalEvidence? = null
    private var recoveryScope: MoveScope? = null

    fun refreshRecoveryStatus(requiredContentUri: String? = null) {
        if (closed.get()) return
        when (val scan = coordinator.recoveryStatus()) {
            is MoveRecoveryScanResult.Available -> {
                val relevant = if (requiredContentUri == null) scan else scan.copy(
                    assessments = scan.assessments.filter { assessment ->
                        (journal.read(assessment.scope) as? MoveJournalLookupResult.Found)
                            ?.record?.request?.source?.contentUri == requiredContentUri
                    },
                )
                publishRecovery(relevant)
            }
            is MoveRecoveryScanResult.Corrupt -> fail("Taşıma journal'ı bozuk; otomatik sıfırlama yapılmadı.")
            MoveRecoveryScanResult.StorageFailure -> fail("Taşıma journal'ı açılamadı; işlem kapalı.")
        }
    }

    fun discover(key: SyntheticFixtureKey, requiredContentUri: String? = null) {
        if (closed.get()) return
        update(MoveExperimentUiState(status = "Sentetik fixture doğrulanıyor…", busy = true))
        executeInBackground {
            val result = discovery.findSource(
                M0SyntheticMovePolicy.fixture(key),
                permissionProvider(),
            )
            postIfOpen {
                if (requiredContentUri != null &&
                    (result !is SyntheticFixtureDiscoveryResult.Found ||
                        result.candidate.source.contentUri != requiredContentUri)
                ) {
                    fail("Seçili medya doğrulanmış fixture URI'siyle eşleşmiyor; işlem kapalı.")
                } else {
                    publishDiscovery(result)
                }
            }
        }
    }

    fun selectTarget(option: String) {
        if (closed.get()) return
        val candidate = selectedFixture ?: return
        val approval = try {
            candidate.approvalFor(
                operationId = MoveOperationId(UUID.randomUUID().toString()),
                targetOptionId = MoveTargetOptionId(option),
            )
        } catch (_: IllegalArgumentException) {
            fail("Hedef onaylı ST-01 seçeneklerinden biri değil.")
            return
        }
        pendingApproval = approval
        update(
            state.copy(
                targetSummary = approval.targetSummary(),
                selectedTargetOption = option,
                approvalPrepared = true,
                status = "Kaynak ve hedef özetini inceleyin; henüz yazma isteği başlatılmadı.",
                canPrepareUndo = false,
                canReconcile = false,
            ),
        )
    }

    fun confirmPreparedMove() {
        if (closed.get()) return
        val approval = pendingApproval ?: return
        update(state.copy(busy = true, status = "Uygulama onayı journal'a kaydediliyor…"))
        when (coordinator.recordUserDecision(approval, approved = true)) {
            is MoveCoordinatorResult.AwaitingSystemAuthorization -> launchSystemAuthorization(approval)
            else -> {
                pendingApproval = null
                fail("Uygulama onayı güvenli journal'a kaydedilemedi.")
            }
        }
    }

    fun declinePreparedMove() {
        if (closed.get()) return
        val approval = pendingApproval ?: return
        update(state.copy(busy = true, status = "Vazgeçme kararı journal'a kaydediliyor…"))
        when (coordinator.recordUserDecision(approval, approved = false)) {
            is MoveCoordinatorResult.UserDeclined -> {
                pendingApproval = null
                clearPrepared(
                    message = "İşlemden vazgeçildi; medya değiştirilmedi.",
                    undoRemainsAvailable = approval.request.operation.undoOf != null,
                )
            }
            else -> {
                pendingApproval = null
                resetForRediscovery("Vazgeçme kararı güvenli journal'a kaydedilemedi; işlem kapatıldı.")
            }
        }
    }

    fun onSystemAuthorizationResult(granted: Boolean) {
        if (closed.get()) return
        val approval = pendingApproval ?: return
        when (coordinator.recordSystemAuthorization(approval.request.scope, granted)) {
            is MoveCoordinatorResult.ReadyToExecute -> executePreparedMove(approval)
            is MoveCoordinatorResult.SystemAuthorizationDenied -> {
                pendingApproval = null
                clearPrepared(
                    message = "Android sistem onayı reddedildi; medya değiştirilmedi.",
                    undoRemainsAvailable = approval.request.operation.undoOf != null,
                )
            }
            else -> {
                pendingApproval = null
                resetForRediscovery("Sistem onayı journal ile eşleştirilemedi; işlem durduruldu.")
            }
        }
    }

    fun prepareUndo() {
        if (closed.get()) return
        val previous = lastSuccessfulApproval ?: return
        update(state.copy(busy = true, status = "Geri alma için güncel fixture tekrar doğrulanıyor…"))
        executeInBackground {
            val candidate = readUndoCandidate(previous)
            postIfOpen {
                if (candidate == null) {
                    lastSuccessfulApproval = null
                    resetForRediscovery(
                        "Geri alma kaynağı değişmiş veya doğrulanamıyor; geri alma güvenle durduruldu.",
                    )
                } else {
                    publishUndo(previous, candidate)
                }
            }
        }
    }

    fun reconcile() {
        if (closed.get()) return
        val scope = recoveryScope ?: return
        update(state.copy(busy = true, status = "Belirsiz işlem salt-okunur uzlaştırılıyor…"))
        executeInBackground {
            val result = coordinator.reconcilePending(scope, permissionProvider())
            postIfOpen {
                when (result) {
                    is MoveCoordinatorResult.Succeeded -> {
                        recoveryScope = null
                        val approval = result.record.approvalEvidence
                        if (approval == null) {
                            resetForRediscovery("Uzlaştırma kaydı eksik; işlem yeniden çalıştırılmadı.")
                        } else {
                            publishSuccess(approval, "Uzlaştırma tamamlandı. ")
                        }
                    }
                    is MoveCoordinatorResult.FailedNoMutation -> {
                        recoveryScope = null
                        resetForRediscovery("Uzlaştırma: mutasyon olmadığı doğrulandı.")
                    }
                    else -> update(
                        state.copy(
                            status = "Uzlaştırma sonucu UNKNOWN; otomatik tekrar yapılmadı.",
                            busy = false,
                            canReconcile = true,
                        ),
                    )
                }
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        try {
            executor.execute { journalStore.close() }
        } catch (_: RejectedExecutionException) {
            journalStore.close()
        }
    }

    private fun launchSystemAuthorization(approval: MoveApprovalEvidence) {
        try {
            launchWriteAuthorization(writeRequestFactory.create(approval))
            update(
                state.copy(
                    status = "Uygulama onayı kaydedildi; ayrı Android sistem onayı bekleniyor.",
                ),
            )
        } catch (_: RuntimeException) {
            coordinator.recordSystemAuthorization(approval.request.scope, granted = false)
            pendingApproval = null
            clearPrepared(
                message = "Android yazma onayı başlatılamadı; medya değiştirilmedi.",
                undoRemainsAvailable = approval.request.operation.undoOf != null,
            )
        }
    }

    private fun executePreparedMove(approval: MoveApprovalEvidence) {
        update(state.copy(status = "Onay sonrası preflight yeniden doğrulanıyor…"))
        executeInBackground {
            val result = coordinator.executeAuthorized(approval.request.scope, permissionProvider())
            postIfOpen { publishExecution(approval, result) }
        }
    }

    private fun publishExecution(
        approval: MoveApprovalEvidence,
        result: MoveCoordinatorResult,
    ) {
        pendingApproval = null
        when (result) {
            is MoveCoordinatorResult.Succeeded -> publishSuccess(approval)
            is MoveCoordinatorResult.FailedNoMutation -> resetForRediscovery(
                "Mutasyon olmadığı güvenilir biçimde doğrulandı.",
            )
            is MoveCoordinatorResult.Unknown -> {
                recoveryScope = approval.request.scope
                update(
                    state.copy(
                        status = "Son durum belirsiz (UNKNOWN). Otomatik tekrar yapılmadı.",
                        approvalPrepared = false,
                        busy = false,
                        canPrepareUndo = false,
                        canReconcile = true,
                    ),
                )
            }
            is MoveCoordinatorResult.Blocked -> resetForRediscovery(
                "Taşıma güvenlik kapısında durdu: ${result.reason}",
            )
            else -> resetForRediscovery("Beklenmeyen taşıma durumu; medya tekrar değiştirilmedi.")
        }
    }

    private fun publishSuccess(approval: MoveApprovalEvidence, prefix: String = "") {
        lastSuccessfulApproval = approval
        if (approval.request.operation.undoOf == null) {
            update(
                state.copy(
                    status = prefix + "Taşıma son durum sorgusu ve sentetik SHA-256 ile doğrulandı.",
                    approvalPrepared = false,
                    busy = false,
                    canPrepareUndo = true,
                    canReconcile = false,
                ),
            )
        } else {
            update(
                MoveExperimentUiState(
                    status = prefix + "Geri alma son durum sorgusu ve sentetik SHA-256 ile doğrulandı.",
                ),
            )
        }
    }

    private fun publishDiscovery(result: SyntheticFixtureDiscoveryResult) {
        when (result) {
            is SyntheticFixtureDiscoveryResult.Found -> {
                selectedFixture = result.candidate
                pendingApproval = null
                update(
                    MoveExperimentUiState(
                        status = "Fixture sahibi, kimliği ve SHA-256 değeri doğrulandı. Hedef A veya B'yi açıkça seçin.",
                        sourceSummary = result.candidate.sourceSummary(),
                    ),
                )
            }
            SyntheticFixtureDiscoveryResult.Missing -> fail("Fixture bulunamadı.")
            SyntheticFixtureDiscoveryResult.Ambiguous -> fail("Aynı isim ve yolda birden fazla fixture var; işlem kapalı.")
            SyntheticFixtureDiscoveryResult.InsufficientVisibility -> fail("Bu medya türü için tam okuma görünürlüğü gerekli.")
            SyntheticFixtureDiscoveryResult.InvalidFixture -> fail("Fixture sahipliği, snapshot'ı veya SHA-256 değeri uyuşmuyor.")
            SyntheticFixtureDiscoveryResult.Error -> fail("Fixture doğrulaması hata verdi; işlem kapalı.")
        }
    }

    private fun publishRecovery(scan: MoveRecoveryScanResult.Available) {
        val pending = scan.assessments.filter {
            it.disposition == MoveRecoveryDisposition.RECONCILIATION_REQUIRED
        }
        val explicitResume = scan.assessments.filter {
            it.disposition == MoveRecoveryDisposition.EXPLICIT_RESUME_REQUIRED
        }
        val terminal = scan.assessments.filter {
            it.disposition == MoveRecoveryDisposition.TERMINAL
        }
        when {
            pending.size == 1 -> {
                recoveryScope = pending.single().scope
                update(
                    state.copy(
                        status = "Önceki süreçten belirsiz işlem bulundu; yalnız açık uzlaştırma yapılabilir.",
                        canReconcile = true,
                    ),
                )
            }
            pending.size > 1 -> update(
                state.copy(status = "Birden fazla belirsiz işlem bulundu; otomatik seçim yapılmadı."),
            )
            explicitResume.isNotEmpty() -> update(
                state.copy(
                    status = "Önceki süreçte dispatch öncesi kalan işlem bulundu; eski onay otomatik sürdürülmedi.",
                ),
            )
            terminal.isNotEmpty() -> recoverTerminalUndo(terminal.map { it.scope })
        }
    }

    private fun recoverTerminalUndo(scopes: List<MoveScope>) {
        update(MoveExperimentUiState(status = "Önceki başarılı taşıma Undo için yeniden doğrulanıyor…", busy = true))
        executeInBackground {
            val successfulApprovals = scopes.mapNotNull { scope ->
                val record = (journal.read(scope) as? MoveJournalLookupResult.Found)?.record
                    ?: return@mapNotNull null
                record.approvalEvidence?.takeIf { record.itemOutcome == MoveItemOutcome.SUCCEEDED }
            }
            val recoverable = unreversedSuccessfulForwards(successfulApprovals).mapNotNull { approval ->
                readUndoCandidate(approval)?.let { approval to it }
            }
            postIfOpen {
                when (recoverable.size) {
                    1 -> {
                        val (approval, candidate) = recoverable.single()
                        lastSuccessfulApproval = approval
                        update(
                            MoveExperimentUiState(
                                status = "Önceki başarılı sentetik taşıma yeniden doğrulandı; " +
                                    "Undo yeni uygulama ve sistem onaylarıyla hazırlanabilir.",
                                sourceSummary = candidate.sourceSummary(),
                                canPrepareUndo = true,
                            ),
                        )
                    }
                    0 -> update(
                        MoveExperimentUiState(
                            status = "Tamamlanmış işlem kaydı bulundu; güvenli ve açık bir Undo adayı doğrulanamadı.",
                        ),
                    )
                    else -> update(
                        MoveExperimentUiState(
                            status = "Birden fazla güvenli Undo adayı bulundu; otomatik seçim yapılmadı.",
                        ),
                    )
                }
            }
        }
    }

    private fun readUndoCandidate(previous: MoveApprovalEvidence): SyntheticFixtureCandidate? {
        val item = (metadata.readItem(previous.request.source.contentUri) as? MoveMediaReadResult.Found)?.item
            ?: return null
        val volume = (metadata.readVolume(previous.request.source.volumeName) as? MoveVolumeReadResult.Available)?.snapshot
            ?: return null
        val fixture = M0SyntheticMovePolicy.fixtureFor(previous) ?: return null
        if (
            item.displayName != fixture.displayName ||
            item.mimeType != fixture.mimeType ||
            item.sizeBytes != fixture.sizeBytes ||
            item.relativePath != previous.request.target.relativePath ||
            item.syntheticContentSha256?.equals(fixture.sha256, true) != true ||
            item.ownerPackageName != M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID ||
            item.generationModified == null
        ) {
            return null
        }
        return SyntheticFixtureCandidate(
            fixture = fixture,
            source = previous.request.source,
            revision = previous.request.approvedRevision.copy(
                relativePath = item.relativePath,
                modifiedEpochSeconds = item.modifiedEpochSeconds,
                generationModified = item.generationModified,
            ),
            volume = volume,
            ownerPackageName = requireNotNull(item.ownerPackageName),
        )
    }

    private fun publishUndo(
        previous: MoveApprovalEvidence,
        candidate: SyntheticFixtureCandidate,
    ) {
        val approval = candidate.approvalFor(
            operationId = MoveOperationId(UUID.randomUUID().toString()),
            targetOptionId = MoveTargetOptionId("UNDO-FIXTURE-SOURCE"),
            undoOf = previous.request.operation.operationId,
        )
        selectedFixture = candidate
        pendingApproval = approval
        update(
            MoveExperimentUiState(
                status = "Geri alma yeni bir işlemdir. Özeti inceleyip yeniden onaylayın.",
                sourceSummary = candidate.sourceSummary(),
                targetSummary = approval.targetSummary(),
                selectedTargetOption = "UNDO-FIXTURE-SOURCE",
                approvalPrepared = true,
            ),
        )
    }

    private fun fail(message: String) {
        resetForRediscovery(message)
    }

    private fun clearPrepared(message: String, undoRemainsAvailable: Boolean = false) {
        update(
            state.copy(
                status = message,
                targetSummary = null,
                selectedTargetOption = null,
                approvalPrepared = false,
                busy = false,
                canPrepareUndo = undoRemainsAvailable,
                canReconcile = false,
            ),
        )
    }

    private fun resetForRediscovery(message: String) {
        selectedFixture = null
        pendingApproval = null
        recoveryScope = null
        update(MoveExperimentUiState(status = message))
    }

    private fun update(newState: MoveExperimentUiState) {
        if (closed.get()) return
        state = newState
        publishState(newState)
    }

    private fun executeInBackground(action: () -> Unit) {
        if (closed.get()) return
        try {
            executor.execute {
                if (!closed.get()) action()
            }
        } catch (_: RejectedExecutionException) {
            resetForRediscovery("Arka plan işlemi başlatılamadı; medya değiştirilmedi.")
        }
    }

    private fun postIfOpen(action: () -> Unit) {
        if (closed.get()) return
        postToMain {
            if (!closed.get()) action()
        }
    }

    private fun SyntheticFixtureCandidate.sourceSummary(): String =
        "${fixture.mediaKind.label()} • ${revision.displayName} • ${source.volumeName} • " +
            "${revision.relativePath} • kimlik #${source.mediaStoreId} • ${revision.sizeBytes} B • " +
            "sahiplik ve SHA-256 doğrulandı"

    private fun MoveApprovalEvidence.targetSummary(): String =
        "${approvedTargetOptionId.value} • aynı volume: ${request.target.volumeName} • " +
            "${request.target.relativePath}${request.target.displayName}"

    private fun io.github.kurdojotaro.picadoosh.core.contracts.MediaKind.label(): String = when (this) {
        io.github.kurdojotaro.picadoosh.core.contracts.MediaKind.IMAGE -> "Sentetik fotoğraf"
        io.github.kurdojotaro.picadoosh.core.contracts.MediaKind.VIDEO -> "Sentetik video"
    }
}

internal fun unreversedSuccessfulForwards(
    successfulApprovals: List<MoveApprovalEvidence>,
): List<MoveApprovalEvidence> {
    val reversedOperationIds = successfulApprovals.mapNotNull {
        it.request.operation.undoOf
    }.toSet()
    return successfulApprovals.filter { approval ->
        approval.request.operation.undoOf == null &&
            approval.request.operation.operationId !in reversedOperationIds
    }
}
