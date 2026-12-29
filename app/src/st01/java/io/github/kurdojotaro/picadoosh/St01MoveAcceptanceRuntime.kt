package io.github.kurdojotaro.picadoosh

import android.app.PendingIntent
import android.content.Context
import io.github.kurdojotaro.picadoosh.core.contracts.*
import io.github.kurdojotaro.picadoosh.core.storage.AndroidExactRelativePathUpdater
import io.github.kurdojotaro.picadoosh.core.storage.AndroidMoveWriteRequestFactory
import io.github.kurdojotaro.picadoosh.core.storage.AndroidProductionMoveMetadataSource

/** Compiled only in the separate .st01 APK. ProductionMovePolicy is never modified. */
internal class St01MoveAcceptanceRuntime(context: Context) : MoveAcceptanceRuntime {
    override val metadata = AndroidProductionMoveMetadataSource(context)
    private val fixtureUpdater = AndroidExactRelativePathUpdater(context.contentResolver)
    private val fixtureWriteRequest = AndroidMoveWriteRequestFactory(context.contentResolver)
    private var policyFor: (MoveApprovalEvidence) -> ApprovedMoveTargetPolicy? = { null }

    override val updater = ExactRelativePathUpdater { approval ->
        if (policyFor(approval) == null) ExactUpdateResult.Threw
        else fixtureUpdater.update(approval)
    }

    override fun targetPolicyFor(store: MoveJournalStore):
        (MoveApprovalEvidence) -> ApprovedMoveTargetPolicy? = { approval: MoveApprovalEvidence ->
        val candidate = M0SyntheticMovePolicy.policyFor(approval)
        val operation = approval.request.operation
        val exactId = when (approval.mediaKind) {
            MediaKind.IMAGE -> 1000000019L
            MediaKind.VIDEO -> 1000000023L
        }
        if (candidate == null || !operation.operationId.value.startsWith("product-st01-") ||
            approval.request.source.volumeName !=
            M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME ||
            approval.request.source.mediaStoreId != exactId) {
            null
        } else if (operation.undoOf == null) {
            candidate.takeIf {
                approval.approvedTargetOptionId.value == ProductionMovePolicy.FORWARD_OPTION &&
                    approval.request.target.relativePath == ProductionMovePolicy.TARGET_PATH
            }
        } else {
            val previous = (store.readAll() as? JournalStoreListResult.Found)?.records
                ?.singleOrNull { it.request.operation.operationId == operation.undoOf }
            val valid = try {
                previous != null && MoveJournalRecordValidator.validate(previous).let { true }
            } catch (_: CorruptMoveJournalRecord) {
                false
            }
            val postflight = previous?.postflightEvidence
            candidate.takeIf {
                valid && previous?.request?.operation?.operationId?.value
                    ?.startsWith("product-st01-") == true &&
                    previous.itemOutcome == MoveItemOutcome.SUCCEEDED &&
                    previous.request.operation.undoOf == null &&
                    previous.request.target.relativePath == ProductionMovePolicy.TARGET_PATH &&
                    previous.request.source == approval.request.source &&
                    previous.approvalEvidence?.let { original ->
                        postflight?.isStrongTerminalFor(
                            original, PostUpdateResolution.TARGET_STATE_VERIFIED,
                        )
                    } == true &&
                    approval.approvedVolume.version == postflight?.volume?.version &&
                    approval.approvedVolume.generation >= (postflight?.volume?.generation ?: Long.MAX_VALUE) &&
                    approval.request.approvedRevision.generationModified ==
                        postflight?.itemGenerationModified &&
                    approval.request.target.relativePath ==
                        previous.request.approvedRevision.relativePath
            }
        }
    }.also { policyFor = it }

    override fun preparation(journal: MoveJournalService, store: MoveJournalStore): MovePreparation =
        St01FixtureMovePreparation(metadata, store) { policyFor(it) }

    override fun createWriteRequest(approval: MoveApprovalEvidence): PendingIntent {
        require(policyFor(approval) != null)
        return fixtureWriteRequest.create(approval)
    }
}

