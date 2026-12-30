package io.github.kurdojotaro.picadoosh.core.contracts

/**
 * Durable representation of one move item. Android write grants are deliberately represented only
 * as a historical yes/no event; no reusable permission token is retained.
 */
data class MoveJournalRecord(
    val request: SafeMoveRequest,
    val approvalEvidence: MoveApprovalEvidence?,
    val preflightEvidence: MoveCheckEvidence?,
    val postflightEvidence: MoveCheckEvidence?,
    val phase: MoveItemPhase,
    val itemOutcome: MoveItemOutcome,
    val operationOutcome: MoveOperationOutcome,
    val userApproved: Boolean?,
    val userApprovalAtEpochMillis: Long?,
    val writeAuthorized: Boolean?,
    val writeAuthorizationAtEpochMillis: Long?,
    val checkedPreconditions: MovePreconditions?,
    val preconditionsCheckedAtEpochMillis: Long?,
    val journalPersistedAtEpochMillis: Long?,
    val journalPersistenceFailedAtEpochMillis: Long?,
    val updateDispatchedAtEpochMillis: Long?,
    val updateInvocationObservation: UpdateInvocationObservation?,
    val updateAffectedRows: Int?,
    val updateInvocationObservedAtEpochMillis: Long?,
    val postUpdateResolution: PostUpdateResolution?,
    val postUpdateResolvedAtEpochMillis: Long?,
    val failureReason: MoveFailureReason?,
    val unknownReason: MoveUnknownReason?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val lastProcessSessionId: String,
    val recordVersion: Long,
) {
    val scope: MoveScope
        get() = request.scope

    companion object {
        fun initial(
            request: SafeMoveRequest,
            nowEpochMillis: Long,
            processSessionId: String,
            approvalEvidence: MoveApprovalEvidence? = null,
        ): MoveJournalRecord {
            require(nowEpochMillis >= 0) { "Journal time must not be negative" }
            require(processSessionId.isNotBlank()) { "Process session id must not be blank" }
            require(approvalEvidence == null || approvalEvidence.request == request) {
                "Approval evidence must describe the journal request"
            }
            return MoveJournalRecord(
                request = request,
                approvalEvidence = approvalEvidence,
                preflightEvidence = null,
                postflightEvidence = null,
                phase = MoveItemPhase.AWAITING_USER_APPROVAL,
                itemOutcome = MoveItemOutcome.PENDING,
                operationOutcome = MoveOperationOutcome.PENDING,
                userApproved = null,
                userApprovalAtEpochMillis = null,
                writeAuthorized = null,
                writeAuthorizationAtEpochMillis = null,
                checkedPreconditions = null,
                preconditionsCheckedAtEpochMillis = null,
                journalPersistedAtEpochMillis = null,
                journalPersistenceFailedAtEpochMillis = null,
                updateDispatchedAtEpochMillis = null,
                updateInvocationObservation = null,
                updateAffectedRows = null,
                updateInvocationObservedAtEpochMillis = null,
                postUpdateResolution = null,
                postUpdateResolvedAtEpochMillis = null,
                failureReason = null,
                unknownReason = null,
                createdAtEpochMillis = nowEpochMillis,
                updatedAtEpochMillis = nowEpochMillis,
                lastProcessSessionId = processSessionId,
                recordVersion = 0,
            )
        }
    }
}

sealed interface JournalStoreWriteResult {
    data object Applied : JournalStoreWriteResult

    data object Conflict : JournalStoreWriteResult

    data object MissingUndoTarget : JournalStoreWriteResult

    data object Failure : JournalStoreWriteResult
}

sealed interface JournalStoreReadResult {
    data class Found(val record: MoveJournalRecord) : JournalStoreReadResult

    data object Missing : JournalStoreReadResult

    data object Corrupt : JournalStoreReadResult

    data object Failure : JournalStoreReadResult
}

sealed interface JournalStoreListResult {
    data class Found(val records: List<MoveJournalRecord>) : JournalStoreListResult

    data object Corrupt : JournalStoreListResult

    data object Failure : JournalStoreListResult
}

