package io.github.kurdojotaro.picadoosh.core.contracts

data class MediaStoreVolumeSnapshot(
    val volumeName: String,
    val version: String,
    val generation: Long,
) {
    init {
        require(volumeName.isNotBlank()) { "Volume name must not be blank" }
        require(version.isNotBlank()) { "MediaStore version must not be blank" }
        require(generation >= 0) { "MediaStore generation must not be negative" }
    }
}

data class MoveApprovalEvidence(
    val request: SafeMoveRequest,
    val approvedTargetOptionId: MoveTargetOptionId,
    val mediaKind: MediaKind,
    val mimeType: String,
    val approvedVolume: MediaStoreVolumeSnapshot,
    val syntheticContentSha256: String? = null,
    val syntheticFingerprintVerified: Boolean? = null,
    val expectedOwnerPackageName: String? = null,
) {
    init {
        require(mimeType.isNotBlank()) { "Approved MIME type must not be blank" }
        require(mimeType.isCompatibleWith(mediaKind)) {
            "Approved MIME type must match the media kind"
        }
        require(approvedVolume.volumeName == request.source.volumeName) {
            "Approved MediaStore volume must match the move request"
        }
        require(
            syntheticContentSha256 == null ||
                syntheticContentSha256.matches(Regex("[0-9a-fA-F]{64}")),
        ) { "Synthetic SHA-256 must be a 64-character hexadecimal value" }
        require((syntheticContentSha256 == null) == (syntheticFingerprintVerified == null)) {
            "Synthetic fingerprint value and verification status must be present together"
        }
        require(expectedOwnerPackageName == null || expectedOwnerPackageName.isNotBlank()) {
            "Expected owner package must not be blank"
        }
    }
}

enum class MoveEvidenceOutcome {
    MATCHED_PRE_UPDATE,
    TARGET_VERIFIED,
    NO_EFFECT_PROVEN,
    MISMATCHED,
    INDETERMINATE,
    ERROR,
}

enum class MoveFingerprintVerification {
    NOT_REQUESTED,
    SELECTED_CONTENT_MATCHED,
    MISSING,
    MATCHED,
    MISMATCHED,
}

/** Durable metadata evidence only; it never contains media bytes or Android permission tokens. */
data class MoveCheckEvidence(
    val scope: MoveScope,
    val outcome: MoveEvidenceOutcome,
    val volume: MediaStoreVolumeSnapshot?,
    val itemGenerationModified: Long?,
    val targetVisibility: MoveQueryVisibility,
    val targetCandidateCount: Int?,
    val fingerprintVerification: MoveFingerprintVerification,
    val syntheticContentSha256: String?,
    val observedRelativePath: String?,
    val observedDisplayName: String?,
    val checkedAtEpochMillis: Long,
    val observedOwnerPackageName: String? = null,
) {
    init {
        require(itemGenerationModified == null || itemGenerationModified >= 0)
        require(targetCandidateCount == null || targetCandidateCount >= 0)
        require(checkedAtEpochMillis >= 0)
        require(
            syntheticContentSha256 == null ||
                syntheticContentSha256.matches(Regex("[0-9a-fA-F]{64}")),
        )
        require(
            (fingerprintVerification == MoveFingerprintVerification.NOT_REQUESTED ||
                fingerprintVerification == MoveFingerprintVerification.MISSING) ==
                (syntheticContentSha256 == null),
        ) { "Fingerprint evidence status and value are inconsistent" }
    }

    fun isStrongPreflightFor(approval: MoveApprovalEvidence): Boolean =
        scope == approval.request.scope &&
            outcome == MoveEvidenceOutcome.MATCHED_PRE_UPDATE &&
            volume?.volumeName == approval.request.source.volumeName &&
            volume.version == approval.approvedVolume.version &&
            volume.generation >= approval.approvedVolume.generation &&
            itemGenerationModified == approval.request.approvedRevision.generationModified &&
            targetVisibility == MoveQueryVisibility.COMPLETE &&
            targetCandidateCount == 0 &&
            observedRelativePath == approval.request.approvedRevision.relativePath &&
            observedDisplayName == approval.request.approvedRevision.displayName &&
            ownerMatches(approval) &&
            fingerprintMatches(approval)

    fun isStrongTerminalFor(
        approval: MoveApprovalEvidence,
        resolution: PostUpdateResolution,
    ): Boolean = scope == approval.request.scope &&
        volume?.volumeName == approval.request.source.volumeName &&
        volume.version == approval.approvedVolume.version &&
        volume.generation >= approval.approvedVolume.generation &&
        targetVisibility == MoveQueryVisibility.COMPLETE &&
        ownerMatches(approval) &&
        fingerprintMatches(approval) &&
        when (resolution) {
            PostUpdateResolution.TARGET_STATE_VERIFIED ->
                outcome == MoveEvidenceOutcome.TARGET_VERIFIED &&
                    targetCandidateCount == 1 &&
                    observedRelativePath == approval.request.target.relativePath &&
                    observedDisplayName == approval.request.target.displayName
            PostUpdateResolution.NO_MUTATION_PROVEN ->
                outcome == MoveEvidenceOutcome.NO_EFFECT_PROVEN &&
                    targetCandidateCount == 0 &&
                    observedRelativePath == approval.request.approvedRevision.relativePath &&
                    observedDisplayName == approval.request.approvedRevision.displayName
            PostUpdateResolution.AMBIGUOUS -> outcome == MoveEvidenceOutcome.INDETERMINATE
        }

    private fun fingerprintMatches(approval: MoveApprovalEvidence): Boolean =
        if (approval.syntheticContentSha256 == null) {
            fingerprintVerification == MoveFingerprintVerification.NOT_REQUESTED ||
                fingerprintVerification == MoveFingerprintVerification.SELECTED_CONTENT_MATCHED
        } else {
            fingerprintVerification == MoveFingerprintVerification.MATCHED &&
                approval.syntheticContentSha256.equals(syntheticContentSha256, true)
        }

    private fun ownerMatches(approval: MoveApprovalEvidence): Boolean =
        approval.expectedOwnerPackageName == null ||
            approval.expectedOwnerPackageName == observedOwnerPackageName
}

