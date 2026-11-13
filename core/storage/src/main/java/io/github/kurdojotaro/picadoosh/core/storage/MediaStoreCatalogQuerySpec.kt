package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPagePosition
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort

/** Fixed, user-input-free keyset query clauses for the read-only media catalog. */
internal object MediaStoreCatalogQuerySpec {
    // QUERY_ARG_SORT_DIRECTION is appended only once by MediaProvider. With multiple
    // columns that produces `date_modified, _id DESC`, leaving date_modified ASC.
    // Each keyset column therefore carries its own explicit direction here.
    fun sortOrder(sort: MediaCatalogSort): String = when (sort) {
        MediaCatalogSort.NEWEST_FIRST -> "date_modified DESC, _id DESC"
        MediaCatalogSort.OLDEST_FIRST -> "date_modified ASC, _id ASC"
    }

    fun afterSelection(sort: MediaCatalogSort): String = when (sort) {
        MediaCatalogSort.NEWEST_FIRST ->
            "(date_modified < ?) OR (date_modified = ? AND _id < ?)"
        MediaCatalogSort.OLDEST_FIRST ->
            "(date_modified > ?) OR (date_modified = ? AND _id > ?)"
    }

    fun afterSelectionArgs(after: MediaCatalogPagePosition): Array<String> = arrayOf(
        after.modifiedEpochSeconds.toString(),
        after.modifiedEpochSeconds.toString(),
        after.mediaStoreId.toString(),
    )
}