/** Storage implementations must make each insert/replace atomic. */
interface MoveJournalStore {
    fun insert(record: MoveJournalRecord): JournalStoreWriteResult

    fun read(scope: MoveScope): JournalStoreReadResult

    fun replace(
        record: MoveJournalRecord,
        expectedVersion: Long,
    ): JournalStoreWriteResult

    fun readAll(): JournalStoreListResult
}

sealed interface MoveJournalAtomicRestoreResult {
    data object Applied : MoveJournalAtomicRestoreResult

    data object NoChanges : MoveJournalAtomicRestoreResult

    data object Conflict : MoveJournalAtomicRestoreResult

    data object Failure : MoveJournalAtomicRestoreResult
}

/** Restore implementations must compare and replace all journal rows in one transaction. */
interface MoveJournalAtomicRestoreTarget {
    fun restoreAllAtomically(
        expectedCurrent: List<MoveJournalRecord>,
        replacement: List<MoveJournalRecord>,
    ): MoveJournalAtomicRestoreResult
}

sealed interface MoveJournalMutationResult {
    data class Applied(val record: MoveJournalRecord) : MoveJournalMutationResult

    data object Conflict : MoveJournalMutationResult

    data object Missing : MoveJournalMutationResult

    data object MissingUndoTarget : MoveJournalMutationResult

    data object Rejected : MoveJournalMutationResult

    data object Corrupt : MoveJournalMutationResult

    data object StorageFailure : MoveJournalMutationResult
}

sealed interface MoveJournalLookupResult {
    data class Found(val record: MoveJournalRecord) : MoveJournalLookupResult

    data object Missing : MoveJournalLookupResult

    data object Corrupt : MoveJournalLookupResult

    data object StorageFailure : MoveJournalLookupResult
}

enum class MoveRecoveryDisposition {
    EXPLICIT_RESUME_REQUIRED,
    RECONCILIATION_REQUIRED,
    TERMINAL,
}

data class MoveRecoveryAssessment(
    val scope: MoveScope,
    val disposition: MoveRecoveryDisposition,
    val safeOutcome: MoveItemOutcome,
    val fromPreviousProcessSession: Boolean,
)

sealed interface MoveRecoveryScanResult {
    data class Available(val assessments: List<MoveRecoveryAssessment>) : MoveRecoveryScanResult

    data class Corrupt(val scope: MoveScope?) : MoveRecoveryScanResult

    data object StorageFailure : MoveRecoveryScanResult
}

class CorruptMoveJournalRecord(message: String) : IllegalStateException(message)

object MoveJournalRecordValidator {
    fun validate(record: MoveJournalRecord): MoveItemState = record.validatedState()
}

/**
 * Pure journal coordinator. It validates persisted history by replaying M0-02A events before any
 * state change. A successful UPDATE_DISPATCHED write is a prerequisite for a future executor; this
 * class itself never dispatches Android or filesystem work.
 */
