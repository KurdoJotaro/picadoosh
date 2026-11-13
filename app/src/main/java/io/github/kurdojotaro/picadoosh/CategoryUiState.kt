package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.feature.ai.CategorySuggestionScope

data class SourceFolderCategory(
    val key: String,
    val displayName: String,
    val items: List<MediaCatalogItem>,
)

data class CategorySuggestionItem(
    val item: MediaCatalogItem,
    val relativeScore: Float,
)

data class UserCategoryContent(
    val category: UserCategory,
    val acceptedItems: List<MediaCatalogItem>,
    val suggestions: List<CategorySuggestionItem>,
    val scope: CategorySuggestionScope?,
    val unavailableDecisionCount: Int,
    val status: CategorySuggestionStatus,
)

enum class CategorySuggestionStatus {
    AVAILABLE,
    WAITING_FOR_INDEX,
    MISSING_POSITIVE_EXAMPLE,
    INDEX_FAILURE,
}

enum class CategoryUiFailure {
    INVALID_NAME,
    DUPLICATE_CATEGORY,
    STALE_MEDIA,
    STORE_UNAVAILABLE,
    DECISION_CONFLICT,
    CATALOG_REFRESH_REQUIRED,
    CATALOG_QUERY_FAILED,
    CATALOG_CAPACITY_EXCEEDED,
}

data class CategoryUiState(
    val loading: Boolean = false,
    val catalogLoaded: Boolean = false,
    val catalogComplete: Boolean = false,
    val loadedMediaCount: Int = 0,
    val loadedImageCount: Int = 0,
    val indexedCurrentImageCount: Int = 0,
    val sourceFolders: List<SourceFolderCategory> = emptyList(),
    val userCategories: List<UserCategoryContent> = emptyList(),
    val failure: CategoryUiFailure? = null,
)

internal fun CategoryDecision.matches(item: MediaCatalogItem): Boolean =
    media.volumeName == item.volumeName &&
        media.mediaStoreId == item.mediaStoreId &&
        media.contentUri == item.contentUri &&
        media.kind == item.kind &&
        media.modifiedEpochSeconds == item.modifiedEpochSeconds &&
        media.sizeBytes == item.sizeBytes
