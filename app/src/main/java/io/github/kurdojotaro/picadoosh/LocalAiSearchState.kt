package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem

enum class LocalAiModelStatus {
    UNCHECKED,
    VERIFYING,
    MISSING,
    READY,
    INVALID,
}

enum class LocalAiTaskStatus {
    IDLE,
    INDEXING,
    PAUSED,
    SEARCHING,
    COMPLETED,
    CANCELLED,
    FAILED,
}

enum class LocalAiFailure {
    MODEL_UNAVAILABLE,
    PERMISSION_CHANGED,
    MEDIA_UNAVAILABLE,
    MEDIA_TOO_LARGE,
    INDEX_UNAVAILABLE,
    RUNTIME_ERROR,
}

data class LocalAiSearchUiState(
    val modelStatus: LocalAiModelStatus = LocalAiModelStatus.UNCHECKED,
    val taskStatus: LocalAiTaskStatus = LocalAiTaskStatus.IDLE,
    val completed: Int = 0,
    val total: Int = 0,
    val indexedCount: Int = 0,
    val resultItems: List<LocalAiSearchResult>? = null,
    val searchAttempted: Boolean = false,
    val failure: LocalAiFailure? = null,
) {
    val busy: Boolean
        get() = taskStatus == LocalAiTaskStatus.INDEXING ||
            taskStatus == LocalAiTaskStatus.PAUSED ||
            taskStatus == LocalAiTaskStatus.SEARCHING
}

data class LocalAiSearchResult(
    val item: MediaCatalogItem,
    val cosineScore: Float,
) {
    init {
        require(cosineScore.isFinite()) { "cosineScore must be finite" }
    }
}
