package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalAiGalleryPresentationTest {
    @Test
    fun editedOrClearedQueryCannotDisplayPreviousResultsOrTheirFailure() {
        val completed = LocalAiSearchUiState(
            taskStatus = LocalAiTaskStatus.COMPLETED,
            searchAttempted = true,
            submittedQuery = "deniz",
            resultItems = listOf(result(1)),
        )
        assertEquals(LocalAiGalleryContent.Gallery, content(completed.forQuery("dağ")))
        assertEquals(LocalAiGalleryContent.Gallery, content(completed.forQuery("")))
        assertEquals(completed, completed.forQuery(" deniz "))
        val failed = completed.copy(resultItems = null, failure = LocalAiFailure.RUNTIME_ERROR)
        assertEquals(null, failed.forQuery("ağaç").failure)
    }

    @Test
    fun independentSearchResultOpensOutsideGalleryAndRejectsAnyKnownStaleRevision() {
        val selected = image(614)
        val state = LocalAiSearchUiState(
            taskStatus = LocalAiTaskStatus.COMPLETED,
            searchAttempted = true,
            resultItems = listOf(result(614)),
        )
        val permission = MediaPermissionSnapshot(fullImageAccess = true)
        assertEquals(selected, LocalAiGalleryPresentation.retainSelection(
            selected, permission, state, MediaCatalogResult.Available(emptyList()),
        ))
        assertEquals(selected, LocalAiGalleryPresentation.retainSelection(
            selected, permission, state, null,
        ))
        assertEquals(null, LocalAiGalleryPresentation.retainSelection(
            selected, permission, state, MediaCatalogResult.Available(listOf(image(614, revision = 2))),
        ))
        assertEquals(null, LocalAiGalleryPresentation.retainSelection(
            selected, MediaPermissionSnapshot(fullVideoAccess = true), state, null,
        ))
    }

    @Test
    fun independentSearchResultsSurviveGalleryWindowsSortAndEmptyVideoFilter() {
        val all = (1L..614L).map { image(it) }
        val state = LocalAiSearchUiState(
            taskStatus = LocalAiTaskStatus.COMPLETED,
            searchAttempted = true,
            resultItems = listOf(result(614), result(613), result(612)),
        )
        for (window in listOf(all.take(200), all.reversed().take(200), all.drop(200).take(200), emptyList())) {
            assertEquals(
                LocalAiGalleryContent.Results(listOf(image(614), image(613), image(612))),
                LocalAiGalleryPresentation.content(state, true, false,
                    MediaCatalogResult.Available(window), true),
            )
        }
    }

    @Test
    fun showsSearchingInsteadOfTheUnderlyingGalleryDuringInference() {
        assertEquals(
            LocalAiGalleryContent.Searching,
            content(
                state = LocalAiSearchUiState(
                    taskStatus = LocalAiTaskStatus.SEARCHING,
                    searchAttempted = true,
                ),
            ),
        )
    }

    @Test
    fun cancellingSearchRemainsWorkingUntilTheNativeCallReturns() {
        assertEquals(
            LocalAiGalleryContent.Searching,
            content(
                state = LocalAiSearchUiState(
                    taskStatus = LocalAiTaskStatus.CANCELLING,
                    searchAttempted = true,
                ),
            ),
        )
    }

    @Test
    fun keepsFailuresDistinctFromAnEmptyResultSet() {
        val failed = content(
            state = LocalAiSearchUiState(
                taskStatus = LocalAiTaskStatus.FAILED,
                searchAttempted = true,
                failure = LocalAiFailure.RUNTIME_ERROR,
            ),
        )
        val empty = content(
            state = LocalAiSearchUiState(
                taskStatus = LocalAiTaskStatus.COMPLETED,
                searchAttempted = true,
                resultItems = emptyList(),
            ),
        )

        assertEquals(LocalAiGalleryContent.Failed(LocalAiFailure.RUNTIME_ERROR), failed)
        assertEquals(LocalAiGalleryContent.NoResults, empty)
    }

    @Test
    fun revocationAndCatalogFailuresNeverRenderPreviouslyRankedItems() {
        val state = LocalAiSearchUiState(
            taskStatus = LocalAiTaskStatus.COMPLETED,
            searchAttempted = true,
            resultItems = listOf(result(1)),
        )

        assertEquals(
            LocalAiGalleryContent.PermissionRequired,
            LocalAiGalleryPresentation.content(
                state,
                permissionGranted = false,
                catalogLoading = false,
                catalogResult = MediaCatalogResult.Available(listOf(image(1))),
                expanded = false,
            ),
        )
        assertEquals(
            LocalAiGalleryContent.CatalogState(MediaCatalogResult.QueryFailed),
            LocalAiGalleryPresentation.content(
                state,
                permissionGranted = true,
                catalogLoading = false,
                catalogResult = MediaCatalogResult.QueryFailed,
                expanded = false,
            ),
        )
        assertEquals(
            LocalAiGalleryContent.CatalogLoading,
            LocalAiGalleryPresentation.content(
                state,
                permissionGranted = true,
                catalogLoading = true,
                catalogResult = MediaCatalogResult.Available(listOf(image(1))),
                expanded = false,
            ),
        )
    }

    @Test
    fun staleUriOrRevisionBecomesAnExplicitNoResultsState() {
        val state = LocalAiSearchUiState(
            taskStatus = LocalAiTaskStatus.COMPLETED,
            searchAttempted = true,
            resultItems = listOf(result(1, revision = 1)),
        )

        val resolved = LocalAiGalleryPresentation.content(
            state = state,
            permissionGranted = true,
            catalogLoading = false,
            catalogResult = MediaCatalogResult.Available(listOf(image(1, revision = 2))),
            expanded = false,
        )

        assertEquals(LocalAiGalleryContent.NoResults, resolved)
    }

    @Test
    fun usesCurrentCatalogIdentityAndKeepsRankedTopResultVisible() {
        val ranked = listOf(result(2, score = 0.9f), result(1, score = 0.7f))
        val current = listOf(image(1), image(2))

        val resolved = LocalAiGalleryPresentation.content(
            state = LocalAiSearchUiState(
                taskStatus = LocalAiTaskStatus.COMPLETED,
                searchAttempted = true,
                resultItems = ranked,
            ),
            permissionGranted = true,
            catalogLoading = false,
            catalogResult = MediaCatalogResult.Available(current),
            expanded = false,
        )

        assertEquals(LocalAiGalleryContent.Results(listOf(image(2))), resolved)
    }

    @Test
    fun galleryRemainsUsableWhenNoSearchHasBeenSubmitted() {
        assertEquals(LocalAiGalleryContent.Gallery, content(LocalAiSearchUiState()))
    }

    private fun content(state: LocalAiSearchUiState) = LocalAiGalleryPresentation.content(
        state = state,
        permissionGranted = true,
        catalogLoading = false,
        catalogResult = MediaCatalogResult.Available(listOf(image(1))),
        expanded = false,
    )

    private fun image(id: Long, revision: Long = 1) = MediaCatalogItem(
        mediaStoreId = id,
        volumeName = "external_primary",
        contentUri = "content://media/external_primary/images/media/$id",
        kind = MediaKind.IMAGE,
        displayName = "image-$id.jpg",
        mimeType = "image/jpeg",
        sizeBytes = 200 + id,
        modifiedEpochSeconds = revision,
    )

    private fun result(
        id: Long,
        revision: Long = 1,
        score: Float = 0.9f,
    ) = LocalAiSearchResult(image(id, revision), score)
}
