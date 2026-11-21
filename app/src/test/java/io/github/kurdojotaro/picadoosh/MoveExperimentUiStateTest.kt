package io.github.kurdojotaro.picadoosh

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveExperimentUiStateTest {
    @Test
    fun confirmationIsClosedUntilSourceTargetAndExplicitOptionExist() {
        assertFalse(MoveExperimentUiState().canConfirm)
        assertFalse(MoveExperimentUiState(sourceSummary = "source").canConfirm)
        assertFalse(
            MoveExperimentUiState(sourceSummary = "source", targetSummary = "target").canConfirm,
        )
        assertTrue(
            MoveExperimentUiState(
                sourceSummary = "source",
                targetSummary = "target",
                selectedTargetOption = "ST-01-A",
                approvalPrepared = true,
            ).canConfirm,
        )
    }

    @Test
    fun busyStateAlwaysClosesConfirmation() {
        assertFalse(
            MoveExperimentUiState(
                sourceSummary = "source",
                targetSummary = "target",
                selectedTargetOption = "ST-01-A",
                approvalPrepared = true,
                busy = true,
            ).canConfirm,
        )
    }

    @Test
    fun successfulForwardStateClosesStaleConfirmationWhileUndoIsAvailable() {
        assertFalse(
            MoveExperimentUiState(
                sourceSummary = "source",
                targetSummary = "target",
                selectedTargetOption = "ST-01-B",
                approvalPrepared = true,
                canPrepareUndo = true,
            ).canConfirm,
        )
    }

    @Test
    fun staleSummaryCannotConfirmWithoutACurrentlyPreparedApproval() {
        val state = MoveExperimentUiState(
            sourceSummary = "source",
            targetSummary = "target",
            selectedTargetOption = "ST-01-A",
        )

        assertFalse(state.canConfirm)
        assertFalse(state.canDecline)
    }

    @Test
    fun unknownOutcomeBlocksNewTargetSelectionUntilExplicitReconciliation() {
        assertFalse(
            MoveExperimentUiState(
                sourceSummary = "source",
                canReconcile = true,
            ).canSelectTarget,
        )
    }

    @Test
    fun preparedOperationCanBeExplicitlyDeclined() {
        assertTrue(
            MoveExperimentUiState(
                sourceSummary = "source",
                targetSummary = "target",
                selectedTargetOption = "ST-01-A",
                approvalPrepared = true,
            ).canDecline,
        )
    }
}
