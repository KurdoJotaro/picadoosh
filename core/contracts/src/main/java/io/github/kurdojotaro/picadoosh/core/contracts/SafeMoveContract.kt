package io.github.kurdojotaro.picadoosh.core.contracts

@JvmInline
value class MoveOperationId(val value: String) {
    init {
        require(value.isNotBlank()) { "Move operation id must not be blank" }
    }
}

@JvmInline
value class MoveItemId(val value: String) {
    init {
        require(value.isNotBlank()) { "Move item id must not be blank" }
    }
}

data class MoveScope(
    val operationId: MoveOperationId,
    val itemId: MoveItemId,
)

/**
 * Undo is a new operation. It references the earlier operation for audit purposes, but inherits
 * neither user approval nor write authorization.
 */
data class MoveOperationLink(
    val operationId: MoveOperationId,
    val undoOf: MoveOperationId? = null,
) {
    init {
        require(operationId != undoOf) { "Undo must use a new operation id" }
    }
}

data class MoveSourceIdentity(
    val itemId: MoveItemId,
    val contentUri: String,
    val volumeName: String,
    val mediaStoreId: Long,
) {
    init {
        require(contentUri.isNotBlank()) { "Content URI must not be blank" }
        require(volumeName.isNotBlank()) { "Source volume must not be blank" }
        require(mediaStoreId >= 0) { "MediaStore id must not be negative" }
    }
}

data class MoveSourceRevision(
    val displayName: String,
    val relativePath: String,
    val sizeBytes: Long,
    val modifiedEpochSeconds: Long,
    val generationModified: Long?,
) {
    init {
        require(displayName.isNotBlank()) { "Source display name must not be blank" }
        require(relativePath.isNotBlank()) { "Source relative path must not be blank" }
        require(sizeBytes >= 0) { "Source size must not be negative" }
        require(modifiedEpochSeconds >= 0) { "Source modified time must not be negative" }
        require(generationModified == null || generationModified >= 0) {
            "Source generation must not be negative"
        }
    }
}

data class MoveTarget(
    val volumeName: String,
    val relativePath: String,
    val displayName: String,
) {
    init {
        require(volumeName.isNotBlank()) { "Target volume must not be blank" }
        require(relativePath.isNotBlank()) { "Target relative path must not be blank" }
        require(displayName.isNotBlank()) { "Target display name must not be blank" }
    }
}

/** A user-reviewable, immutable snapshot. It does not grant permission to mutate media. */
data class SafeMoveRequest(
    val operation: MoveOperationLink,
    val source: MoveSourceIdentity,
    val approvedRevision: MoveSourceRevision,
    val target: MoveTarget,
) {
    init {
        require(source.volumeName == target.volumeName) {
            "Safe move contract does not support cross-volume moves"
        }
        require(approvedRevision.displayName == target.displayName) {
            "Safe move contract does not support renaming"
        }
        require(approvedRevision.relativePath != target.relativePath) {
            "Source and target relative paths must differ"
        }
    }

    val scope: MoveScope
        get() = MoveScope(operation.operationId, source.itemId)
}

enum class MoveItemPhase {
    AWAITING_USER_APPROVAL,
    AWAITING_WRITE_AUTHORIZATION,
    AWAITING_PRECONDITION_CHECK,
    AWAITING_JOURNAL,
    PRE_UPDATE_JOURNALED,
    UPDATE_DISPATCHED,
    POST_UPDATE_VERIFIED,
    TERMINAL_NO_MUTATION,
}

enum class MoveItemOutcome {
    PENDING,
    SUCCEEDED,
    FAILED,
    UNKNOWN,
}

enum class MoveOperationOutcome {
    PENDING,
    SUCCEEDED,
    PARTIAL,
    FAILED,
    UNKNOWN,
}

enum class MoveFailureReason {
    INTERRUPTED_BEFORE_DISPATCH,
    USER_DECLINED,
    WRITE_AUTHORIZATION_DENIED,
    PRECONDITION_FAILED,
    JOURNAL_PERSISTENCE_FAILED,
    NO_MUTATION_PROVEN_AFTER_DISPATCH,
}

enum class MoveUnknownReason {
    POST_UPDATE_STATE_AMBIGUOUS,
}

/**
 * Values are observations made immediately before an update would be dispatched. This contract
 * deliberately does not perform Android or filesystem work.
 */
data class MovePreconditions(
    val writeAccessStillValid: Boolean,
    val sourceIsReadable: Boolean,
    val sourceIdentityMatches: Boolean,
    val sourceRevisionMatches: Boolean,
    val sourceAndTargetShareVolume: Boolean,
    val targetPathIsCompatible: Boolean,
    val targetNameIsAvailable: Boolean,
) {
    val allSatisfied: Boolean
        get() = writeAccessStillValid &&
            sourceIsReadable &&
            sourceIdentityMatches &&
            sourceRevisionMatches &&
            sourceAndTargetShareVolume &&
            targetPathIsCompatible &&
            targetNameIsAvailable
}

sealed interface MoveEvent {
    data class InterruptedBeforeDispatch(override val scope: MoveScope) : MoveEvent
    val scope: MoveScope