@JvmInline
value class MoveTargetOptionId(val value: String) {
    init {
        require(value.isNotBlank()) { "Target option id must not be blank" }
    }
}

/** The caller supplies the approved A/B paths; this contract does not select a default. */
data class ApprovedMoveTarget(
    val optionId: MoveTargetOptionId,
    val mediaKind: MediaKind,
    val target: MoveTarget,
)

data class ApprovedMoveTargetPolicy(
    val options: List<ApprovedMoveTarget>,
    val requiresSelectedContentProof: Boolean = false,
    val expectedUndoSha256: String? = null,
) {
    init {
        require(options.isNotEmpty()) { "At least one approved target option is required" }
        require(options.map { it.optionId }.distinct().size == options.size) {
            "Approved target option ids must be unique"
        }
    }

    fun contains(kind: MediaKind, target: MoveTarget): Boolean =
        options.any { it.mediaKind == kind && it.target == target }

    fun contains(approval: MoveApprovalEvidence): Boolean = options.any {
        it.optionId == approval.approvedTargetOptionId &&
            it.mediaKind == approval.mediaKind &&
            it.target == approval.request.target
    }
}

data class ObservedMoveMedia(
    val contentUri: String,
    val mediaStoreId: Long,
    val volumeName: String,
    val mediaKind: MediaKind,
    val mimeType: String?,
    val displayName: String,
    val relativePath: String,
    val sizeBytes: Long,
    val modifiedEpochSeconds: Long,
    val generationModified: Long?,
    val syntheticContentSha256: String? = null,
    val ownerPackageName: String? = null,
) {
    init {
        require(contentUri.isNotBlank())
        require(mediaStoreId >= 0)
        require(volumeName.isNotBlank())
        require(displayName.isNotBlank())
        require(relativePath.isNotBlank())
        require(sizeBytes >= 0)
        require(modifiedEpochSeconds >= 0)
        require(generationModified == null || generationModified >= 0)
        require(ownerPackageName == null || ownerPackageName.isNotBlank())
    }
}

sealed interface MoveVolumeReadResult {
    data class Available(val snapshot: MediaStoreVolumeSnapshot) : MoveVolumeReadResult

    data object Unavailable : MoveVolumeReadResult

    data object AccessDenied : MoveVolumeReadResult

    data object Error : MoveVolumeReadResult
}

sealed interface MoveMediaReadResult {
    data class Found(val item: ObservedMoveMedia) : MoveMediaReadResult

    data object Missing : MoveMediaReadResult

    data object AccessDenied : MoveMediaReadResult

    data object InvalidUri : MoveMediaReadResult

    data object Error : MoveMediaReadResult
}

enum class MoveQueryVisibility {
    COMPLETE,
    RESTRICTED,
    UNKNOWN,
}

data class MoveTargetQuery(
    val mediaKind: MediaKind,
    val target: MoveTarget,
    val permission: MediaPermissionSnapshot,
)

sealed interface MoveTargetReadResult {
    data class Available(
        val items: List<ObservedMoveMedia>,
        val visibility: MoveQueryVisibility,
    ) : MoveTargetReadResult

