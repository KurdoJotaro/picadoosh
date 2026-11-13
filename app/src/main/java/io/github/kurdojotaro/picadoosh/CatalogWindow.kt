package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort

/** A small bidirectional metadata window. Bitmap loading remains lazy in Compose. */
internal class CatalogWindow private constructor(
    private val pages: List<Page>,
    val sort: MediaCatalogSort,
    val filter: MediaCatalogFilter,
    private val maxPages: Int,
) {
    val previousPageToken: MediaCatalogPageToken?
        get() = pages.firstOrNull()?.previousPageToken

    val nextPageToken: MediaCatalogPageToken?
        get() = pages.lastOrNull()?.nextPageToken

    val items: List<MediaCatalogItem>
        get() = pages.asSequence()
            .flatMap { it.items.asSequence() }
            .distinctBy(MediaCatalogItem::stableCatalogKey)
            .toList()

    fun append(
        requestedWith: MediaCatalogPageToken,
        result: MediaCatalogResult.Available,
    ): CatalogWindow {
        require(requestedWith.sort == sort && requestedWith.filter == filter)
        val reverseToken = requireNotNull(result.previousPageToken) {
            "A non-initial catalog page must include its reverse cursor"
        }
        val page = Page(
            items = result.items,
            previousPageToken = reverseToken,
            nextPageToken = result.nextPageToken,
        )
        return CatalogWindow((pages + page).takeLast(maxPages), sort, filter, maxPages)
    }

    fun prepend(
        requestedWith: MediaCatalogPageToken,
        result: MediaCatalogResult.Available,
    ): CatalogWindow {
        require(requestedWith.sort == sort.opposite() && requestedWith.filter == filter)
        val forwardToken = requireNotNull(result.previousPageToken) {
            "A reverse catalog page must include its forward cursor"
        }
        val page = Page(
            items = result.items.asReversed(),
            previousPageToken = result.nextPageToken,
            nextPageToken = forwardToken,
        )
        return CatalogWindow((listOf(page) + pages).take(maxPages), sort, filter, maxPages)
    }

    fun asResult(pageSize: Int): MediaCatalogResult.Available = MediaCatalogResult.Available(
        items = items,
        nextPageToken = nextPageToken,
        previousPageToken = previousPageToken,
        windowLimit = pageSize,
    )

    private data class Page(
        val items: List<MediaCatalogItem>,
        val previousPageToken: MediaCatalogPageToken?,
        val nextPageToken: MediaCatalogPageToken?,
    )

    companion object {
        fun fromStart(
            result: MediaCatalogResult.Available,
            sort: MediaCatalogSort,
            filter: MediaCatalogFilter,
            maxPages: Int = DEFAULT_MAX_PAGES,
        ): CatalogWindow = CatalogWindow(
            pages = listOf(
                Page(
                    items = result.items,
                    previousPageToken = null,
                    nextPageToken = result.nextPageToken,
                ),
            ),
            sort = sort,
            filter = filter,
            maxPages = maxPages,
        )

        fun fromEnd(
            oppositeResult: MediaCatalogResult.Available,
            sort: MediaCatalogSort,
            filter: MediaCatalogFilter,
            maxPages: Int = DEFAULT_MAX_PAGES,
        ): CatalogWindow = CatalogWindow(
            pages = listOf(
                Page(
                    items = oppositeResult.items.asReversed(),
                    previousPageToken = oppositeResult.nextPageToken,
                    nextPageToken = null,
                ),
            ),
            sort = sort,
            filter = filter,
            maxPages = maxPages,
        )

        const val DEFAULT_MAX_PAGES = 3
    }
}

private fun MediaCatalogItem.stableCatalogKey(): String =
    "$volumeName|$kind|$mediaStoreId|$contentUri"