    data class UserApprovalRecorded(
        override val scope: MoveScope,
        val approved: Boolean,
    ) : MoveEvent

    data class WriteAuthorizationRecorded(
        override val scope: MoveScope,
        val granted: Boolean,
    ) : MoveEvent

    data class PreconditionsChecked(
        override val scope: MoveScope,
        val preconditions: MovePreconditions,
        val evidence: MoveCheckEvidence? = null,
    ) : MoveEvent

    data class JournalPersisted(
        override val scope: MoveScope,
    ) : MoveEvent

    data class JournalPersistenceFailed(
        override val scope: MoveScope,
    ) : MoveEvent

    data class UpdateDispatched(
        override val scope: MoveScope,
    ) : MoveEvent

    data class UpdateInvocationObserved(
        override val scope: MoveScope,
        val observation: UpdateInvocationObservation,
        val affectedRows: Int? = null,
    ) : MoveEvent {
        init {
            require(
                when (observation) {
                    UpdateInvocationObservation.RETURNED -> affectedRows != null && affectedRows >= 0
                    UpdateInvocationObservation.THREW -> affectedRows == null
                },
            ) { "Update invocation observation and affected row count are inconsistent" }
        }
    }

    data class PostUpdateResolved(
        override val scope: MoveScope,
        val resolution: PostUpdateResolution,
        val evidence: MoveCheckEvidence? = null,
    ) : MoveEvent
}

enum class UpdateInvocationObservation {
    RETURNED,
    THREW,
}

enum class PostUpdateResolution {
    TARGET_STATE_VERIFIED,
    NO_MUTATION_PROVEN,
    AMBIGUOUS,
}

class MoveItemState private constructor(
    val request: SafeMoveRequest,
    val phase: MoveItemPhase,
    val outcome: MoveItemOutcome,
    val failureReason: MoveFailureReason? = null,
    val unknownReason: MoveUnknownReason? = null,
) {
    val scope: MoveScope
        get() = request.scope

    val operation: MoveOperationLink
        get() = request.operation

    val itemId: MoveItemId
        get() = request.source.itemId

    init {
        require((outcome == MoveItemOutcome.FAILED) == (failureReason != null)) {
            "FAILED requires exactly one failure reason"
        }
        require((outcome == MoveItemOutcome.UNKNOWN) == (unknownReason != null)) {
            "UNKNOWN requires exactly one uncertainty reason"
        }
        require(
            when (outcome) {
                MoveItemOutcome.PENDING -> phase != MoveItemPhase.POST_UPDATE_VERIFIED &&
                    phase != MoveItemPhase.TERMINAL_NO_MUTATION
                MoveItemOutcome.SUCCEEDED -> phase == MoveItemPhase.POST_UPDATE_VERIFIED
                MoveItemOutcome.FAILED -> phase == MoveItemPhase.TERMINAL_NO_MUTATION
                MoveItemOutcome.UNKNOWN -> phase == MoveItemPhase.UPDATE_DISPATCHED
            },
        ) { "Move outcome $outcome is inconsistent with phase $phase" }
    }

    companion object {
        fun initial(request: SafeMoveRequest): MoveItemState = MoveItemState(
            request = request,
            phase = MoveItemPhase.AWAITING_USER_APPROVAL,
            outcome = MoveItemOutcome.PENDING,
        )
    }

    internal fun evolve(
        phase: MoveItemPhase = this.phase,
        outcome: MoveItemOutcome = this.outcome,
        failureReason: MoveFailureReason? = this.failureReason,
        unknownReason: MoveUnknownReason? = this.unknownReason,
    ): MoveItemState = MoveItemState(
        request = request,
        phase = phase,
        outcome = outcome,
        failureReason = failureReason,
        unknownReason = unknownReason,
    )
}

class InvalidMoveTransition(message: String) : IllegalStateException(message)

/**
 * A fail-closed, side-effect-free transition validator. It exposes no retry event. Once an item
 * is SUCCEEDED, FAILED, or UNKNOWN, no further transition is accepted.
 */
object SafeMoveStateMachine {
    fun transition(
        state: MoveItemState,
        event: MoveEvent,
    ): MoveItemState {
        if (state.outcome != MoveItemOutcome.PENDING) {
            throw InvalidMoveTransition("Terminal move state cannot transition: ${state.outcome}")
        }
        if (event.scope != state.scope) {
            throw InvalidMoveTransition("Move event belongs to a different operation or item")
        }

        if (event is MoveEvent.InterruptedBeforeDispatch &&
            state.phase in setOf(MoveItemPhase.AWAITING_USER_APPROVAL,
                MoveItemPhase.AWAITING_WRITE_AUTHORIZATION, MoveItemPhase.AWAITING_PRECONDITION_CHECK,
                MoveItemPhase.AWAITING_JOURNAL, MoveItemPhase.PRE_UPDATE_JOURNALED)
        ) return state.failed(MoveFailureReason.INTERRUPTED_BEFORE_DISPATCH)

        return when (state.phase) {
            MoveItemPhase.AWAITING_USER_APPROVAL -> state.recordUserApproval(event)
            MoveItemPhase.AWAITING_WRITE_AUTHORIZATION -> state.recordWriteAuthorization(event)
            MoveItemPhase.AWAITING_PRECONDITION_CHECK -> state.recordPreconditions(event)
            MoveItemPhase.AWAITING_JOURNAL -> state.recordJournal(event)
            MoveItemPhase.PRE_UPDATE_JOURNALED -> state.recordDispatch(event)
            MoveItemPhase.UPDATE_DISPATCHED -> state.recordAfterDispatch(event)
            MoveItemPhase.POST_UPDATE_VERIFIED,
            MoveItemPhase.TERMINAL_NO_MUTATION,
            -> throw InvalidMoveTransition("Terminal move phase cannot transition: ${state.phase}")
        }
    }

