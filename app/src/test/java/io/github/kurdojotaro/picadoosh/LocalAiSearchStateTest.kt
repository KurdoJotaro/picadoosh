package io.github.kurdojotaro.picadoosh

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalAiSearchStateTest {
    @Test
    fun cancellingAndPausingRemainBusyUntilWorkerAcknowledgesBoundary() {
        assertTrue(LocalAiSearchUiState(taskStatus = LocalAiTaskStatus.PAUSING).busy)
        assertTrue(LocalAiSearchUiState(taskStatus = LocalAiTaskStatus.CANCELLING).busy)
        assertFalse(LocalAiSearchUiState(taskStatus = LocalAiTaskStatus.CANCELLED).busy)
    }

    @Test
    fun verifiedArtifactCanStartWorkButReadyMeansRuntimeInitialized() {
        assertTrue(LocalAiSearchUiState(modelStatus = LocalAiModelStatus.VERIFIED).modelCanRun)
        assertTrue(LocalAiSearchUiState(modelStatus = LocalAiModelStatus.READY).modelCanRun)
        assertFalse(LocalAiSearchUiState(modelStatus = LocalAiModelStatus.VERIFYING).modelCanRun)
        assertFalse(LocalAiSearchUiState(modelStatus = LocalAiModelStatus.INITIALIZING).modelCanRun)
    }
}