    data object AccessDenied : MoveTargetReadResult

    data object Error : MoveTargetReadResult
}

/** Read-only by construction: this port exposes no insert, update, delete, trash, or retry call. */
interface ReadOnlyMoveMetadataSource {
    fun readVolume(volumeName: String): MoveVolumeReadResult

    fun readItem(contentUri: String): MoveMediaReadResult

    fun readTarget(query: MoveTargetQuery): MoveTargetReadResult
}

/** Reads only the already validated, exact selected URI and refuses a different byte count. */
fun interface SelectedMoveContentReader {
    fun sha256(source: MoveSourceIdentity, expectedBytes: Long): String?
}

internal fun MoveCheckEvidence.selectedContentSha256(): String? =
    syntheticContentSha256.takeIf {
        fingerprintVerification == MoveFingerprintVerification.SELECTED_CONTENT_MATCHED
    }

internal fun MoveCheckEvidence.withSelectedContentProof(sha256: String): MoveCheckEvidence =
    copy(fingerprintVerification = MoveFingerprintVerification.SELECTED_CONTENT_MATCHED,
        syntheticContentSha256 = sha256)

data class MovePreflightContext(
    val journalRecord: MoveJournalRecord,
    val approval: MoveApprovalEvidence,
    val permission: MediaPermissionSnapshot,
    val targetPolicy: ApprovedMoveTargetPolicy,
)

enum class MovePreflightRejectionReason {
    JOURNAL_MISMATCH,
    JOURNAL_NOT_READY,
    TARGET_NOT_APPROVED,
    INVALID_SOURCE_PATH,
    INVALID_TARGET_PATH,
    INVALID_DISPLAY_NAME,
    TARGET_MEDIA_DIRECTORY_MISMATCH,
    CROSS_VOLUME,
    SOURCE_IDENTITY_MISMATCH,
    SOURCE_MEDIA_TYPE_MISMATCH,
    SOURCE_MIME_MISMATCH,
    SOURCE_REVISION_CHANGED,
    TARGET_NAME_CONFLICT,
}

enum class MovePreflightIndeterminateReason {
    APPROVAL_EVIDENCE_MISSING,
    INSUFFICIENT_VISIBILITY,
    SOURCE_NOT_VISIBLE,
    SOURCE_ACCESS_LOST,
    VOLUME_UNAVAILABLE,
    MEDIASTORE_VERSION_CHANGED,
    GENERATION_UNAVAILABLE,
    GENERATION_RESET_OR_INVALID,
    TARGET_VISIBILITY_UNCERTAIN,
    FINGERPRINT_UNAVAILABLE,
}

enum class MovePreflightErrorReason {
    CORRUPT_JOURNAL,
    VOLUME_QUERY_FAILED,
    SOURCE_QUERY_FAILED,
    TARGET_QUERY_FAILED,
}

sealed interface MovePreflightResult {
    data class Ready(
        val scope: MoveScope,
        val observedSource: ObservedMoveMedia,
        val volume: MediaStoreVolumeSnapshot,
    ) : MovePreflightResult {
        /** A fresh OS-write check remains mandatory and is intentionally supplied separately. */
        fun asMovePreconditions(writeAccessStillValid: Boolean): MovePreconditions =
            MovePreconditions(
                writeAccessStillValid = writeAccessStillValid,
                sourceIsReadable = true,
                sourceIdentityMatches = true,
                sourceRevisionMatches = true,
                sourceAndTargetShareVolume = true,
                targetPathIsCompatible = true,
                targetNameIsAvailable = true,
            )

        fun toDurableEvidence(
            approval: MoveApprovalEvidence,
            checkedAtEpochMillis: Long,
        ): MoveCheckEvidence = MoveCheckEvidence(
            scope = scope,
            outcome = MoveEvidenceOutcome.MATCHED_PRE_UPDATE,
            volume = volume,
            itemGenerationModified = observedSource.generationModified,
            targetVisibility = MoveQueryVisibility.COMPLETE,
            targetCandidateCount = 0,
            fingerprintVerification = if (approval.syntheticContentSha256 == null) {
                MoveFingerprintVerification.NOT_REQUESTED
            } else {
                MoveFingerprintVerification.MATCHED
            },
            syntheticContentSha256 = approval.syntheticContentSha256,
            observedOwnerPackageName = observedSource.ownerPackageName,
            observedRelativePath = observedSource.relativePath,
            observedDisplayName = observedSource.displayName,
            checkedAtEpochMillis = checkedAtEpochMillis,
        )
    }

    data class Rejected(val reason: MovePreflightRejectionReason) : MovePreflightResult