/** Exact selected URI, pinned owner, size and SHA; no general MediaStore selection. */
internal class St01FixtureMovePreparation(
    private val metadata: ReadOnlyMoveMetadataSource,
    private val store: MoveJournalStore,
    private val policyFor: (MoveApprovalEvidence) -> ApprovedMoveTargetPolicy?,
) : MovePreparation {
    override fun forward(
        selected: MediaCatalogItem,
        permission: MediaPermissionSnapshot,
        operationId: MoveOperationId,
    ): ProductionMovePreparationResult {
        val fixture = M0SyntheticMovePolicy.all.singleOrNull {
            it.mediaKind == selected.kind && it.displayName == selected.displayName &&
                it.sizeBytes == selected.sizeBytes && it.mimeType == selected.mimeType &&
                it.sourceRelativePath == selected.relativePath
        } ?: return blocked()
        if (selected.mediaStoreId != fixture.expectedDisposableId()) return blocked()
        val history = history() ?: return blocked()
        if (history.any {
                it.request.source.volumeName == selected.volumeName &&
                    it.request.source.mediaStoreId == selected.mediaStoreId &&
                    it.itemOutcome in setOf(MoveItemOutcome.PENDING, MoveItemOutcome.UNKNOWN)
            }) return blocked()
        val approval = candidate(selected, fixture, permission)?.approvalFor(
            operationId, MoveTargetOptionId(ProductionMovePolicy.FORWARD_OPTION),
        ) ?: return blocked()
        return checkTarget(approval, permission)
    }

    override fun undo(
        previousScope: MoveScope,
        permission: MediaPermissionSnapshot,
        operationId: MoveOperationId,
    ): ProductionMovePreparationResult {
        val history = history() ?: return blocked()
        val prior = history.singleOrNull { it.scope == previousScope } ?: return blocked()
        val original = prior.approvalEvidence ?: return blocked()
        val fixture = M0SyntheticMovePolicy.fixtureFor(original) ?: return blocked()
        if (prior.request.source.mediaStoreId != fixture.expectedDisposableId()) return blocked()
        if (prior.itemOutcome != MoveItemOutcome.SUCCEEDED ||
            prior.request.operation.undoOf != null ||
            prior.request.target.relativePath != ProductionMovePolicy.TARGET_PATH ||
            history.any {
                it.request.operation.undoOf == prior.request.operation.operationId &&
                    !it.isConclusiveUndispatchedDenial()
            }
        ) return blocked()
        val observed = (metadata.readItem(prior.request.source.contentUri) as? MoveMediaReadResult.Found)
            ?.item ?: return blocked()
        val selected = MediaCatalogItem(
            observed.mediaStoreId, observed.volumeName, observed.contentUri, observed.mediaKind,
            observed.displayName, observed.mimeType, observed.sizeBytes,
            observed.modifiedEpochSeconds, observed.relativePath,
        )
        val approval = candidate(selected, fixture, permission)?.approvalFor(
            operationId, MoveTargetOptionId("UNDO-FIXTURE-SOURCE"),
            prior.request.operation.operationId,
        ) ?: return blocked()
        return checkTarget(approval, permission)
    }

    private fun candidate(
        selected: MediaCatalogItem,
        fixture: SyntheticMoveFixture,
        permission: MediaPermissionSnapshot,
    ): SyntheticFixtureCandidate? {
        if (!permission.fullImageAccess || !permission.fullVideoAccess ||
            selected.volumeName != M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME ||
            selected.relativePath !in M0SyntheticMovePolicy.allowedRelativePaths(fixture)
        ) return null
        val observed = (metadata.readItem(selected.contentUri) as? MoveMediaReadResult.Found)?.item
            ?: return null
        val volume = (metadata.readVolume(selected.volumeName) as? MoveVolumeReadResult.Available)
            ?.snapshot ?: return null
        if (observed.contentUri != selected.contentUri || observed.mediaStoreId != selected.mediaStoreId ||
            observed.volumeName != selected.volumeName || observed.mediaKind != selected.kind ||
            observed.displayName != fixture.displayName || observed.mimeType != fixture.mimeType ||
            observed.sizeBytes != fixture.sizeBytes || observed.relativePath != selected.relativePath ||
            !observed.syntheticContentSha256.equals(fixture.sha256, ignoreCase = true) ||
            observed.ownerPackageName != M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID ||
            observed.generationModified == null ||
            selected.modifiedEpochSeconds != observed.modifiedEpochSeconds
        ) return null
        return SyntheticFixtureCandidate(
            fixture,
            MoveSourceIdentity(MoveItemId("${selected.volumeName}:${selected.mediaStoreId}"),
                selected.contentUri, selected.volumeName, selected.mediaStoreId),
            MoveSourceRevision(observed.displayName, observed.relativePath, observed.sizeBytes,
                observed.modifiedEpochSeconds, observed.generationModified),
            volume,
            requireNotNull(observed.ownerPackageName),
        )
    }

    private fun checkTarget(
        approval: MoveApprovalEvidence,
        permission: MediaPermissionSnapshot,
    ): ProductionMovePreparationResult {
        if (policyFor(approval) == null) return blocked()
        val target = metadata.readTarget(MoveTargetQuery(
            approval.mediaKind, approval.request.target, permission,
        )) as? MoveTargetReadResult.Available ?: return blocked()
        if (target.visibility != MoveQueryVisibility.COMPLETE || target.items.isNotEmpty()) {
            return blocked()
        }
        return ProductionMovePreparationResult.Ready(approval)
    }

    private fun history(): List<MoveJournalRecord>? {
        val records = (store.readAll() as? JournalStoreListResult.Found)?.records ?: return null
        return try {
            records.forEach(MoveJournalRecordValidator::validate)
            records
        } catch (_: CorruptMoveJournalRecord) {
            null
        }
    }

    private fun blocked() = ProductionMovePreparationResult.Blocked(
        ProductionMovePreparationResult.Reason.SOURCE_UNAVAILABLE_OR_CHANGED,
    )
}

private fun SyntheticMoveFixture.expectedDisposableId(): Long = when (key) {
    SyntheticFixtureKey.IMAGE -> 1000000019L
    SyntheticFixtureKey.VIDEO -> 1000000023L
}

private fun MoveJournalRecord.isConclusiveUndispatchedDenial(): Boolean =
    phase == MoveItemPhase.TERMINAL_NO_MUTATION &&
        itemOutcome == MoveItemOutcome.FAILED && updateDispatchedAtEpochMillis == null &&
        (failureReason == MoveFailureReason.INTERRUPTED_BEFORE_DISPATCH ||
            (failureReason == MoveFailureReason.USER_DECLINED && userApproved == false) ||
            (failureReason == MoveFailureReason.WRITE_AUTHORIZATION_DENIED &&
                userApproved == true && writeAuthorized == false))
