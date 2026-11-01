package io.github.kurdojotaro.picadoosh

data class MoveExperimentUiState(
    val status: String = "Sentetik taşıma deneyi başlatılmadı.",
    val sourceSummary: String? = null,
    val targetSummary: String? = null,
    val selectedTargetOption: String? = null,
    val busy: Boolean = false,
    val canPrepareUndo: Boolean = false,
    val canReconcile: Boolean = false,
) {
    val canConfirm: Boolean
        get() = !busy && !canPrepareUndo && sourceSummary != null && targetSummary != null &&
            selectedTargetOption != null
}