    data class Indeterminate(
        val reason: MovePreflightIndeterminateReason,
        val requiresNewSnapshotAndApproval: Boolean,
    ) : MovePreflightResult

    data class Error(val reason: MovePreflightErrorReason) : MovePreflightResult
}

class MovePreflightEvaluator(
    private val source: ReadOnlyMoveMetadataSource,
) {
    fun evaluate(context: MovePreflightContext): MovePreflightResult {
        val record = context.journalRecord
        try {
            MoveJournalRecordValidator.validate(record)
        } catch (_: CorruptMoveJournalRecord) {
            return MovePreflightResult.Error(MovePreflightErrorReason.CORRUPT_JOURNAL)
        }
        if (record.approvalEvidence == null) {
            return indeterminate(
                MovePreflightIndeterminateReason.APPROVAL_EVIDENCE_MISSING,
                requiresNewSnapshot = true,
            )
        }
        if (record.approvalEvidence != context.approval) {
            return MovePreflightResult.Rejected(MovePreflightRejectionReason.JOURNAL_MISMATCH)
        }
        if (record.scope != context.approval.request.scope || record.request != context.approval.request) {
            return MovePreflightResult.Rejected(MovePreflightRejectionReason.JOURNAL_MISMATCH)
        }
        if (
            record.phase != MoveItemPhase.AWAITING_PRECONDITION_CHECK ||
            record.itemOutcome != MoveItemOutcome.PENDING ||
            record.userApproved != true ||
            record.writeAuthorized != true
        ) {
            return MovePreflightResult.Rejected(MovePreflightRejectionReason.JOURNAL_NOT_READY)
        }

        validateStaticRequest(context)?.let { return it }
        if (!context.permission.hasFullAccess(context.approval.mediaKind)) {
            return indeterminate(MovePreflightIndeterminateReason.INSUFFICIENT_VISIBILITY)
        }

        val currentVolume = when (
            val result = source.readVolume(context.approval.request.source.volumeName)
        ) {
            is MoveVolumeReadResult.Available -> result.snapshot
            MoveVolumeReadResult.Unavailable -> return indeterminate(
                MovePreflightIndeterminateReason.VOLUME_UNAVAILABLE,
            )
            MoveVolumeReadResult.AccessDenied -> return indeterminate(
                MovePreflightIndeterminateReason.SOURCE_ACCESS_LOST,
            )
            MoveVolumeReadResult.Error -> return MovePreflightResult.Error(
                MovePreflightErrorReason.VOLUME_QUERY_FAILED,
            )
        }
        validateVolume(context.approval.approvedVolume, currentVolume)?.let { return it }

        val observed = when (val result = source.readItem(context.approval.request.source.contentUri)) {
            is MoveMediaReadResult.Found -> result.item
            MoveMediaReadResult.Missing -> return indeterminate(
                MovePreflightIndeterminateReason.SOURCE_NOT_VISIBLE,
            )
            MoveMediaReadResult.AccessDenied -> return indeterminate(
                MovePreflightIndeterminateReason.SOURCE_ACCESS_LOST,
            )
            MoveMediaReadResult.InvalidUri -> return MovePreflightResult.Rejected(
                MovePreflightRejectionReason.SOURCE_IDENTITY_MISMATCH,
            )
            MoveMediaReadResult.Error -> return MovePreflightResult.Error(
                MovePreflightErrorReason.SOURCE_QUERY_FAILED,
            )
        }
        validateSource(context.approval, observed)?.let { return it }

        return when (
            val target = source.readTarget(
                MoveTargetQuery(
                    mediaKind = context.approval.mediaKind,
                    target = context.approval.request.target,
                    permission = context.permission,
                ),
            )
        ) {
            is MoveTargetReadResult.Available -> when {
                target.items.isNotEmpty() -> MovePreflightResult.Rejected(
                    MovePreflightRejectionReason.TARGET_NAME_CONFLICT,
                )
                target.visibility != MoveQueryVisibility.COMPLETE -> indeterminate(
                    MovePreflightIndeterminateReason.TARGET_VISIBILITY_UNCERTAIN,
                )
                else -> MovePreflightResult.Ready(record.scope, observed, currentVolume)
            }
            MoveTargetReadResult.AccessDenied -> indeterminate(
                MovePreflightIndeterminateReason.TARGET_VISIBILITY_UNCERTAIN,
            )
            MoveTargetReadResult.Error -> MovePreflightResult.Error(
                MovePreflightErrorReason.TARGET_QUERY_FAILED,
            )
        }
    }
}