    private fun MoveItemState.recordUserApproval(event: MoveEvent): MoveItemState {
        val approval = event as? MoveEvent.UserApprovalRecorded
            ?: invalid(event)
        return if (approval.approved) {
            evolve(phase = MoveItemPhase.AWAITING_WRITE_AUTHORIZATION)
        } else {
            failed(MoveFailureReason.USER_DECLINED)
        }
    }

    private fun MoveItemState.recordWriteAuthorization(event: MoveEvent): MoveItemState {
        val authorization = event as? MoveEvent.WriteAuthorizationRecorded
            ?: invalid(event)
        return if (authorization.granted) {
            evolve(phase = MoveItemPhase.AWAITING_PRECONDITION_CHECK)
        } else {
            failed(MoveFailureReason.WRITE_AUTHORIZATION_DENIED)
        }
    }

    private fun MoveItemState.recordPreconditions(event: MoveEvent): MoveItemState {
        val check = event as? MoveEvent.PreconditionsChecked
            ?: invalid(event)
        return if (check.preconditions.allSatisfied) {
            evolve(phase = MoveItemPhase.AWAITING_JOURNAL)
        } else {
            failed(MoveFailureReason.PRECONDITION_FAILED)
        }
    }

    private fun MoveItemState.recordJournal(event: MoveEvent): MoveItemState = when (event) {
        is MoveEvent.JournalPersisted -> evolve(phase = MoveItemPhase.PRE_UPDATE_JOURNALED)
        is MoveEvent.JournalPersistenceFailed -> failed(
            MoveFailureReason.JOURNAL_PERSISTENCE_FAILED,
        )
        else -> invalid(event)
    }

    private fun MoveItemState.recordDispatch(event: MoveEvent): MoveItemState {
        if (event !is MoveEvent.UpdateDispatched) {
            invalid(event)
        }
        return evolve(phase = MoveItemPhase.UPDATE_DISPATCHED)
    }

    private fun MoveItemState.recordAfterDispatch(event: MoveEvent): MoveItemState = when (event) {
        is MoveEvent.UpdateInvocationObserved -> this
        is MoveEvent.PostUpdateResolved -> when (event.resolution) {
            PostUpdateResolution.TARGET_STATE_VERIFIED -> evolve(
                phase = MoveItemPhase.POST_UPDATE_VERIFIED,
                outcome = MoveItemOutcome.SUCCEEDED,
            )
            PostUpdateResolution.NO_MUTATION_PROVEN -> failed(
                MoveFailureReason.NO_MUTATION_PROVEN_AFTER_DISPATCH,
            )
            PostUpdateResolution.AMBIGUOUS -> evolve(
                outcome = MoveItemOutcome.UNKNOWN,
                unknownReason = MoveUnknownReason.POST_UPDATE_STATE_AMBIGUOUS,
            )
        }
        else -> invalid(event)
    }

    private fun MoveItemState.failed(reason: MoveFailureReason): MoveItemState = evolve(
        phase = MoveItemPhase.TERMINAL_NO_MUTATION,
        outcome = MoveItemOutcome.FAILED,
        failureReason = reason,
    )

    private fun MoveItemState.invalid(event: MoveEvent): Nothing = throw InvalidMoveTransition(
        "${event::class.simpleName} is not allowed from $phase",
    )
}

data class MoveOperationSnapshot(
    val operation: MoveOperationLink,
    val items: List<MoveItemState>,
) {
    init {
        require(items.isNotEmpty()) { "Move operation must contain at least one item" }
        require(items.all { it.operation == operation }) {
            "All items must belong to the same move operation"
        }
        require(items.map { it.itemId }.distinct().size == items.size) {
            "Move operation cannot contain the same item twice"
        }
    }

    val outcome: MoveOperationOutcome
        get() {
            val outcomes = items.map { it.outcome }
            return when {
                MoveItemOutcome.UNKNOWN in outcomes -> MoveOperationOutcome.UNKNOWN
                MoveItemOutcome.PENDING in outcomes -> MoveOperationOutcome.PENDING
                outcomes.all { it == MoveItemOutcome.SUCCEEDED } -> MoveOperationOutcome.SUCCEEDED
                outcomes.all { it == MoveItemOutcome.FAILED } -> MoveOperationOutcome.FAILED
                else -> MoveOperationOutcome.PARTIAL
            }
        }
}
