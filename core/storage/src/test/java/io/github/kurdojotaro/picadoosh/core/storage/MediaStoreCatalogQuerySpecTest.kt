package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPagePosition
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MediaStoreCatalogQuerySpecTest {
    @Test
    fun `every keyset sort column is explicitly descending`() {
        assertEquals("date_modified DESC, _id DESC", MediaStoreCatalogQuerySpec.SORT_ORDER)
        assertFalse(MediaStoreCatalogQuerySpec.SORT_ORDER.contains("date_modified, _id DESC"))
    }

    @Test
    fun `after selection matches descending date and id token`() {
        val after = MediaCatalogPagePosition(
            modifiedEpochSeconds = 1_700_000_000,
            mediaStoreId = 607,
        )

        assertEquals(
            "(date_modified < ?) OR (date_modified = ? AND _id < ?)",
            MediaStoreCatalogQuerySpec.AFTER_SELECTION,
        )
        assertArrayEquals(
            arrayOf("1700000000", "1700000000", "607"),
            MediaStoreCatalogQuerySpec.afterSelectionArgs(after),
        )
    }
}
