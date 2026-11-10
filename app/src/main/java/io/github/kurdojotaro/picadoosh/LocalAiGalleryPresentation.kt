package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult

internal sealed interface LocalAiGalleryContent {
    data object Gallery : LocalAiGalleryContent
    data object Searching : LocalAiGalleryContent
    data object Cancelled : LocalAiGalleryContent
    data object PermissionRequired : LocalAiGalleryContent
    data object CatalogLoading : LocalAiGalleryContent
    data object NoResults : LocalAiGalleryContent
    data class Failed(val failure: LocalAiFailure) : LocalAiGalleryContent
    data class CatalogState(val result: MediaCatalogResult?) : LocalAiGalleryContent
    data class Results(val items: List<MediaCatalogItem>) : LocalAiGalleryContent
}

internal object LocalAiGalleryPresentation {
    fun content(
        state: LocalAiSearchUiState,
        permissionGranted: Boolean,
        catalogLoading: Boolean,
        catalogResult: MediaCatalogResult?,
        expanded: Boolean,
    ): LocalAiGalleryContent {
        if (!state.searchAttempted) return LocalAiGalleryContent.Gallery
        if (state.taskStatus == LocalAiTaskStatus.SEARCHING ||
            state.taskStatus == LocalAiTaskStatus.CANCELLING
        ) {
            return LocalAiGalleryContent.Searching
        }
        if (state.taskStatus == LocalAiTaskStatus.CANCELLED) {
            return LocalAiGalleryContent.Cancelled
        }
        state.failure?.let { failure -> return LocalAiGalleryContent.Failed(failure) }
        if (!permissionGranted) return LocalAiGalleryContent.PermissionRequired
        if (catalogLoading) return LocalAiGalleryContent.CatalogLoading
        val available = catalogResult as? MediaCatalogResult.Available
            ?: return LocalAiGalleryContent.CatalogState(catalogResult)
        val current = LocalAiSearchPresentation.retainCurrentImages(
            rankedImages = state.resultItems.orEmpty(),
            currentCatalog = available.items,
        )
        if (current.isEmpty()) return LocalAiGalleryContent.NoResults
        return LocalAiGalleryContent.Results(
            LocalAiSearchPresentation.displayRankedImages(current, expanded).map { it.item },
        )
    }
}