class MoveJournalService(
    private val store: MoveJournalStore,
) {
    fun create(
        request: SafeMoveRequest,
        nowEpochMillis: Long,
        processSessionId: String,
        approvalEvidence: MoveApprovalEvidence? = null,
    ): MoveJournalMutationResult {
        val record = try {
            MoveJournalRecord.initial(
                request,
                nowEpochMillis,
                processSessionId,
                approvalEvidence,
            )
        } catch (_: IllegalArgumentException) {
            return MoveJournalMutationResult.Rejected
        }

        return when (store.insert(record)) {
            JournalStoreWriteResult.Applied -> MoveJournalMutationResult.Applied(record)
            JournalStoreWriteResult.Conflict -> MoveJournalMutationResult.Conflict
            JournalStoreWriteResult.MissingUndoTarget -> {
                MoveJournalMutationResult.MissingUndoTarget
            }
            JournalStoreWriteResult.Failure -> MoveJournalMutationResult.StorageFailure
        }
    }

    fun read(scope: MoveScope): MoveJournalLookupResult = when (val result = store.read(scope)) {
        is JournalStoreReadResult.Found -> try {
            MoveJournalRecordValidator.validate(result.record)
            MoveJournalLookupResult.Found(result.record)
        } catch (_: CorruptMoveJournalRecord) {
            MoveJournalLookupResult.Corrupt
        }
        JournalStoreReadResult.Missing -> MoveJournalLookupResult.Missing
        JournalStoreReadResult.Corrupt -> MoveJournalLookupResult.Corrupt
        JournalStoreReadResult.Failure -> MoveJournalLookupResult.StorageFailure
    }

    fun transition(
        scope: MoveScope,
        expectedVersion: Long,
        event: MoveEvent,
        nowEpochMillis: Long,
        processSessionId: String,
    ): MoveJournalMutationResult =
        transition(scope, expectedVersion, event, nowEpochMillis, processSessionId, closingOwner = false)

    private fun transition(
        scope: MoveScope,
        expectedVersion: Long,
        event: MoveEvent,
        nowEpochMillis: Long,
        processSessionId: String,
        closingOwner: Boolean,
    ): MoveJournalMutationResult {
        if (
            event.scope != scope ||
            expectedVersion < 0 ||
            nowEpochMillis < 0 ||
            processSessionId.isBlank()
        ) {
            return MoveJournalMutationResult.Rejected
        }

        val current = when (val result = store.read(scope)) {
            is JournalStoreReadResult.Found -> result.record
            JournalStoreReadResult.Missing -> return MoveJournalMutationResult.Missing
            JournalStoreReadResult.Corrupt -> return MoveJournalMutationResult.Corrupt
            JournalStoreReadResult.Failure -> return MoveJournalMutationResult.StorageFailure
        }
        if (current.recordVersion != expectedVersion) {
            return MoveJournalMutationResult.Conflict
        }
        if (event is MoveEvent.InterruptedBeforeDispatch &&
            ((current.lastProcessSessionId == processSessionId) != closingOwner ||
                current.updateDispatchedAtEpochMillis != null)
        ) return MoveJournalMutationResult.Rejected
        if (!current.acceptsStrongEvidenceEvent(event)) {
            return MoveJournalMutationResult.Rejected
        }

        val state = try {
            MoveJournalRecordValidator.validate(current)
        } catch (_: CorruptMoveJournalRecord) {
            return MoveJournalMutationResult.Corrupt
        }
        val nextState = try {
            SafeMoveStateMachine.transition(state, event)
        } catch (_: InvalidMoveTransition) {
            return MoveJournalMutationResult.Rejected
        }
        val nextRecord = try {
            current.withEvent(event, nextState, nowEpochMillis, processSessionId)
        } catch (_: IllegalArgumentException) {
            return MoveJournalMutationResult.Rejected
        }

        return when (store.replace(nextRecord, expectedVersion)) {
            JournalStoreWriteResult.Applied -> MoveJournalMutationResult.Applied(nextRecord)
            JournalStoreWriteResult.Conflict -> MoveJournalMutationResult.Conflict
            JournalStoreWriteResult.MissingUndoTarget -> MoveJournalMutationResult.Corrupt
            JournalStoreWriteResult.Failure -> MoveJournalMutationResult.StorageFailure
        }
    }

    /** Call after the owner has invalidated its callbacks and stopped submitting dispatch work. */
    internal fun retireOwnedUndispatched(scope: MoveScope, sessionId: String, now: Long) {
        val record = (read(scope) as? MoveJournalLookupResult.Found)?.record ?: return
        if (record.itemOutcome != MoveItemOutcome.PENDING ||
            record.updateDispatchedAtEpochMillis != null
        ) return
        transition(scope, record.recordVersion, MoveEvent.InterruptedBeforeDispatch(scope),
            maxOf(now, record.updatedAtEpochMillis), sessionId, closingOwner = true)
    }

    fun classifyRecovery(currentProcessSessionId: String): MoveRecoveryScanResult {
        if (currentProcessSessionId.isBlank()) {
            return MoveRecoveryScanResult.StorageFailure
        }
        val records = when (val result = store.readAll()) {
            is JournalStoreListResult.Found -> result.records
            JournalStoreListResult.Corrupt -> return MoveRecoveryScanResult.Corrupt(null)
            JournalStoreListResult.Failure -> return MoveRecoveryScanResult.StorageFailure
        }
        val assessments = ArrayList<MoveRecoveryAssessment>(records.size)
        for (record in records) {
            val state = try {
                MoveJournalRecordValidator.validate(record)
            } catch (_: CorruptMoveJournalRecord) {
                return MoveRecoveryScanResult.Corrupt(record.scope)
            }
            val disposition = when {
                state.outcome == MoveItemOutcome.UNKNOWN -> {
                    MoveRecoveryDisposition.RECONCILIATION_REQUIRED
                }
                state.phase == MoveItemPhase.UPDATE_DISPATCHED -> {
                    MoveRecoveryDisposition.RECONCILIATION_REQUIRED
                }
                state.outcome == MoveItemOutcome.SUCCEEDED ||
                    state.outcome == MoveItemOutcome.FAILED -> if (record.hasRequiredTerminalEvidence()) {
                        MoveRecoveryDisposition.TERMINAL
                    } else {
                        MoveRecoveryDisposition.RECONCILIATION_REQUIRED
                    }
                else -> MoveRecoveryDisposition.EXPLICIT_RESUME_REQUIRED
            }
            assessments += MoveRecoveryAssessment(
                scope = record.scope,
                disposition = disposition,
                safeOutcome = if (disposition == MoveRecoveryDisposition.RECONCILIATION_REQUIRED) {
                    MoveItemOutcome.UNKNOWN
                } else {
                    state.outcome
                },
                fromPreviousProcessSession =
                    record.lastProcessSessionId != currentProcessSessionId,
            )
        }
        return MoveRecoveryScanResult.Available(assessments)
    }

    fun finalizeInterruptedBeforeDispatch(sessionId: String, now: Long): MoveRecoveryScanResult {
        val scan = classifyRecovery(sessionId)
        if (scan !is MoveRecoveryScanResult.Available) return scan
        for (assessment in scan.assessments) {
            if (!assessment.fromPreviousProcessSession ||
                assessment.disposition != MoveRecoveryDisposition.EXPLICIT_RESUME_REQUIRED
            ) continue
            val record = (read(assessment.scope) as? MoveJournalLookupResult.Found)?.record
                ?: return MoveRecoveryScanResult.StorageFailure
            val result = transition(record.scope, record.recordVersion,
                MoveEvent.InterruptedBeforeDispatch(record.scope),
                maxOf(now, record.updatedAtEpochMillis), sessionId)
            if (result !is MoveJournalMutationResult.Applied) return MoveRecoveryScanResult.StorageFailure
        }
        return classifyRecovery(sessionId)
    }
}

