package io.github.kurdojotaro.picadoosh.core.contracts

/**
 * The selected ST-01 A target. This is an approval validator, not a release feature switch or an
 * Android write grant. Callers must still obtain a fresh in-app decision and OS consent per item.
 */
class ProductionMovePolicy(
    private val previousOperation: (MoveOperationId) -> MoveJournalRecord?,
) {
    fun policyFor(approval: MoveApprovalEvidence): ApprovedMoveTargetPolicy? {
        val request = approval.request
        val source = request.source
        val revision = request.approvedRevision
        val owner = approval.expectedOwnerPackageName
        if (
            owner.isNullOrBlank() ||
            owner == M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID ||
            approval.syntheticContentSha256 != null ||
            approval.syntheticFingerprintVerified != null ||
            revision.generationModified == null ||
            revision.sizeBytes <= 0 ||
            !MoveRelativePathPolicy.isNormalized(revision.relativePath) ||
            !MoveRelativePathPolicy.isValidDisplayName(revision.displayName) ||
            source.itemId.value != "${source.volumeName}:${source.mediaStoreId}" ||
            source.contentUri != canonicalItemUri(source, approval.mediaKind) ||
            !approval.mimeType.startsWith(
                if (approval.mediaKind == MediaKind.IMAGE) "image/" else "video/",
                ignoreCase = true,
            )
        ) return null

        var originalDigest: String? = null
        val targetPath = if (request.operation.undoOf == null) {
            if (revision.relativePath == TARGET_PATH) return null
            TARGET_PATH
        } else {
            val prior = previousOperation(request.operation.undoOf) ?: return null
            try {
                MoveJournalRecordValidator.validate(prior)
            } catch (_: CorruptMoveJournalRecord) {
                return null
            }
            val original = prior.approvalEvidence ?: return null
            val postflightVolume = prior.postflightEvidence?.volume ?: return null
            originalDigest = prior.preflightEvidence?.selectedContentSha256() ?: return null
            if (
                ProductionMovePolicy { null }.policyFor(original) == null ||
                prior.itemOutcome != MoveItemOutcome.SUCCEEDED ||
                prior.postUpdateResolution != PostUpdateResolution.TARGET_STATE_VERIFIED ||
                prior.preflightEvidence?.isStrongPreflightFor(original) != true ||
                prior.postflightEvidence?.isStrongTerminalFor(
                    original,
                    PostUpdateResolution.TARGET_STATE_VERIFIED,
                ) != true ||
                !originalDigest.equals(prior.postflightEvidence.selectedContentSha256(), ignoreCase = true) ||
                prior.request.operation.undoOf != null ||
                prior.request.source != source ||
                original.mediaKind != approval.mediaKind ||
                original.mimeType != approval.mimeType ||
                original.expectedOwnerPackageName != owner ||
                approval.approvedVolume.volumeName != postflightVolume.volumeName ||
                approval.approvedVolume.version != postflightVolume.version ||
                approval.approvedVolume.generation < postflightVolume.generation ||
                prior.request.target.relativePath != TARGET_PATH ||
                revision.relativePath != TARGET_PATH ||
                revision.generationModified != prior.postflightEvidence.itemGenerationModified ||
                revision.displayName != prior.request.target.displayName ||
                revision.sizeBytes != prior.request.approvedRevision.sizeBytes
            ) return null
            prior.request.approvedRevision.relativePath
        }
        if (
            request.target.relativePath != targetPath ||
            request.target.volumeName != source.volumeName ||
            request.target.displayName != revision.displayName
        ) return null

        val option = MoveTargetOptionId(
            if (request.operation.undoOf == null) FORWARD_OPTION else UNDO_OPTION,
        )
        if (approval.approvedTargetOptionId != option) return null
        return ApprovedMoveTargetPolicy(
            listOf(ApprovedMoveTarget(option, approval.mediaKind, request.target)),
            requiresSelectedContentProof = true,
            expectedUndoSha256 = originalDigest,
        )
    }

    private fun canonicalItemUri(source: MoveSourceIdentity, kind: MediaKind): String {
        val collection = if (kind == MediaKind.IMAGE) "images" else "video"
        return "content://media/${source.volumeName}/$collection/media/${source.mediaStoreId}"
    }

    companion object {
        const val TARGET_PATH = "DCIM/Silinecekler/"
        const val FORWARD_OPTION = "ST-01-A"
        const val UNDO_OPTION = "UNDO-ORIGINAL-SOURCE"
    }
}
