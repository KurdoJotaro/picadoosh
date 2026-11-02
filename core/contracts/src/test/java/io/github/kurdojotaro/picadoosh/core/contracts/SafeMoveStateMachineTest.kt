package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SafeMoveStateMachineTest {
    @Test
    fun `update cannot be dispatched without write authorization`() {
        val state = initialState().transition(MoveEvent.UserApprovalRecorded(scope, approved = true))

        assertThrows(InvalidMoveTransition::class.java) {
            state.transition(MoveEvent.UpdateDispatched(scope))
        }

        val denied = state.transition(
            MoveEvent.WriteAuthorizationRecorded(scope, granted = false),
        )
        assertEquals(MoveItemOutcome.FAILED, denied.outcome)
        assertEquals(MoveFailureReason.WRITE_AUTHORIZATION_DENIED, denied.failureReason)
    }

    @Test
    fun `update cannot be dispatched before durable journal confirmation`() {
        val state = initialState()
            .advanceToPreconditions()
            .transition(MoveEvent.PreconditionsChecked(scope, safePreconditions))

        assertEquals(MoveItemPhase.AWAITING_JOURNAL, state.phase)
        assertThrows(InvalidMoveTransition::class.java) {
            state.transition(MoveEvent.UpdateDispatched(scope))
        }
    }

    @Test
    fun `valid sequence reaches success only after post update verification`() {
        val journaled = initialState().advanceToJournaled()
        val dispatched = journaled.transition(MoveEvent.UpdateDispatched(scope))

        assertEquals(MoveItemOutcome.PENDING, journaled.outcome)
        assertEquals(MoveItemOutcome.PENDING, dispatched.outcome)

        val verified = dispatched.transition(
            MoveEvent.PostUpdateResolved(scope, PostUpdateResolution.TARGET_STATE_VERIFIED),
        )
        assertEquals(MoveItemPhase.POST_UPDATE_VERIFIED, verified.phase)
        assertEquals(MoveItemOutcome.SUCCEEDED, verified.outcome)
    }

    @Test
    fun `invalid transitions are rejected`() {
        val state = initialState()

        assertThrows(InvalidMoveTransition::class.java) {
            state.transition(MoveEvent.JournalPersisted(scope))
        }
        assertThrows(InvalidMoveTransition::class.java) {
            state.transition(MoveEvent.PostUpdateResolved(scope, PostUpdateResolution.AMBIGUOUS))
        }
    }

    @Test
    fun `unknown is terminal and has no automatic retry path`() {
        val unknown = initialState()
            .advanceToJournaled()
            .transition(MoveEvent.UpdateDispatched(scope))
            .transition(MoveEvent.PostUpdateResolved(scope, PostUpdateResolution.AMBIGUOUS))

        assertEquals(MoveItemOutcome.UNKNOWN, unknown.outcome)
        assertEquals(MoveUnknownReason.POST_UPDATE_STATE_AMBIGUOUS, unknown.unknownReason)
        assertThrows(InvalidMoveTransition::class.java) {
            unknown.transition(MoveEvent.UpdateDispatched(scope))
        }
    }

    @Test
    fun `single item operation reports success and proven failure`() {
        val succeeded = initialState()
            .advanceToJournaled()
            .transition(MoveEvent.UpdateDispatched(scope))
            .transition(
                MoveEvent.PostUpdateResolved(
                    scope,
                    PostUpdateResolution.TARGET_STATE_VERIFIED,
                ),
            )
        val failed = initialState().transition(
            MoveEvent.UserApprovalRecorded(scope, approved = false),
        )

        assertEquals(
            MoveOperationOutcome.SUCCEEDED,
            MoveOperationSnapshot(operation, listOf(succeeded)).outcome,
        )
        assertEquals(
            MoveOperationOutcome.FAILED,
            MoveOperationSnapshot(operation, listOf(failed)).outcome,
        )
    }

    @Test
    fun `multi item operation represents partial only after known terminal outcomes`() {
        val succeeded = terminalState(
            itemId = MoveItemId("item-success"),
            resolution = PostUpdateResolution.TARGET_STATE_VERIFIED,
        )
        val failed = terminalState(
            itemId = MoveItemId("item-failed"),
            resolution = PostUpdateResolution.NO_MUTATION_PROVEN,
        )

        val snapshot = MoveOperationSnapshot(operation, listOf(succeeded, failed))
        assertEquals(MoveOperationOutcome.PARTIAL, snapshot.outcome)
    }

    @Test
    fun `undo is a new linked operation that requires fresh approval`() {
        val originalId = operation.operationId
        val undoOperation = MoveOperationLink(
            operationId = MoveOperationId("operation-undo"),
            undoOf = originalId,
        )
        val undoState = MoveItemState.initial(requestFor(itemId, undoOperation))

        assertEquals(MoveItemPhase.AWAITING_USER_APPROVAL, undoState.phase)
        assertThrows(InvalidMoveTransition::class.java) {
            undoState.transition(MoveEvent.UserApprovalRecorded(scope, approved = true))
        }
        assertThrows(IllegalArgumentException::class.java) {
            MoveOperationLink(operationId = originalId, undoOf = originalId)
        }
    }

    @Test
    fun `events from another operation or item cannot be mixed`() {
        val otherOperation = MoveScope(MoveOperationId("operation-other"), itemId)
        val otherItem = MoveScope(operation.operationId, MoveItemId("item-other"))

        assertThrows(InvalidMoveTransition::class.java) {
            initialState().transition(
                MoveEvent.UserApprovalRecorded(otherOperation, approved = true),
            )
        }
        assertThrows(InvalidMoveTransition::class.java) {
            initialState().transition(MoveEvent.UserApprovalRecorded(otherItem, approved = true))
        }
    }

    @Test
    fun `ambiguous result can never be summarized as success`() {
        val ambiguous = terminalState(
            itemId = itemId,
            resolution = PostUpdateResolution.AMBIGUOUS,
        )

        assertEquals(MoveItemOutcome.UNKNOWN, ambiguous.outcome)
        assertEquals(
            MoveOperationOutcome.UNKNOWN,
            MoveOperationSnapshot(operation, listOf(ambiguous)).outcome,
        )
    }

    @Test
    fun `unsafe preconditions stop before journal and dispatch`() {
        val unsafe = safePreconditions.copy(sourceRevisionMatches = false)
        val result = initialState()
            .advanceToPreconditions()
            .transition(MoveEvent.PreconditionsChecked(scope, unsafe))

        assertEquals(MoveItemPhase.TERMINAL_NO_MUTATION, result.phase)
        assertEquals(MoveItemOutcome.FAILED, result.outcome)
        assertEquals(MoveFailureReason.PRECONDITION_FAILED, result.failureReason)
        assertThrows(InvalidMoveTransition::class.java) {
            result.transition(MoveEvent.UpdateDispatched(scope))
        }
    }

    @Test
    fun `journal persistence failure is a proven no mutation failure`() {
        val result = initialState()
            .advanceToPreconditions()
            .transition(MoveEvent.PreconditionsChecked(scope, safePreconditions))
            .transition(MoveEvent.JournalPersistenceFailed(scope))

        assertEquals(MoveItemOutcome.FAILED, result.outcome)
        assertEquals(MoveFailureReason.JOURNAL_PERSISTENCE_FAILED, result.failureReason)
    }

    @Test
    fun `safe move request rejects cross volume move and rename`() {
        val request = requestFor(itemId)

        assertThrows(IllegalArgumentException::class.java) {
            request.copy(target = request.target.copy(volumeName = "external_secondary"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            request.copy(target = request.target.copy(displayName = "renamed.jpg"))
        }
    }

    @Test
    fun `update return observation remains pending until post state is verified`() {
        val dispatched = initialState()
            .advanceToJournaled()
            .transition(MoveEvent.UpdateDispatched(scope))
        val observed = dispatched.transition(
            MoveEvent.UpdateInvocationObserved(
                scope = scope,
                observation = UpdateInvocationObservation.RETURNED,
                affectedRows = 1,
            ),
        )

        assertEquals(MoveItemPhase.UPDATE_DISPATCHED, observed.phase)
        assertEquals(MoveItemOutcome.PENDING, observed.outcome)
    }

    private fun initialState(
        selectedItemId: MoveItemId = itemId,
    ): MoveItemState = MoveItemState.initial(requestFor(selectedItemId))

    private fun MoveItemState.advanceToPreconditions(): MoveItemState = transition(
        MoveEvent.UserApprovalRecorded(scope, approved = true),
    ).transition(
        MoveEvent.WriteAuthorizationRecorded(scope, granted = true),
    )

    private fun MoveItemState.advanceToJournaled(): MoveItemState = advanceToPreconditions()
        .transition(MoveEvent.PreconditionsChecked(scope, safePreconditions))
        .transition(MoveEvent.JournalPersisted(scope))

    private fun terminalState(
        itemId: MoveItemId,
        resolution: PostUpdateResolution,
    ): MoveItemState {
        val state = initialState(itemId)
        return state
            .advanceToJournaled()
            .transition(MoveEvent.UpdateDispatched(state.scope))
            .transition(MoveEvent.PostUpdateResolved(state.scope, resolution))
    }

    private fun MoveItemState.transition(event: MoveEvent): MoveItemState =
        SafeMoveStateMachine.transition(this, event)

    private companion object {
        val operation = MoveOperationLink(MoveOperationId("operation-1"))
        val itemId = MoveItemId("item-1")
        val scope = MoveScope(operation.operationId, itemId)
        fun requestFor(
            itemId: MoveItemId,
            selectedOperation: MoveOperationLink = operation,
        ) = SafeMoveRequest(
            operation = selectedOperation,
            source = MoveSourceIdentity(
                itemId = itemId,
                contentUri = "content://media/external/images/media/1",
                volumeName = "external_primary",
                mediaStoreId = 1,
            ),
            approvedRevision = MoveSourceRevision(
                displayName = "synthetic.jpg",
                relativePath = "DCIM/TestSource/",
                sizeBytes = 128,
                modifiedEpochSeconds = 1,
                generationModified = 1,
            ),
            target = MoveTarget(
                volumeName = "external_primary",
                relativePath = "DCIM/Silinecekler/",
                displayName = "synthetic.jpg",
            ),
        )

        val safePreconditions = MovePreconditions(
            writeAccessStillValid = true,
            sourceIsReadable = true,
            sourceIdentityMatches = true,
            sourceRevisionMatches = true,
            sourceAndTargetShareVolume = true,
            targetPathIsCompatible = true,
            targetNameIsAvailable = true,
        )
    }
}