private fun MoveJournalRecord.validatedState(): MoveItemState {
    try {
        require(createdAtEpochMillis >= 0)
        require(updatedAtEpochMillis >= createdAtEpochMillis)
        require(recordVersion >= 0)
        require(lastProcessSessionId.isNotBlank())
        require((userApproved == null) == (userApprovalAtEpochMillis == null))
        require((writeAuthorized == null) == (writeAuthorizationAtEpochMillis == null))
        require((checkedPreconditions == null) == (preconditionsCheckedAtEpochMillis == null))
        require(
            (updateInvocationObservation == null) ==
                (updateInvocationObservedAtEpochMillis == null),
        )
        require(
            (updateInvocationObservation == UpdateInvocationObservation.RETURNED) ==
                (updateAffectedRows != null),
        )
        require(updateAffectedRows == null || updateAffectedRows >= 0)
        require((postUpdateResolution == null) == (postUpdateResolvedAtEpochMillis == null))
        require(approvalEvidence == null || approvalEvidence.request == request)
        require(preflightEvidence == null || preflightEvidence.scope == scope)
        require(postflightEvidence == null || postflightEvidence.scope == scope)

        val eventTimes = listOfNotNull(
            userApprovalAtEpochMillis,
            writeAuthorizationAtEpochMillis,
            preconditionsCheckedAtEpochMillis,
            journalPersistedAtEpochMillis,
            journalPersistenceFailedAtEpochMillis,
            updateDispatchedAtEpochMillis,
            updateInvocationObservedAtEpochMillis,
            postUpdateResolvedAtEpochMillis,
        )
        require(eventTimes.all { it in createdAtEpochMillis..updatedAtEpochMillis })
        require(eventTimes == eventTimes.sorted())
        val interrupted = failureReason == MoveFailureReason.INTERRUPTED_BEFORE_DISPATCH
        require(recordVersion == eventTimes.size.toLong() + if (interrupted) 1 else 0)

        var state = MoveItemState.initial(request)
        userApproved?.let {
            state = SafeMoveStateMachine.transition(
                state,
                MoveEvent.UserApprovalRecorded(scope, it),
            )
        }
        writeAuthorized?.let {
            state = SafeMoveStateMachine.transition(
                state,
                MoveEvent.WriteAuthorizationRecorded(scope, it),
            )
        }
        checkedPreconditions?.let {
            state = SafeMoveStateMachine.transition(
                state,
                MoveEvent.PreconditionsChecked(scope, it),
            )
        }
        journalPersistedAtEpochMillis?.let {
            state = SafeMoveStateMachine.transition(state, MoveEvent.JournalPersisted(scope))
        }
        journalPersistenceFailedAtEpochMillis?.let {
            state = SafeMoveStateMachine.transition(
                state,
                MoveEvent.JournalPersistenceFailed(scope),
            )
        }
        updateDispatchedAtEpochMillis?.let {
            state = SafeMoveStateMachine.transition(state, MoveEvent.UpdateDispatched(scope))
        }
        updateInvocationObservation?.let {
            state = SafeMoveStateMachine.transition(
                state,
                MoveEvent.UpdateInvocationObserved(scope, it, updateAffectedRows),
            )
        }
        postUpdateResolution?.let {
            state = SafeMoveStateMachine.transition(
                state,
                MoveEvent.PostUpdateResolved(scope, it),
            )
        }

        if (interrupted) {
            require(updateDispatchedAtEpochMillis == null)
            state = SafeMoveStateMachine.transition(state, MoveEvent.InterruptedBeforeDispatch(scope))
        }
        require(state.phase == phase)
        require(state.outcome == itemOutcome)
        require(state.failureReason == failureReason)
        require(state.unknownReason == unknownReason)
        require(operationOutcome == state.outcome.toSingleItemOperationOutcome())
        return state
    } catch (error: RuntimeException) {
        throw CorruptMoveJournalRecord(error.message ?: "Invalid move journal record")
    }
}