data class MoveReconciliationContext(
    val journalRecord: MoveJournalRecord,
    val approval: MoveApprovalEvidence,
    val permission: MediaPermissionSnapshot,
    val targetPolicy: ApprovedMoveTargetPolicy,
    val checkedAtEpochMillis: Long,
) {
    init {
        require(checkedAtEpochMillis >= 0)
    }
}

enum class MoveReconciliationUnknownReason {
    INSUFFICIENT_VISIBILITY,
    VOLUME_UNAVAILABLE,
    MEDIASTORE_VERSION_CHANGED,
    GENERATION_UNAVAILABLE,
    SOURCE_ACCESS_LOST,
    SOURCE_AND_TARGET_NOT_VISIBLE,
    SOURCE_STILL_VISIBLE_BUT_NO_EFFECT_UNPROVEN,
    SOURCE_TARGET_CONFLICT,
    UNEXPECTED_RENAME,
    IDENTITY_OR_REVISION_UNCERTAIN,
    FINGERPRINT_MISMATCH_OR_UNAVAILABLE,
    QUERY_ERROR,
}

enum class MoveReconciliationRejectionReason {
    JOURNAL_MISMATCH,
    JOURNAL_NOT_RECONCILABLE,
    TARGET_NOT_APPROVED,
    INVALID_PATH,
}

sealed interface MoveReconciliationResult {
    val scope: MoveScope

    data class Succeeded(
        override val scope: MoveScope,
        val evidence: MoveCheckEvidence? = null,
    ) : MoveReconciliationResult

    data class FailedNoEffect(
        override val scope: MoveScope,
        val evidence: MoveCheckEvidence? = null,
    ) : MoveReconciliationResult

    data class Unknown(
        override val scope: MoveScope,
        val reason: MoveReconciliationUnknownReason,
    ) : MoveReconciliationResult

    data class Rejected(
        override val scope: MoveScope,
        val reason: MoveReconciliationRejectionReason,
    ) : MoveReconciliationResult

    /** Returns only a recommendation; the caller must use MoveJournalService atomically. */
    fun recommendedJournalResolutionFor(requestedScope: MoveScope): PostUpdateResolution? {
        if (requestedScope != scope) return null
        return when (this) {
            is Succeeded -> PostUpdateResolution.TARGET_STATE_VERIFIED
            is FailedNoEffect -> PostUpdateResolution.NO_MUTATION_PROVEN
            is Unknown -> PostUpdateResolution.AMBIGUOUS
            is Rejected -> null
        }
    }
}

