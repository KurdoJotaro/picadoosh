package io.github.kurdojotaro.picadoosh.core.contracts

fun interface MoveWriteAccessChecker {
    fun hasExactWriteAccess(contentUri: String): Boolean
}

fun interface ExactRelativePathUpdater {
    fun update(approval: MoveApprovalEvidence): ExactUpdateResult
}

sealed interface ExactUpdateResult {
    data class Returned(val affectedRows: Int) : ExactUpdateResult {
        init {
            require(affectedRows >= 0)
        }
    }

    data object Threw : ExactUpdateResult
}

sealed interface MoveCoordinatorResult {
    data class AwaitingSystemAuthorization(
        val record: MoveJournalRecord,
    ) : MoveCoordinatorResult

    data class UserDeclined(val record: MoveJournalRecord) : MoveCoordinatorResult

    data class SystemAuthorizationDenied(val record: MoveJournalRecord) : MoveCoordinatorResult

    data class ReadyToExecute(val record: MoveJournalRecord) : MoveCoordinatorResult

    data class Succeeded(val record: MoveJournalRecord) : MoveCoordinatorResult

    data class FailedNoMutation(val record: MoveJournalRecord) : MoveCoordinatorResult

    data class Unknown(val record: MoveJournalRecord?) : MoveCoordinatorResult

    data class Blocked(val reason: String, val record: MoveJournalRecord? = null) :
        MoveCoordinatorResult
}

/**
 * Coordinates one exact item. It never retries and it cannot dispatch before the durable
 * UPDATE_DISPATCHED transition is committed.
 */
