package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot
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

internal enum class PhotoCategoryMembership { AVAILABLE, MEMBER, REJECTED, STALE }

internal data class PhotoCategoryChoice(
    val category: UserCategory,
    val membership: PhotoCategoryMembership,
)

internal data class PhotoCategoryEditor(
    val item: MediaCatalogItem,
    val choices: List<PhotoCategoryChoice> = emptyList(),
    val loading: Boolean = true,
    val failure: CategoryUiFailure? = null,
    val saved: Boolean = false,
)

internal fun UserCategorySnapshot.choicesFor(item: MediaCatalogItem): List<PhotoCategoryChoice> {
    val byCategory = decisions.asSequence()
        .filter { it.media.volumeName == item.volumeName && it.media.mediaStoreId == item.mediaStoreId }
        .associateBy { it.categoryId }
    return categories.map { category ->
        val previous = byCategory[category.id]
        val membership = when {
            previous == null -> PhotoCategoryMembership.AVAILABLE
            !previous.matches(item) -> PhotoCategoryMembership.STALE
            previous.kind == CategoryDecisionKind.REJECTED_SUGGESTION -> PhotoCategoryMembership.REJECTED
            else -> PhotoCategoryMembership.MEMBER
        }
        PhotoCategoryChoice(category, membership)
    }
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

/** Resolves a category viewer item from the category's full catalog, not the Gallery UI window. */
object CategoryPresentation {
    fun retainSelection(
        selected: MediaCatalogItem?,
        permission: MediaPermissionSnapshot,
        state: CategoryUiState,
    ): MediaCatalogItem? {
        selected ?: return null
        if (!permission.allows(selected.kind)) return null
        return state.currentItems().firstOrNull { candidate -> candidate.sameRevisionAs(selected) }
    }

    private fun CategoryUiState.currentItems(): Sequence<MediaCatalogItem> = sequence {
        sourceFolders.forEach { yieldAll(it.items) }
        userCategories.forEach { category ->
            yieldAll(category.acceptedItems)
            yieldAll(category.suggestions.map { it.item })
        }
    }

}

internal fun MediaPermissionSnapshot.allows(kind: MediaKind): Boolean = when (kind) {
    MediaKind.IMAGE -> fullImageAccess || selectedVisualAccess
    MediaKind.VIDEO -> fullVideoAccess || selectedVisualAccess
}

internal fun MediaCatalogItem.sameRevisionAs(other: MediaCatalogItem): Boolean =
    volumeName == other.volumeName &&
        mediaStoreId == other.mediaStoreId &&
        contentUri == other.contentUri &&
        kind == other.kind &&
        modifiedEpochSeconds == other.modifiedEpochSeconds &&
        sizeBytes == other.sizeBytes

internal fun CategoryDecision.matches(item: MediaCatalogItem): Boolean =
    media.volumeName == item.volumeName &&
        media.mediaStoreId == item.mediaStoreId &&
        media.contentUri == item.contentUri &&
        media.kind == item.kind &&
        media.modifiedEpochSeconds == item.modifiedEpochSeconds &&
        media.sizeBytes == item.sizeBytes
