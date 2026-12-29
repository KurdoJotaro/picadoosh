package io.github.kurdojotaro.picadoosh.core.contracts

sealed interface ProductionMovePreparationResult {
    data class Ready(val approval: MoveApprovalEvidence) : ProductionMovePreparationResult

    data class Blocked(val reason: Reason) : ProductionMovePreparationResult

    enum class Reason {
        INSUFFICIENT_VISIBILITY,
        SOURCE_UNAVAILABLE_OR_CHANGED,
        TARGET_CONFLICT_OR_UNVERIFIED,
        JOURNAL_UNAVAILABLE_OR_UNSAFE,
    }
}

/** Read-only preparation. It never creates an Android write grant or a journal operation. */
interface MovePreparation {
    fun forward(
        selected: MediaCatalogItem,
        permission: MediaPermissionSnapshot,
        operationId: MoveOperationId,
    ): ProductionMovePreparationResult

    fun undo(
        previousScope: MoveScope,
        permission: MediaPermissionSnapshot,
        operationId: MoveOperationId,
    ): ProductionMovePreparationResult
}

class ProductionMovePreparation(
    private val metadata: ReadOnlyMoveMetadataSource,
    private val journal: MoveJournalService,
    private val journalStore: MoveJournalStore,
) : MovePreparation {
    override fun forward(
        selected: MediaCatalogItem,
        permission: MediaPermissionSnapshot,
        operationId: MoveOperationId,
    ): ProductionMovePreparationResult {
        if (!permission.hasFullVisibilityFor(selected.kind)) {
            return blocked(ProductionMovePreparationResult.Reason.INSUFFICIENT_VISIBILITY)
        }
        val history = (journalStore.readAll() as? JournalStoreListResult.Found)?.records
            ?: return blocked(ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE)
        try {
            history.forEach(MoveJournalRecordValidator::validate)
        } catch (_: CorruptMoveJournalRecord) {
            return blocked(ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE)
        }
        if (history.any { record ->
                record.request.source.volumeName == selected.volumeName &&
                    record.request.source.mediaStoreId == selected.mediaStoreId &&
                    (record.itemOutcome == MoveItemOutcome.PENDING ||
                        record.itemOutcome == MoveItemOutcome.UNKNOWN)
            }) {
            return blocked(ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE)
        }
        val observed = (metadata.readItem(selected.contentUri) as? MoveMediaReadResult.Found)?.item
            ?: return blocked(ProductionMovePreparationResult.Reason.SOURCE_UNAVAILABLE_OR_CHANGED)
        val volume = (metadata.readVolume(selected.volumeName) as? MoveVolumeReadResult.Available)?.snapshot
            ?: return blocked(ProductionMovePreparationResult.Reason.SOURCE_UNAVAILABLE_OR_CHANGED)
        val approval = ProductionMoveApprovalFactory.prepare(
            selected, observed, volume, permission, operationId,
        ) ?: return blocked(ProductionMovePreparationResult.Reason.SOURCE_UNAVAILABLE_OR_CHANGED)
        if (ProductionMovePolicy { null }.policyFor(approval) == null) {
            return blocked(ProductionMovePreparationResult.Reason.SOURCE_UNAVAILABLE_OR_CHANGED)
        }
        return checkTarget(approval, permission)
    }

    override fun undo(
        previousScope: MoveScope,
        permission: MediaPermissionSnapshot,
        operationId: MoveOperationId,
    ): ProductionMovePreparationResult {
        val prior = (journal.read(previousScope) as? MoveJournalLookupResult.Found)?.record
            ?: return blocked(ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE)
        if (prior.itemOutcome != MoveItemOutcome.SUCCEEDED || prior.request.operation.undoOf != null) {
            return blocked(ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE)
        }
        val all = (journalStore.readAll() as? JournalStoreListResult.Found)?.records
            ?: return blocked(ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE)
        try {
            all.forEach(MoveJournalRecordValidator::validate)
        } catch (_: CorruptMoveJournalRecord) {
            return blocked(ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE)
        }
        if (all.any {
                it.request.operation.undoOf == prior.request.operation.operationId &&
                    !it.isConclusiveUndispatchedUndoDenial()
            }) {
            return blocked(ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE)
        }
        val kind = prior.approvalEvidence?.mediaKind
            ?: return blocked(ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE)
        if (!permission.hasFullVisibilityFor(kind)) {
            return blocked(ProductionMovePreparationResult.Reason.INSUFFICIENT_VISIBILITY)
        }
        val observed = (metadata.readItem(prior.request.source.contentUri) as? MoveMediaReadResult.Found)?.item
            ?: return blocked(ProductionMovePreparationResult.Reason.SOURCE_UNAVAILABLE_OR_CHANGED)
        val volume = (metadata.readVolume(prior.request.source.volumeName) as? MoveVolumeReadResult.Available)?.snapshot
            ?: return blocked(ProductionMovePreparationResult.Reason.SOURCE_UNAVAILABLE_OR_CHANGED)
        val selected = MediaCatalogItem(
            mediaStoreId = prior.request.source.mediaStoreId,
            volumeName = prior.request.source.volumeName,
            contentUri = prior.request.source.contentUri,
            kind = kind,
            displayName = observed.displayName,
            mimeType = observed.mimeType,
            sizeBytes = observed.sizeBytes,
            modifiedEpochSeconds = observed.modifiedEpochSeconds,
            relativePath = observed.relativePath,
        )
        val approval = ProductionMoveApprovalFactory.prepare(
            selected, observed, volume, permission, operationId, undoOf = prior,
        ) ?: return blocked(ProductionMovePreparationResult.Reason.SOURCE_UNAVAILABLE_OR_CHANGED)
        val policy = ProductionMovePolicy { id ->
            prior.takeIf { id == it.request.operation.operationId }
        }
        if (policy.policyFor(approval) == null) {
            return blocked(ProductionMovePreparationResult.Reason.SOURCE_UNAVAILABLE_OR_CHANGED)
        }
        return checkTarget(approval, permission)
    }

    private fun checkTarget(
        approval: MoveApprovalEvidence,
        permission: MediaPermissionSnapshot,
    ): ProductionMovePreparationResult {
        val query = MoveTargetQuery(approval.mediaKind, approval.request.target, permission)
        val result = metadata.readTarget(query) as? MoveTargetReadResult.Available
            ?: return blocked(ProductionMovePreparationResult.Reason.TARGET_CONFLICT_OR_UNVERIFIED)
        if (result.visibility != MoveQueryVisibility.COMPLETE || result.items.isNotEmpty()) {
            return blocked(ProductionMovePreparationResult.Reason.TARGET_CONFLICT_OR_UNVERIFIED)
        }
        return ProductionMovePreparationResult.Ready(approval)
    }

    private fun blocked(reason: ProductionMovePreparationResult.Reason) =
        ProductionMovePreparationResult.Blocked(reason)
}

/** Only explicit, durable no-write denials allow a fresh Undo attempt. */
internal fun MoveJournalRecord.isConclusiveUndispatchedUndoDenial(): Boolean =
    request.operation.undoOf != null &&
        phase == MoveItemPhase.TERMINAL_NO_MUTATION &&
        itemOutcome == MoveItemOutcome.FAILED &&
        updateDispatchedAtEpochMillis == null &&
        (
            failureReason == MoveFailureReason.INTERRUPTED_BEFORE_DISPATCH ||
                (failureReason == MoveFailureReason.USER_DECLINED && userApproved == false) ||
                (failureReason == MoveFailureReason.WRITE_AUTHORIZATION_DENIED &&
                    userApproved == true && writeAuthorized == false)
            )

private fun MediaPermissionSnapshot.hasFullVisibilityFor(kind: MediaKind): Boolean = when (kind) {
    MediaKind.IMAGE -> fullImageAccess
    MediaKind.VIDEO -> fullVideoAccess
}