class SingleItemMoveCoordinator(
    private val journal: MoveJournalService,
    private val metadataSource: ReadOnlyMoveMetadataSource,
    private val writeAccessChecker: MoveWriteAccessChecker,
    private val updater: ExactRelativePathUpdater,
    private val nowEpochMillis: () -> Long,
    private val processSessionId: String,
    private val targetPolicyFor: (MoveApprovalEvidence) -> ApprovedMoveTargetPolicy? =
        M0SyntheticMovePolicy::policyFor,
    private val onVerifiedMutation: () -> Unit = {},
    private val selectedContentReader: SelectedMoveContentReader? = null,
) {
    init {
        require(processSessionId.isNotBlank())
    }

    fun recordUserDecision(
        approval: MoveApprovalEvidence,
        approved: Boolean,
    ): MoveCoordinatorResult {
        if (targetPolicyFor(approval) == null) {
            return MoveCoordinatorResult.Blocked("Move approval is outside the active policy")
        }
        val created = journal.create(
            request = approval.request,
            nowEpochMillis = now(),
            processSessionId = processSessionId,
            approvalEvidence = approval,
        ) as? MoveJournalMutationResult.Applied
            ?: return MoveCoordinatorResult.Blocked("Move journal create failed")
        val transitioned = transition(
            created.record,
            MoveEvent.UserApprovalRecorded(created.record.scope, approved),
        ) ?: return MoveCoordinatorResult.Blocked("User decision could not be persisted")
        return if (approved) {
            MoveCoordinatorResult.AwaitingSystemAuthorization(transitioned)
        } else {
            MoveCoordinatorResult.UserDeclined(transitioned)
        }
    }

    fun recordSystemAuthorization(
        scope: MoveScope,
        granted: Boolean,
    ): MoveCoordinatorResult {
        val current = read(scope)
            ?: return MoveCoordinatorResult.Blocked("Move journal record is unavailable")
        if (current.lastProcessSessionId != processSessionId) {
            return MoveCoordinatorResult.Blocked("Authorization belongs to an earlier process", current)
        }
        val transitioned = transition(
            current,
            MoveEvent.WriteAuthorizationRecorded(scope, granted),
        ) ?: return MoveCoordinatorResult.Blocked("System authorization result was stale", current)
        return if (granted) {
            MoveCoordinatorResult.ReadyToExecute(transitioned)
        } else {
            MoveCoordinatorResult.SystemAuthorizationDenied(transitioned)
        }
    }

    fun executeAuthorized(
        scope: MoveScope,
        permission: MediaPermissionSnapshot,
        canBeginDispatch: () -> Boolean = { true },
    ): MoveCoordinatorResult {
        var record = read(scope)
            ?: return MoveCoordinatorResult.Blocked("Move journal record is unavailable")
        if (record.lastProcessSessionId != processSessionId) {
            return MoveCoordinatorResult.Blocked("Dispatch belongs to an earlier process", record)
        }
        val approval = record.approvalEvidence
            ?: return MoveCoordinatorResult.Blocked("Approval evidence is missing", record)
        val policy = targetPolicyFor(approval)
            ?: return MoveCoordinatorResult.Blocked("Move approval is outside the active policy", record)

        val context = MovePreflightContext(record, approval, permission, policy)
        val evaluator = MovePreflightEvaluator(metadataSource)
        val preflight = evaluator.evaluate(context)
        if (preflight !is MovePreflightResult.Ready) {
            val stopped = transition(
                record,
                MoveEvent.PreconditionsChecked(scope, FAILED_PRECONDITIONS),
            )
            return MoveCoordinatorResult.Blocked(
                reason = "Preflight blocked: $preflight",
                record = stopped ?: record,
            )
        }

        val evidence = preflight.toDurableEvidence(approval, now()).let { metadataEvidence ->
            if (!policy.requiresSelectedContentProof) metadataEvidence else {
                val digest = readSelectedContent(approval)
                if (digest == null ||
                    (policy.expectedUndoSha256 != null &&
                        !policy.expectedUndoSha256.equals(digest, ignoreCase = true)) ||
                    evaluator.evaluate(context) != preflight
                ) {
                    val stopped = transition(record, MoveEvent.PreconditionsChecked(scope, FAILED_PRECONDITIONS))
                    return MoveCoordinatorResult.Blocked("Selected content could not be verified", stopped ?: record)
                }
                metadataEvidence.withSelectedContentProof(digest)
            }
        }
        val exactWriteAccess = writeAccessChecker.hasExactWriteAccess(
            approval.request.source.contentUri,
        )
        record = transition(
            record,
            MoveEvent.PreconditionsChecked(
                scope = scope,
                preconditions = preflight.asMovePreconditions(exactWriteAccess),
                evidence = evidence,
            ),
        ) ?: return MoveCoordinatorResult.Blocked("Preflight journal write failed", record)
        if (!exactWriteAccess) {
            return MoveCoordinatorResult.FailedNoMutation(record)
        }

        record = transition(record, MoveEvent.JournalPersisted(scope))
            ?: return MoveCoordinatorResult.Blocked("Pre-update journal marker failed", record)
        if (!canBeginDispatch()) {
            retireOwnedUndispatched(scope)
            return MoveCoordinatorResult.Blocked("Move screen closed before dispatch", record)
        }
        record = transition(record, MoveEvent.UpdateDispatched(scope))
            ?: return MoveCoordinatorResult.Blocked("Dispatch marker failed", record)

        val updateResult = try {
            updater.update(approval)
        } catch (_: RuntimeException) {
            ExactUpdateResult.Threw
        }
        record = when (updateResult) {
            is ExactUpdateResult.Returned -> transition(
                record,
                MoveEvent.UpdateInvocationObserved(
                    scope,
                    UpdateInvocationObservation.RETURNED,
                    updateResult.affectedRows,
                ),
            )
            ExactUpdateResult.Threw -> transition(
                record,
                MoveEvent.UpdateInvocationObserved(scope, UpdateInvocationObservation.THREW),
            )
        } ?: return MoveCoordinatorResult.Unknown(read(scope))

        if (updateResult is ExactUpdateResult.Returned && updateResult.affectedRows > 1) {
            return finishAmbiguous(record)
        }
        return reconcileRecord(record, permission, policy)
    }

    fun reconcilePending(
        scope: MoveScope,
        permission: MediaPermissionSnapshot,
    ): MoveCoordinatorResult {
        val record = read(scope) ?: return MoveCoordinatorResult.Unknown(null)
        if (record.itemOutcome == MoveItemOutcome.PENDING &&
            record.lastProcessSessionId == processSessionId
        ) return MoveCoordinatorResult.Blocked("Dispatch may still be executing", record)
        val approval = record.approvalEvidence ?: return MoveCoordinatorResult.Unknown(record)
        val policy = targetPolicyFor(approval)
            ?: return MoveCoordinatorResult.Unknown(record)
        return reconcileRecord(record, permission, policy)
    }

    fun recoveryStatus(): MoveRecoveryScanResult = journal.classifyRecovery(processSessionId)

    fun recoverInterruptedBeforeDispatch(): MoveRecoveryScanResult =
        journal.finalizeInterruptedBeforeDispatch(processSessionId, now())

    internal fun retireOwnedUndispatched(scope: MoveScope) =
        journal.retireOwnedUndispatched(scope, processSessionId, now())

    private fun reconcileRecord(
        record: MoveJournalRecord,
        permission: MediaPermissionSnapshot,
        policy: ApprovedMoveTargetPolicy,
    ): MoveCoordinatorResult {
        val approval = record.approvalEvidence ?: return MoveCoordinatorResult.Unknown(record)
        val reconciler = UnknownMoveReconciler(metadataSource)
        val context = MoveReconciliationContext(
                journalRecord = record,
                approval = approval,
                permission = permission,
                targetPolicy = policy,
                checkedAtEpochMillis = now(),
        )
        val result = reconciler.reconcile(context)
        val resolution = result.recommendedJournalResolutionFor(record.scope)
            ?: return MoveCoordinatorResult.Unknown(record)
        var evidence = when (result) {
            is MoveReconciliationResult.Succeeded -> result.evidence
            is MoveReconciliationResult.FailedNoEffect -> result.evidence
            is MoveReconciliationResult.Unknown,
            is MoveReconciliationResult.Rejected,
            -> null
        }
        if (policy.requiresSelectedContentProof && resolution != PostUpdateResolution.AMBIGUOUS) {
            val before = record.preflightEvidence?.selectedContentSha256()
            val after = if (before != null) readSelectedContent(approval) else null
            if (after == null || !before.equals(after, ignoreCase = true) ||
                reconciler.reconcile(context) != result || evidence == null
            ) return finishAmbiguous(record)
            evidence = evidence.withSelectedContentProof(after)
        }
        val final = transition(
            record,
            MoveEvent.PostUpdateResolved(record.scope, resolution, evidence),
        ) ?: return MoveCoordinatorResult.Unknown(read(record.scope))
        return when (final.itemOutcome) {
            MoveItemOutcome.SUCCEEDED -> {
                try {
                    onVerifiedMutation()
                } catch (_: RuntimeException) {
                    // Failure to request a backup cannot undo verified journal evidence.
                }
                MoveCoordinatorResult.Succeeded(final)
            }
            MoveItemOutcome.FAILED -> MoveCoordinatorResult.FailedNoMutation(final)
            MoveItemOutcome.UNKNOWN -> MoveCoordinatorResult.Unknown(final)
            MoveItemOutcome.PENDING -> MoveCoordinatorResult.Unknown(final)
        }
    }

    private fun readSelectedContent(approval: MoveApprovalEvidence): String? = try {
        selectedContentReader?.sha256(approval.request.source, approval.request.approvedRevision.sizeBytes)
            ?.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c.lowercaseChar() in 'a'..'f' } }
    } catch (_: RuntimeException) {
        null
    }

    private fun finishAmbiguous(record: MoveJournalRecord): MoveCoordinatorResult {
        val final = transition(
            record,
            MoveEvent.PostUpdateResolved(record.scope, PostUpdateResolution.AMBIGUOUS),
        )
        return MoveCoordinatorResult.Unknown(final ?: read(record.scope))
    }

    private fun transition(record: MoveJournalRecord, event: MoveEvent): MoveJournalRecord? =
        (journal.transition(
            scope = record.scope,
            expectedVersion = record.recordVersion,
            event = event,
            nowEpochMillis = now(),
            processSessionId = processSessionId,
        ) as? MoveJournalMutationResult.Applied)?.record

    private fun read(scope: MoveScope): MoveJournalRecord? =
        (journal.read(scope) as? MoveJournalLookupResult.Found)?.record

    private fun now(): Long = nowEpochMillis().also {
        require(it >= 0) { "Move clock must not return a negative value" }
    }

    private companion object {
        val FAILED_PRECONDITIONS = MovePreconditions(
            writeAccessStillValid = false,
            sourceIsReadable = false,
            sourceIdentityMatches = false,
            sourceRevisionMatches = false,
            sourceAndTargetShareVolume = false,
            targetPathIsCompatible = false,
            targetNameIsAvailable = false,
        )
    }
}