class UnknownMoveReconciler(
    private val source: ReadOnlyMoveMetadataSource,
) {
    fun reconcile(context: MoveReconciliationContext): MoveReconciliationResult {
        val record = context.journalRecord
        val scope = record.scope
        try {
            MoveJournalRecordValidator.validate(record)
        } catch (_: CorruptMoveJournalRecord) {
            return unknown(scope, MoveReconciliationUnknownReason.IDENTITY_OR_REVISION_UNCERTAIN)
        }
        if (record.approvalEvidence == null) {
            return unknown(scope, MoveReconciliationUnknownReason.IDENTITY_OR_REVISION_UNCERTAIN)
        }
        if (record.approvalEvidence != context.approval) {
            return MoveReconciliationResult.Rejected(
                scope,
                MoveReconciliationRejectionReason.JOURNAL_MISMATCH,
            )
        }
        if (record.scope != context.approval.request.scope || record.request != context.approval.request) {
            return MoveReconciliationResult.Rejected(
                scope,
                MoveReconciliationRejectionReason.JOURNAL_MISMATCH,
            )
        }
        if (record.phase != MoveItemPhase.UPDATE_DISPATCHED) {
            return MoveReconciliationResult.Rejected(
                scope,
                MoveReconciliationRejectionReason.JOURNAL_NOT_RECONCILABLE,
            )
        }
        validateStaticRequest(
            MovePreflightContext(record, context.approval, context.permission, context.targetPolicy),
        )?.let {
            return MoveReconciliationResult.Rejected(
                scope,
                when (it) {
                    is MovePreflightResult.Rejected -> {
                        if (it.reason == MovePreflightRejectionReason.TARGET_NOT_APPROVED) {
                            MoveReconciliationRejectionReason.TARGET_NOT_APPROVED
                        } else {
                            MoveReconciliationRejectionReason.INVALID_PATH
                        }
                    }
                    else -> MoveReconciliationRejectionReason.INVALID_PATH
                },
            )
        }
        if (!context.permission.hasFullAccess(context.approval.mediaKind)) {
            return unknown(scope, MoveReconciliationUnknownReason.INSUFFICIENT_VISIBILITY)
        }

        val volume = when (val result = source.readVolume(record.request.source.volumeName)) {
            is MoveVolumeReadResult.Available -> result.snapshot
            MoveVolumeReadResult.Unavailable -> return unknown(
                scope,
                MoveReconciliationUnknownReason.VOLUME_UNAVAILABLE,
            )
            MoveVolumeReadResult.AccessDenied -> return unknown(
                scope,
                MoveReconciliationUnknownReason.SOURCE_ACCESS_LOST,
            )
            MoveVolumeReadResult.Error -> return unknown(
                scope,
                MoveReconciliationUnknownReason.QUERY_ERROR,
            )
        }
        if (volume.version != context.approval.approvedVolume.version) {
            return unknown(scope, MoveReconciliationUnknownReason.MEDIASTORE_VERSION_CHANGED)
        }
        if (volume.generation < context.approval.approvedVolume.generation) {
            return unknown(scope, MoveReconciliationUnknownReason.GENERATION_UNAVAILABLE)
        }

        val item = when (val result = source.readItem(record.request.source.contentUri)) {
            is MoveMediaReadResult.Found -> result.item
            MoveMediaReadResult.Missing -> null
            MoveMediaReadResult.AccessDenied -> return unknown(
                scope,
                MoveReconciliationUnknownReason.SOURCE_ACCESS_LOST,
            )
            MoveMediaReadResult.InvalidUri -> return unknown(
                scope,
                MoveReconciliationUnknownReason.IDENTITY_OR_REVISION_UNCERTAIN,
            )
            MoveMediaReadResult.Error -> return unknown(
                scope,
                MoveReconciliationUnknownReason.QUERY_ERROR,
            )
        }
        val target = when (
            val result = source.readTarget(
                MoveTargetQuery(
                    context.approval.mediaKind,
                    record.request.target,
                    context.permission,
                ),
            )
        ) {
            is MoveTargetReadResult.Available -> result
            MoveTargetReadResult.AccessDenied -> return unknown(
                scope,
                MoveReconciliationUnknownReason.INSUFFICIENT_VISIBILITY,
            )
            MoveTargetReadResult.Error -> return unknown(
                scope,
                MoveReconciliationUnknownReason.QUERY_ERROR,
            )
        }
        if (target.visibility != MoveQueryVisibility.COMPLETE) {
            return unknown(scope, MoveReconciliationUnknownReason.INSUFFICIENT_VISIBILITY)
        }

        val exactTargets = target.items.filter { it.matchesTargetIdentity(context.approval) }
        val conflictingTargets = target.items.filterNot { it.matchesTargetIdentity(context.approval) }
        if (conflictingTargets.isNotEmpty() || exactTargets.size > 1) {
            return unknown(scope, MoveReconciliationUnknownReason.SOURCE_TARGET_CONFLICT)
        }
        val targetItem = exactTargets.singleOrNull()
        if (targetItem != null) {
            if (targetItem.displayName != record.request.target.displayName) {
                return unknown(scope, MoveReconciliationUnknownReason.UNEXPECTED_RENAME)
            }
            if (!targetItem.hasCompatibleFingerprint(context.approval)) {
                return unknown(
                    scope,
                    MoveReconciliationUnknownReason.FINGERPRINT_MISMATCH_OR_UNAVAILABLE,
                )
            }
            if (item != null && item.relativePath != record.request.target.relativePath) {
                return unknown(scope, MoveReconciliationUnknownReason.SOURCE_TARGET_CONFLICT)
            }
            return MoveReconciliationResult.Succeeded(
                scope,
                targetItem.toPostEvidence(
                    context = context,
                    volume = volume,
                    outcome = MoveEvidenceOutcome.TARGET_VERIFIED,
                    targetCandidateCount = target.items.size,
                ),
            )
        }

        if (item == null) {
            return unknown(scope, MoveReconciliationUnknownReason.SOURCE_AND_TARGET_NOT_VISIBLE)
        }
        if (item.relativePath == record.request.target.relativePath) {
            return if (item.displayName != record.request.target.displayName) {
                unknown(scope, MoveReconciliationUnknownReason.UNEXPECTED_RENAME)
            } else {
                unknown(scope, MoveReconciliationUnknownReason.IDENTITY_OR_REVISION_UNCERTAIN)
            }
        }
        if (!item.matchesApprovedSource(context.approval)) {
            return unknown(scope, MoveReconciliationUnknownReason.IDENTITY_OR_REVISION_UNCERTAIN)
        }
        return if (
            record.updateInvocationObservation == UpdateInvocationObservation.RETURNED &&
            record.updateAffectedRows == 0
        ) {
            MoveReconciliationResult.FailedNoEffect(
                scope,
                item.toPostEvidence(
                    context = context,
                    volume = volume,
                    outcome = MoveEvidenceOutcome.NO_EFFECT_PROVEN,
                    targetCandidateCount = 0,
                ),
            )
        } else {
            unknown(
                scope,
                MoveReconciliationUnknownReason.SOURCE_STILL_VISIBLE_BUT_NO_EFFECT_UNPROVEN,
            )
        }
    }
}

