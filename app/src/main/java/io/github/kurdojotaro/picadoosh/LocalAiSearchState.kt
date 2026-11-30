package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem

enum class LocalAiModelStatus {
    UNCHECKED,
    VERIFYING,
    VERIFIED,
    INITIALIZING,
    MISSING,
    READY,
    INVALID,
}

enum class LocalAiTaskStatus {
    IDLE,
    INDEXING,
    PAUSING,
    PAUSED,
    CANCELLING,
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
    CATALOG_CHANGED,
    CAPACITY_EXCEEDED,
    RUNTIME_ERROR,
}

data class LocalAiSearchUiState(
    val modelStatus: LocalAiModelStatus = LocalAiModelStatus.UNCHECKED,
    val taskStatus: LocalAiTaskStatus = LocalAiTaskStatus.IDLE,
    val completed: Int = 0,
    val total: Int = 0,
    val succeededThisRun: Int = 0,
    val failedThisRun: Int = 0,
    val persistedThisRun: Int = 0,
    val existingIndexedCount: Int = 0,
    val indexedCount: Int = 0,
    val resultItems: List<LocalAiSearchResult>? = null,
    val searchAttempted: Boolean = false,
    val failure: LocalAiFailure? = null,
    val submittedQuery: String? = null,
) {
    val busy: Boolean
        get() = taskStatus == LocalAiTaskStatus.INDEXING ||
            taskStatus == LocalAiTaskStatus.PAUSING ||
            taskStatus == LocalAiTaskStatus.PAUSED ||
            taskStatus == LocalAiTaskStatus.CANCELLING ||
            taskStatus == LocalAiTaskStatus.SEARCHING

    val modelCanRun: Boolean
        get() = modelStatus == LocalAiModelStatus.VERIFIED ||
            modelStatus == LocalAiModelStatus.READY
}

internal fun LocalAiSearchUiState.forQuery(draft: String): LocalAiSearchUiState =
    if (submittedQuery == null || submittedQuery == draft.trim()) {
        this
    } else {
        copy(resultItems = null, searchAttempted = false, failure = null)
    }

data class LocalAiSearchResult(
    val item: MediaCatalogItem,
    val cosineScore: Float,
) {
    init {
        require(cosineScore.isFinite()) { "cosineScore must be finite" }
    }
}
