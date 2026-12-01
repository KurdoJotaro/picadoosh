package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot

enum class GalleryDateFilter(val days: Int?) {
    ANY(null),
    LAST_7_DAYS(7),
    LAST_30_DAYS(30),
    LAST_365_DAYS(365),
}

data class GalleryFilterCriteria(
    val mediaFilter: MediaCatalogFilter = MediaCatalogFilter.ALL,
    val sourceKeys: Set<String> = emptySet(),
    val dateFilter: GalleryDateFilter = GalleryDateFilter.ANY,
    val categoryIds: Set<String> = emptySet(),
) {
    val hasCombinedCriteria: Boolean
        get() = sourceKeys.isNotEmpty() || dateFilter != GalleryDateFilter.ANY || categoryIds.isNotEmpty()

    val isActive: Boolean
        get() = mediaFilter != MediaCatalogFilter.ALL || hasCombinedCriteria
}

data class SavedGalleryFilter(
    val id: String,
    val name: String,
    val criteria: GalleryFilterCriteria,
) {
    init {
        require(id.isNotBlank())
        require(name == name.trim() && name.length in 1..60)
    }
}

data class SourceFolderOption(
    val key: String,
    val displayName: String,
    val mediaCount: Int,
    val imageCount: Int,
)

data class AiScanScope(val excludedSourceKeys: Set<String> = emptySet()) {
    fun includes(item: MediaCatalogItem): Boolean =
        item.kind == MediaKind.IMAGE && item.sourceFolderKey() !in excludedSourceKeys
}

data class GalleryFilterUiState(
    val criteria: GalleryFilterCriteria = GalleryFilterCriteria(),
    val savedFilters: List<SavedGalleryFilter> = emptyList(),
    val sources: List<SourceFolderOption> = emptyList(),
    val categories: List<Pair<String, String>> = emptyList(),
    val loading: Boolean = false,
    val matchingCount: Int? = null,
    val unavailableSourceCount: Int = 0,
    val failure: ProductFilterFailure? = null,
)

data class AiScanScopeUiState(
    val scope: AiScanScope = AiScanScope(),
    val sources: List<SourceFolderOption> = emptyList(),
    val candidateCount: Int? = null,
    val unavailableExcludedSourceCount: Int = 0,
)

enum class ProductFilterFailure { PERMISSION_CHANGED, CATALOG_CHANGED, QUERY_FAILED, CAPACITY_EXCEEDED }

internal object ProductFilterEngine {
    fun filter(
        items: List<MediaCatalogItem>,
        criteria: GalleryFilterCriteria,
        categorySnapshot: UserCategorySnapshot,
        nowEpochSeconds: Long,
    ): List<MediaCatalogItem> {
        val acceptedMedia = categorySnapshot.decisions.asSequence()
            .filter { decision ->
                decision.categoryId.value in criteria.categoryIds &&
                    (decision.kind == CategoryDecisionKind.POSITIVE_EXAMPLE ||
                        decision.kind == CategoryDecisionKind.ACCEPTED_LABEL)
            }
            .mapTo(hashSetOf()) { decision ->
                val media = decision.media
                FilterMediaIdentity(
                    media.volumeName,
                    media.mediaStoreId,
                    media.contentUri,
                    media.kind,
                    media.modifiedEpochSeconds,
                    media.sizeBytes,
                )
            }
        val minimumDate = criteria.dateFilter.days?.let { days ->
            nowEpochSeconds - days * 86_400L
        }
        return items.filter { item ->
            val kindMatches = when (criteria.mediaFilter) {
                MediaCatalogFilter.ALL -> true
                MediaCatalogFilter.IMAGES -> item.kind == MediaKind.IMAGE
                MediaCatalogFilter.VIDEOS -> item.kind == MediaKind.VIDEO
            }
            kindMatches &&
                (criteria.sourceKeys.isEmpty() || item.sourceFolderKey() in criteria.sourceKeys) &&
                (minimumDate == null || item.modifiedEpochSeconds >= minimumDate) &&
                (criteria.categoryIds.isEmpty() || FilterMediaIdentity(
                    item.volumeName,
                    item.mediaStoreId,
                    item.contentUri,
                    item.kind,
                    item.modifiedEpochSeconds,
                    item.sizeBytes,
                ) in acceptedMedia)
        }
    }

    fun sourceOptions(items: List<MediaCatalogItem>): List<SourceFolderOption> = items
        .groupBy(MediaCatalogItem::sourceFolderKey)
        .map { (key, grouped) ->
            SourceFolderOption(
                key = key,
                displayName = grouped.first().sourceFolderDisplayName(),
                mediaCount = grouped.size,
                imageCount = grouped.count { it.kind == MediaKind.IMAGE },
            )
        }
        .sortedWith(compareByDescending<SourceFolderOption> { it.mediaCount }.thenBy { it.displayName })
}

private data class FilterMediaIdentity(
    val volumeName: String,
    val mediaStoreId: Long,
    val contentUri: String,
    val kind: MediaKind,
    val modifiedEpochSeconds: Long,
    val sizeBytes: Long,
)

internal fun MediaCatalogItem.sourceFolderKey(): String {
    val normalized = relativePath?.trim()?.trim('/').orEmpty()
    return "${volumeName.length}:$volumeName$normalized"
}

internal fun MediaCatalogItem.sourceFolderDisplayName(): String =
    relativePath?.trim()?.trim('/')?.takeIf(String::isNotEmpty) ?: "Klasör bilgisi yok"