private fun validateStaticRequest(context: MovePreflightContext): MovePreflightResult? {
    val request = context.approval.request
    if (request.source.volumeName != request.target.volumeName) {
        return MovePreflightResult.Rejected(MovePreflightRejectionReason.CROSS_VOLUME)
    }
    if (!MoveRelativePathPolicy.isNormalized(request.approvedRevision.relativePath)) {
        return MovePreflightResult.Rejected(MovePreflightRejectionReason.INVALID_SOURCE_PATH)
    }
    if (!MoveRelativePathPolicy.isNormalized(request.target.relativePath)) {
        return MovePreflightResult.Rejected(MovePreflightRejectionReason.INVALID_TARGET_PATH)
    }
    if (!MoveRelativePathPolicy.isValidDisplayName(request.target.displayName)) {
        return MovePreflightResult.Rejected(MovePreflightRejectionReason.INVALID_DISPLAY_NAME)
    }
    if (!MoveRelativePathPolicy.isCompatibleDirectory(context.approval.mediaKind, request.target.relativePath)) {
        return MovePreflightResult.Rejected(
            MovePreflightRejectionReason.TARGET_MEDIA_DIRECTORY_MISMATCH,
        )
    }
    if (!context.targetPolicy.contains(context.approval)) {
        return MovePreflightResult.Rejected(MovePreflightRejectionReason.TARGET_NOT_APPROVED)
    }
    return null
}

private fun validateVolume(
    approved: MediaStoreVolumeSnapshot,
    current: MediaStoreVolumeSnapshot,
): MovePreflightResult? = when {
    approved.volumeName != current.volumeName -> MovePreflightResult.Rejected(
        MovePreflightRejectionReason.SOURCE_IDENTITY_MISMATCH,
    )
    approved.version != current.version -> indeterminate(
        MovePreflightIndeterminateReason.MEDIASTORE_VERSION_CHANGED,
        requiresNewSnapshot = true,
    )
    current.generation < approved.generation -> indeterminate(
        MovePreflightIndeterminateReason.GENERATION_RESET_OR_INVALID,
        requiresNewSnapshot = true,
    )
    else -> null
}

private fun validateSource(
    approval: MoveApprovalEvidence,
    observed: ObservedMoveMedia,
): MovePreflightResult? {
    val request = approval.request
    if (
        observed.contentUri != request.source.contentUri ||
        observed.mediaStoreId != request.source.mediaStoreId ||
        observed.volumeName != request.source.volumeName
    ) {
        return MovePreflightResult.Rejected(MovePreflightRejectionReason.SOURCE_IDENTITY_MISMATCH)
    }
    if (observed.mediaKind != approval.mediaKind) {
        return MovePreflightResult.Rejected(MovePreflightRejectionReason.SOURCE_MEDIA_TYPE_MISMATCH)
    }
    if (observed.mimeType != approval.mimeType) {
        return MovePreflightResult.Rejected(MovePreflightRejectionReason.SOURCE_MIME_MISMATCH)
    }
    if (
        approval.expectedOwnerPackageName != null &&
        observed.ownerPackageName != approval.expectedOwnerPackageName
    ) {
        return MovePreflightResult.Rejected(MovePreflightRejectionReason.SOURCE_IDENTITY_MISMATCH)
    }
    val revision = request.approvedRevision
    if (revision.generationModified == null || observed.generationModified == null) {
        return indeterminate(
            MovePreflightIndeterminateReason.GENERATION_UNAVAILABLE,
            requiresNewSnapshot = true,
        )
    }
    if (
        observed.displayName != revision.displayName ||
        observed.relativePath != revision.relativePath ||
        observed.sizeBytes != revision.sizeBytes ||
        observed.modifiedEpochSeconds != revision.modifiedEpochSeconds ||
        observed.generationModified != revision.generationModified
    ) {
        return MovePreflightResult.Rejected(MovePreflightRejectionReason.SOURCE_REVISION_CHANGED)
    }
    if (approval.syntheticContentSha256 != null) {
        if (observed.syntheticContentSha256 == null) {
            return indeterminate(MovePreflightIndeterminateReason.FINGERPRINT_UNAVAILABLE)
        }
        if (!approval.syntheticContentSha256.equals(observed.syntheticContentSha256, true)) {
            return MovePreflightResult.Rejected(MovePreflightRejectionReason.SOURCE_REVISION_CHANGED)
        }
    }
    return null
}

