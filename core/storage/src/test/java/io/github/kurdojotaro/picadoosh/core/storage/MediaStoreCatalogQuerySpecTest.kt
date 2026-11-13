package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPagePosition
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MediaStoreCatalogQuerySpecTest {
    @Test
    fun `every keyset sort column is explicitly descending`() {
        val order = MediaStoreCatalogQuerySpec.sortOrder(MediaCatalogSort.NEWEST_FIRST)
        assertEquals("date_modified DESC, _id DESC", order)
        assertFalse(order.contains("date_modified, _id DESC"))
    }

    @Test
    fun `after selection matches descending date and id token`() {
        val after = MediaCatalogPagePosition(
            modifiedEpochSeconds = 1_700_000_000,
            mediaStoreId = 607,
        )

        assertEquals(
            "(date_modified < ?) OR (date_modified = ? AND _id < ?)",
            MediaStoreCatalogQuerySpec.afterSelection(MediaCatalogSort.NEWEST_FIRST),
        )
        assertArrayEquals(
            arrayOf("1700000000", "1700000000", "607"),
            MediaStoreCatalogQuerySpec.afterSelectionArgs(after),
        )
    }


    @Test
    fun `ascending order and anchor reverse every keyset comparison`() {
        assertEquals(
            "date_modified ASC, _id ASC",
            MediaStoreCatalogQuerySpec.sortOrder(MediaCatalogSort.OLDEST_FIRST),
        )
        assertEquals(
            "(date_modified > ?) OR (date_modified = ? AND _id > ?)",
            MediaStoreCatalogQuerySpec.afterSelection(MediaCatalogSort.OLDEST_FIRST),
        )
    }
}
