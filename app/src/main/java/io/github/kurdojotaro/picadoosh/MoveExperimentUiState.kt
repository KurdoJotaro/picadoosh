package io.github.kurdojotaro.picadoosh

data class MoveExperimentUiState(
    val status: String = "Sentetik taşıma veya geri alma işlemi başlatılmadı.",
    val sourceSummary: String? = null,
    val targetSummary: String? = null,
    val selectedTargetOption: String? = null,
    val approvalPrepared: Boolean = false,
    val busy: Boolean = false,
    val canPrepareUndo: Boolean = false,
    val canReconcile: Boolean = false,
) {
    val canConfirm: Boolean
        get() = approvalPrepared && !busy && !canPrepareUndo && !canReconcile &&
            sourceSummary != null && targetSummary != null && selectedTargetOption != null

    val canDecline: Boolean
        get() = canConfirm

    val canSelectTarget: Boolean
        get() = !busy && sourceSummary != null && !canPrepareUndo && !canReconcile
}
