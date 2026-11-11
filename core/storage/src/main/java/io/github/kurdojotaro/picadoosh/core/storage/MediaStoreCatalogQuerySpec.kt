package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPagePosition

/** Fixed, user-input-free keyset query clauses for the read-only media catalog. */
internal object MediaStoreCatalogQuerySpec {
    // QUERY_ARG_SORT_DIRECTION is appended only once by MediaProvider. With multiple
    // columns that produces `date_modified, _id DESC`, leaving date_modified ASC.
    // Each keyset column therefore carries its own explicit direction here.
    const val SORT_ORDER = "date_modified DESC, _id DESC"

    const val AFTER_SELECTION =
        "(date_modified < ?) OR (date_modified = ? AND _id < ?)"

    fun afterSelectionArgs(after: MediaCatalogPagePosition): Array<String> = arrayOf(
        after.modifiedEpochSeconds.toString(),
        after.modifiedEpochSeconds.toString(),
        after.mediaStoreId.toString(),
    )
}
