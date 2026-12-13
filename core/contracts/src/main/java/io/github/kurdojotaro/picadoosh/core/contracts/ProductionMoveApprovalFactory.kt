package io.github.kurdojotaro.picadoosh.core.contracts

/** Builds a review snapshot from the exact item selected in the gallery, without any I/O. */
object ProductionMoveApprovalFactory {
    fun prepare(
        selected: MediaCatalogItem,
        observed: ObservedMoveMedia,
        volume: MediaStoreVolumeSnapshot,
        permission: MediaPermissionSnapshot,
        operationId: MoveOperationId,
        undoOf: MoveJournalRecord? = null,
    ): MoveApprovalEvidence? {
        val mime = selected.mimeType ?: return null
        val path = selected.relativePath ?: return null
        val owner = observed.ownerPackageName ?: return null
        val generation = observed.generationModified ?: return null
        if (
            when (selected.kind) {
                MediaKind.IMAGE -> !permission.fullImageAccess
                MediaKind.VIDEO -> !permission.fullVideoAccess
            }
        ) return null
        if (
            selected.contentUri != observed.contentUri ||
            selected.mediaStoreId != observed.mediaStoreId ||
            selected.volumeName != observed.volumeName ||
            selected.kind != observed.mediaKind ||
            selected.displayName != observed.displayName ||
            mime != observed.mimeType ||
            selected.sizeBytes != observed.sizeBytes ||
            selected.modifiedEpochSeconds != observed.modifiedEpochSeconds ||
            path != observed.relativePath ||
            volume.volumeName != observed.volumeName ||
            owner.isBlank() ||
            owner == M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID ||
            observed.syntheticContentSha256 != null
        ) return null
        val source = MoveSourceIdentity(
            itemId = MoveItemId("${observed.volumeName}:${observed.mediaStoreId}"),
            contentUri = observed.contentUri,
            volumeName = observed.volumeName,
            mediaStoreId = observed.mediaStoreId,
        )
        val revision = MoveSourceRevision(
            displayName = observed.displayName,
            relativePath = path,
            sizeBytes = observed.sizeBytes,
            modifiedEpochSeconds = observed.modifiedEpochSeconds,
            generationModified = generation,
        )
        val targetPath = undoOf?.request?.approvedRevision?.relativePath
            ?: ProductionMovePolicy.TARGET_PATH
        val request = try {
            SafeMoveRequest(
                operation = MoveOperationLink(operationId, undoOf?.request?.operation?.operationId),
                source = source,
                approvedRevision = revision,
                target = MoveTarget(observed.volumeName, targetPath, observed.displayName),
            )
        } catch (_: IllegalArgumentException) {
            return null
        }
        val approval = try {
            MoveApprovalEvidence(
                request = request,
                approvedTargetOptionId = MoveTargetOptionId(
                    if (undoOf == null) ProductionMovePolicy.FORWARD_OPTION
                    else ProductionMovePolicy.UNDO_OPTION,
                ),
                mediaKind = observed.mediaKind,
                mimeType = mime,
                approvedVolume = volume,
                expectedOwnerPackageName = owner,
            )
        } catch (_: IllegalArgumentException) {
            return null
        }
        val policy = ProductionMovePolicy { id ->
            undoOf?.takeIf { it.request.operation.operationId == id }
        }
        return approval.takeIf { policy.policyFor(it) != null }
    }
}