private fun MoveJournalRecord.withEvent(
    event: MoveEvent,
    nextState: MoveItemState,
    nowEpochMillis: Long,
    processSessionId: String,
): MoveJournalRecord {
    require(nowEpochMillis >= updatedAtEpochMillis) { "Journal time must be monotonic" }
    require(processSessionId.isNotBlank()) { "Process session id must not be blank" }
    require(recordVersion < Long.MAX_VALUE) { "Journal record version is exhausted" }
    val base = copy(
        phase = nextState.phase,
        itemOutcome = nextState.outcome,
        operationOutcome = nextState.outcome.toSingleItemOperationOutcome(),
        failureReason = nextState.failureReason,
        unknownReason = nextState.unknownReason,
        updatedAtEpochMillis = nowEpochMillis,
        lastProcessSessionId = processSessionId,
        recordVersion = recordVersion + 1,
    )
    return when (event) {
        is MoveEvent.InterruptedBeforeDispatch -> base
        is MoveEvent.UserApprovalRecorded -> {
            require(userApproved == null)
            base.copy(
                userApproved = event.approved,
                userApprovalAtEpochMillis = nowEpochMillis,
            )
        }
        is MoveEvent.WriteAuthorizationRecorded -> {
            require(writeAuthorized == null)
            base.copy(
                writeAuthorized = event.granted,
                writeAuthorizationAtEpochMillis = nowEpochMillis,
            )
        }
        is MoveEvent.PreconditionsChecked -> {
            require(checkedPreconditions == null)
            base.copy(
                checkedPreconditions = event.preconditions,
                preconditionsCheckedAtEpochMillis = nowEpochMillis,
                preflightEvidence = event.evidence,
            )
        }
        is MoveEvent.JournalPersisted -> {
            require(journalPersistedAtEpochMillis == null)
            require(journalPersistenceFailedAtEpochMillis == null)
            base.copy(journalPersistedAtEpochMillis = nowEpochMillis)
        }
        is MoveEvent.JournalPersistenceFailed -> {
            require(journalPersistedAtEpochMillis == null)
            require(journalPersistenceFailedAtEpochMillis == null)
            base.copy(journalPersistenceFailedAtEpochMillis = nowEpochMillis)
        }
        is MoveEvent.UpdateDispatched -> {
            require(updateDispatchedAtEpochMillis == null)
            base.copy(updateDispatchedAtEpochMillis = nowEpochMillis)
        }
        is MoveEvent.UpdateInvocationObserved -> {
            require(updateInvocationObservation == null)
            base.copy(
                updateInvocationObservation = event.observation,
                updateAffectedRows = event.affectedRows,
                updateInvocationObservedAtEpochMillis = nowEpochMillis,
            )
        }
        is MoveEvent.PostUpdateResolved -> {
            require(postUpdateResolution == null)
            base.copy(
                postUpdateResolution = event.resolution,
                postUpdateResolvedAtEpochMillis = nowEpochMillis,
                postflightEvidence = event.evidence,
            )
        }
    }
}

