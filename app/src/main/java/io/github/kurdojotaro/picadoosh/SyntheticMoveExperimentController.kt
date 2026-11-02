package io.github.kurdojotaro.picadoosh

import android.app.PendingIntent
import android.content.Context
import io.github.kurdojotaro.picadoosh.core.contracts.M0SyntheticMovePolicy
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveCoordinatorResult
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

/** Owns only the explicit M0 synthetic experiment; ordinary gallery lifecycle stays separate. */
class SyntheticMoveExperimentController(
    context: Context,
    private val permissionProvider: () -> MediaPermissionSnapshot,
    private val executor: Executor,
    private val postToMain: (() -> Unit) -> Unit,
    private val publishState: (MoveExperimentUiState) -> Unit,
    private val launchWriteAuthorization: (PendingIntent) -> Unit,
) : AutoCloseable {
    private val journalStore = SQLiteMoveJournalStore(context)
    private val metadata = AndroidReadOnlyMoveMetadataSource(context)
    private val discovery = AndroidSyntheticFixtureDiscovery(metadata)
    private val writeRequestFactory = AndroidMoveWriteRequestFactory(context.contentResolver)
    private val coordinator = SingleItemMoveCoordinator(
        journal = MoveJournalService(journalStore),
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

    fun refreshRecoveryStatus() {
        when (val scan = coordinator.recoveryStatus()) {
            is MoveRecoveryScanResult.Available -> publishRecovery(scan)
            is MoveRecoveryScanResult.Corrupt -> fail("Taşıma journal'ı bozuk; otomatik sıfırlama yapılmadı.")
            MoveRecoveryScanResult.StorageFailure -> fail("Taşıma journal'ı açılamadı; işlem kapalı.")
        }
    }

    fun discover(key: SyntheticFixtureKey) {
        update(MoveExperimentUiState(status = "Sentetik fixture doğrulanıyor…", busy = true))
        executor.execute {
            val result = discovery.findSource(
                M0SyntheticMovePolicy.fixture(key),
                permissionProvider(),
            )
            postToMain { publishDiscovery(result) }
        }
    }

    fun selectTarget(option: String) {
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
                status = "Kaynak ve hedef özetini inceleyin; henüz yazma isteği başlatılmadı.",
                canPrepareUndo = false,
                canReconcile = false,
            ),
        )
    }

    fun confirmPreparedMove() {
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

    fun onSystemAuthorizationResult(granted: Boolean) {
        val approval = pendingApproval ?: return
        when (coordinator.recordSystemAuthorization(approval.request.scope, granted)) {
            is MoveCoordinatorResult.ReadyToExecute -> executePreparedMove(approval)
            is MoveCoordinatorResult.SystemAuthorizationDenied -> {
                pendingApproval = null
                fail("Android sistem onayı reddedildi; medya değiştirilmedi.")
            }
            else -> {
                pendingApproval = null
                fail("Sistem onayı journal ile eşleştirilemedi; işlem durduruldu.")
            }
        }
    }

    fun prepareUndo() {
        val previous = lastSuccessfulApproval ?: return
        update(state.copy(busy = true, status = "Geri alma için güncel fixture tekrar doğrulanıyor…"))
        executor.execute {
            val candidate = readUndoCandidate(previous)
            postToMain {
                if (candidate == null) {
                    fail("Geri alma kaynağı değişmiş veya doğrulanamıyor; geri alma durduruldu.")
                } else {
                    publishUndo(previous, candidate)
                }
            }
        }
    }

    fun reconcile() {
        val scope = recoveryScope ?: return
        update(state.copy(busy = true, status = "Belirsiz işlem salt-okunur uzlaştırılıyor…"))
        executor.execute {
            val result = coordinator.reconcilePending(scope, permissionProvider())
            postToMain {
                when (result) {
                    is MoveCoordinatorResult.Succeeded -> fail("Uzlaştırma: taşıma doğrulandı.")
                    is MoveCoordinatorResult.FailedNoMutation -> fail("Uzlaştırma: mutasyon olmadığı doğrulandı.")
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
        journalStore.close()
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
            fail("Android yazma onayı başlatılamadı; medya değiştirilmedi.")
        }
    }

    private fun executePreparedMove(approval: MoveApprovalEvidence) {
        update(state.copy(status = "Onay sonrası preflight yeniden doğrulanıyor…"))
        executor.execute {
            val result = coordinator.executeAuthorized(approval.request.scope, permissionProvider())
            postToMain { publishExecution(approval, result) }
        }
    }

    private fun publishExecution(
        approval: MoveApprovalEvidence,
        result: MoveCoordinatorResult,
    ) {
        pendingApproval = null
        when (result) {
            is MoveCoordinatorResult.Succeeded -> publishSuccess(approval)
            is MoveCoordinatorResult.FailedNoMutation -> fail("Mutasyon olmadığı güvenilir biçimde doğrulandı.")
            is MoveCoordinatorResult.Unknown -> {
                recoveryScope = approval.request.scope
                update(
                    state.copy(
                        status = "Son durum belirsiz (UNKNOWN). Otomatik tekrar yapılmadı.",
                        busy = false,
                        canReconcile = true,
                    ),
                )
            }
            is MoveCoordinatorResult.Blocked -> fail("Taşıma güvenlik kapısında durdu: ${result.reason}")
            else -> fail("Beklenmeyen taşıma durumu; medya tekrar değiştirilmedi.")
        }
    }

    private fun publishSuccess(approval: MoveApprovalEvidence) {
        lastSuccessfulApproval = approval
        if (approval.request.operation.undoOf == null) {
            update(
                state.copy(
                    status = "Taşıma son durum sorgusu ve sentetik SHA-256 ile doğrulandı.",
                    busy = false,
                    canPrepareUndo = true,
                    canReconcile = false,
                ),
            )
        } else {
            update(
                MoveExperimentUiState(
                    status = "Geri alma son durum sorgusu ve sentetik SHA-256 ile doğrulandı.",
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
            ),
        )
    }

    private fun fail(message: String) {
        update(state.copy(status = message, busy = false))
    }

    private fun update(newState: MoveExperimentUiState) {
        state = newState
        publishState(newState)
    }

    private fun SyntheticFixtureCandidate.sourceSummary(): String =
        "${fixture.mediaKind} • ${source.contentUri} • ${revision.relativePath}${revision.displayName} • " +
            "${revision.sizeBytes} B • ${fixture.sha256} • sahip: $ownerPackageName"

    private fun MoveApprovalEvidence.targetSummary(): String =
        "${approvedTargetOptionId.value} • ${request.target.volumeName} • " +
            "${request.target.relativePath}${request.target.displayName}"
}
