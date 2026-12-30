package io.github.kurdojotaro.picadoosh.core.contracts

/**
 * Foreground, single-item interaction state. The caller must show the prepared snapshot before
 * calling [confirm], then launch an OS write request for that exact approval. No Android grant is
 * stored here and a recreated session cannot resume an old confirmation.
 */
class ProductionMoveSession(
    private val preparation: MovePreparation,
    private val coordinator: SingleItemMoveCoordinator,
) {
    private var prepared: MoveApprovalEvidence? = null
    private var awaitingSystem: MoveApprovalEvidence? = null

    @Synchronized
    fun prepareForward(
        selected: MediaCatalogItem,
        permission: MediaPermissionSnapshot,
        operationId: MoveOperationId,
    ): ProductionMovePreparationResult {
        if (prepared != null || awaitingSystem != null) {
            return ProductionMovePreparationResult.Blocked(
                ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE,
            )
        }
        return preparation.forward(selected, permission, operationId).also {
            if (it is ProductionMovePreparationResult.Ready) prepared = it.approval
        }
    }

    @Synchronized
    fun prepareUndo(
        previousScope: MoveScope,
        permission: MediaPermissionSnapshot,
        operationId: MoveOperationId,
    ): ProductionMovePreparationResult {
        if (prepared != null || awaitingSystem != null) {
            return ProductionMovePreparationResult.Blocked(
                ProductionMovePreparationResult.Reason.JOURNAL_UNAVAILABLE_OR_UNSAFE,
            )
        }
        return preparation.undo(previousScope, permission, operationId).also {
            if (it is ProductionMovePreparationResult.Ready) prepared = it.approval
        }
    }

    @Synchronized
    fun decline(): MoveCoordinatorResult {
        val approval = prepared ?: return MoveCoordinatorResult.Blocked("No prepared item")
        prepared = null
        return coordinator.recordUserDecision(approval, approved = false)
    }

    @Synchronized
    fun confirm(): MoveCoordinatorResult {
        val approval = prepared ?: return MoveCoordinatorResult.Blocked("No prepared item")
        prepared = null
        val result = coordinator.recordUserDecision(approval, approved = true)
        if (result is MoveCoordinatorResult.AwaitingSystemAuthorization) {
            awaitingSystem = approval
        }
        return result
    }

    @Synchronized
    fun systemAuthorizationResult(
        scope: MoveScope,
        granted: Boolean,
    ): MoveCoordinatorResult {
        val approval = awaitingSystem
            ?: return MoveCoordinatorResult.Blocked("No current system request")
        if (approval.request.scope != scope) {
            return MoveCoordinatorResult.Blocked("System result belongs to another item")
        }
        awaitingSystem = null
        return coordinator.recordSystemAuthorization(scope, granted)
    }

    /** Dispatch only from a background executor after a current-process system grant. */
    fun executeAuthorized(
        scope: MoveScope,
        permission: MediaPermissionSnapshot,
        canBeginDispatch: () -> Boolean = { true },
    ): MoveCoordinatorResult = coordinator.executeAuthorized(scope, permission, canBeginDispatch)

    fun retireClosedAttempt(scope: MoveScope) = coordinator.retireOwnedUndispatched(scope)

    @Synchronized
    fun discardUnsubmittedPreview() {
        prepared = null
    }

    fun reconcileOnly(scope: MoveScope, permission: MediaPermissionSnapshot): MoveCoordinatorResult =
        coordinator.reconcilePending(scope, permission)

    fun recoveryStatus(): MoveRecoveryScanResult = coordinator.recoverInterruptedBeforeDispatch()
}