private fun MoveJournalRecord.acceptsStrongEvidenceEvent(event: MoveEvent): Boolean = when (event) {
    is MoveEvent.PreconditionsChecked -> if (event.preconditions.allSatisfied) {
        approvalEvidence != null && event.evidence?.isStrongPreflightFor(approvalEvidence) == true
    } else {
        event.evidence == null || event.evidence.scope == scope
    }
    is MoveEvent.UpdateDispatched ->
        approvalEvidence != null && preflightEvidence?.isStrongPreflightFor(approvalEvidence) == true
    is MoveEvent.PostUpdateResolved -> when (event.resolution) {
        PostUpdateResolution.AMBIGUOUS -> event.evidence == null || event.evidence.scope == scope
        PostUpdateResolution.TARGET_STATE_VERIFIED,
        PostUpdateResolution.NO_MUTATION_PROVEN,
        -> approvalEvidence != null &&
            event.evidence?.isStrongTerminalFor(approvalEvidence, event.resolution) == true &&
            agreesWithSelectedContent(event.evidence)
    }
    else -> true
}

private fun MoveJournalRecord.agreesWithSelectedContent(post: MoveCheckEvidence?): Boolean {
    val before = preflightEvidence?.selectedContentSha256()
    val after = post?.selectedContentSha256()
    return before.equals(after, ignoreCase = true)
}

private fun MoveJournalRecord.hasRequiredTerminalEvidence(): Boolean = when {
    itemOutcome == MoveItemOutcome.SUCCEEDED -> approvalEvidence != null &&
        postflightEvidence?.isStrongTerminalFor(
            approvalEvidence,
            PostUpdateResolution.TARGET_STATE_VERIFIED,
        ) == true && agreesWithSelectedContent(postflightEvidence)
    failureReason == MoveFailureReason.NO_MUTATION_PROVEN_AFTER_DISPATCH ->
        approvalEvidence != null && postflightEvidence?.isStrongTerminalFor(
            approvalEvidence,
            PostUpdateResolution.NO_MUTATION_PROVEN,
        ) == true && agreesWithSelectedContent(postflightEvidence)
    else -> true
}

private fun MoveItemOutcome.toSingleItemOperationOutcome(): MoveOperationOutcome = when (this) {
    MoveItemOutcome.PENDING -> MoveOperationOutcome.PENDING
    MoveItemOutcome.SUCCEEDED -> MoveOperationOutcome.SUCCEEDED
    MoveItemOutcome.FAILED -> MoveOperationOutcome.FAILED
    MoveItemOutcome.UNKNOWN -> MoveOperationOutcome.UNKNOWN
}