object MoveRelativePathPolicy {
    fun isNormalized(relativePath: String): Boolean {
        if (
            relativePath.isBlank() ||
            relativePath.startsWith('/') ||
            !relativePath.endsWith('/') ||
            '\\' in relativePath ||
            relativePath.any { it.code < 32 }
        ) {
            return false
        }
        val body = relativePath.dropLast(1)
        if (body.isBlank()) return false
        return body.split('/').all { it.isNotBlank() && it != "." && it != ".." }
    }

    fun isValidDisplayName(displayName: String): Boolean =
        displayName.isNotBlank() &&
            displayName != "." &&
            displayName != ".." &&
            '/' !in displayName &&
            '\\' !in displayName &&
            displayName.none { it.code < 32 }

    fun isCompatibleDirectory(kind: MediaKind, relativePath: String): Boolean {
        if (!isNormalized(relativePath)) return false
        val topLevel = relativePath.substringBefore('/')
        return when (kind) {
            MediaKind.IMAGE -> topLevel == "DCIM" || topLevel == "Pictures"
            MediaKind.VIDEO -> topLevel == "DCIM" || topLevel == "Movies"
        }
    }
}

private fun MediaPermissionSnapshot.hasFullAccess(kind: MediaKind): Boolean = when (kind) {
    MediaKind.IMAGE -> fullImageAccess
    MediaKind.VIDEO -> fullVideoAccess
}

private fun String.isCompatibleWith(kind: MediaKind): Boolean = when (kind) {
    MediaKind.IMAGE -> startsWith("image/", ignoreCase = true)
    MediaKind.VIDEO -> startsWith("video/", ignoreCase = true)
}

private fun ObservedMoveMedia.matchesTargetIdentity(approval: MoveApprovalEvidence): Boolean =
    contentUri == approval.request.source.contentUri &&
        mediaStoreId == approval.request.source.mediaStoreId &&
        volumeName == approval.request.source.volumeName &&
        mediaKind == approval.mediaKind &&
        mimeType == approval.mimeType &&
        (approval.expectedOwnerPackageName == null ||
            ownerPackageName == approval.expectedOwnerPackageName) &&
        displayName == approval.request.target.displayName &&
        relativePath == approval.request.target.relativePath &&
        sizeBytes == approval.request.approvedRevision.sizeBytes &&
        generationModified != null &&
        approval.request.approvedRevision.generationModified != null &&
        generationModified >= approval.request.approvedRevision.generationModified

private fun ObservedMoveMedia.matchesApprovedSource(approval: MoveApprovalEvidence): Boolean =
    validateSource(approval, this) == null

private fun ObservedMoveMedia.hasCompatibleFingerprint(approval: MoveApprovalEvidence): Boolean =
    approval.syntheticContentSha256 == null ||
        approval.syntheticContentSha256.equals(syntheticContentSha256, ignoreCase = true)

private fun ObservedMoveMedia.toPostEvidence(
    context: MoveReconciliationContext,
    volume: MediaStoreVolumeSnapshot,
    outcome: MoveEvidenceOutcome,
    targetCandidateCount: Int,
): MoveCheckEvidence = MoveCheckEvidence(
    scope = context.journalRecord.scope,
    outcome = outcome,
    volume = volume,
    itemGenerationModified = generationModified,
    targetVisibility = MoveQueryVisibility.COMPLETE,
    targetCandidateCount = targetCandidateCount,
    fingerprintVerification = if (context.approval.syntheticContentSha256 == null) {
        MoveFingerprintVerification.NOT_REQUESTED
    } else if (context.approval.syntheticContentSha256.equals(syntheticContentSha256, true)) {
        MoveFingerprintVerification.MATCHED
    } else if (syntheticContentSha256 == null) {
        MoveFingerprintVerification.MISSING
    } else {
        MoveFingerprintVerification.MISMATCHED
    },
    syntheticContentSha256 = syntheticContentSha256,
    observedOwnerPackageName = ownerPackageName,
    observedRelativePath = relativePath,
    observedDisplayName = displayName,
    checkedAtEpochMillis = context.checkedAtEpochMillis,
)

private fun indeterminate(
    reason: MovePreflightIndeterminateReason,
    requiresNewSnapshot: Boolean = false,
): MovePreflightResult.Indeterminate = MovePreflightResult.Indeterminate(
    reason = reason,
    requiresNewSnapshotAndApproval = requiresNewSnapshot,
)

private fun unknown(
    scope: MoveScope,
    reason: MoveReconciliationUnknownReason,
): MoveReconciliationResult.Unknown = MoveReconciliationResult.Unknown(scope, reason)
