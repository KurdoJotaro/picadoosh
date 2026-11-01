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
                canPrepareUndo = true,
            ).canConfirm,
        )
    }
}
