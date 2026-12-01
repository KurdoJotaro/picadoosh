package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogVolumeRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductFiltersTest {
    @Test
    fun `combined criteria use AND across dimensions and OR within a dimension`() {
        val cat = UserCategoryId("cat")
        val selected = image(1, "Pictures/Cats/", 999_000)
        val otherFolder = image(2, "Pictures/Dogs/", 999_500)
        val tooOld = image(3, "Pictures/Cats/", 1)
        val snapshot = snapshot(cat, selected)
        val criteria = GalleryFilterCriteria(
            mediaFilter = MediaCatalogFilter.IMAGES,
            sourceKeys = setOf(selected.sourceFolderKey(), otherFolder.sourceFolderKey()),
            dateFilter = GalleryDateFilter.LAST_7_DAYS,
            categoryIds = setOf(cat.value),
        )

        assertEquals(
            listOf(selected),
            ProductFilterEngine.filter(listOf(selected, otherFolder, tooOld), criteria, snapshot, 1_000_000),
        )
    }

    @Test
    fun `stale category identity does not bind to reused MediaStore id`() {
        val cat = UserCategoryId("cat")
        val original = image(7, "Pictures/Cats/", 100)
        val changed = original.copy(modifiedEpochSeconds = 101, sizeBytes = 999)
        val criteria = GalleryFilterCriteria(categoryIds = setOf(cat.value))

        assertTrue(ProductFilterEngine.filter(listOf(changed), criteria, snapshot(cat, original), 1_000).isEmpty())
    }

    @Test
    fun `scan scope excludes only selected folders and never videos`() {
        val included = image(1, "Pictures/Keep/", 10)
        val excluded = image(2, "Pictures/Skip/", 10)
        val video = excluded.copy(mediaStoreId = 3, kind = MediaKind.VIDEO)
        val scope = AiScanScope(setOf(excluded.sourceFolderKey()))

        assertTrue(scope.includes(included))
        assertFalse(scope.includes(excluded))
        assertFalse(scope.includes(video))
    }

    @Test
    fun `saved filter codec round trips unicode names and selections`() {
        val filter = SavedGalleryFilter(
            id = "id-1",
            name = "Kediler • Son ay",
            criteria = GalleryFilterCriteria(
                mediaFilter = MediaCatalogFilter.IMAGES,
                sourceKeys = setOf("x|y", "Türkçe/Klasör"),
                dateFilter = GalleryDateFilter.LAST_30_DAYS,
                categoryIds = setOf("kategori-1"),
            ),
        )

        assertEquals(filter, ProductPreferenceCodec.decodeSaved(ProductPreferenceCodec.encodeSaved(filter)))
    }

    @Test
    fun `filtered snapshot keeps bounded pages and global positions`() {
        val items = (1L..601L).map { image(it, "Pictures/Test/", it) }
        val snapshot = FilteredCatalogSnapshot(
            items = items,
            revisions = listOf(MediaCatalogVolumeRevision("external_primary", "v", 1)),
            sort = MediaCatalogSort.OLDEST_FIRST,
            filter = MediaCatalogFilter.IMAGES,
        )

        assertEquals(200, snapshot.asResult(200).items.size)
        assertEquals(400, snapshot.next(200).asResult(200).items.size)
        val end = snapshot.end(200).asResult(200)
        assertEquals(401, end.loadedStartIndex)
        assertEquals(601, end.totalCount)
        assertEquals(200, end.items.size)
    }

    private fun snapshot(categoryId: UserCategoryId, item: MediaCatalogItem): UserCategorySnapshot {
        val category = UserCategory(categoryId, "Kediler", createdAtEpochMillis = 1)
        return UserCategorySnapshot(
            listOf(category),
            listOf(
                CategoryDecision(
                    categoryId,
                    CategoryMediaIdentity(
                        item.volumeName,
                        item.mediaStoreId,
                        item.contentUri,
                        item.kind,
                        item.modifiedEpochSeconds,
                        item.sizeBytes,
                    ),
                    CategoryDecisionKind.ACCEPTED_LABEL,
                    evidenceVectorSpaceId = null,
                    createdAtEpochMillis = 1,
                ),
            ),
        )
    }

    private fun image(id: Long, path: String, modified: Long) = MediaCatalogItem(
        mediaStoreId = id,
        volumeName = "external_primary",
        contentUri = "content://media/external_primary/images/media/$id",
        kind = MediaKind.IMAGE,
        displayName = "$id.jpg",
        mimeType = "image/jpeg",
        sizeBytes = 100,
        modifiedEpochSeconds = modified,
        relativePath = path,
    )
}
