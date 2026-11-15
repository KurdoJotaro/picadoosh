package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryPresentationTest {
    @Test
    fun `category image remains selectable while gallery video filter is empty`() {
        val image = item(611)
        val categoryState = stateWith(image)
        val permission = MediaPermissionSnapshot(fullImageAccess = true)

        assertNull(
            GalleryPresentation.retainSelection(
                image,
                permission,
                MediaCatalogResult.Available(emptyList()),
            ),
        )
        assertEquals(
            image,
            CategoryPresentation.retainSelection(image, permission, categoryState),
        )
    }

    @Test
    fun `category viewer resolves an exact item outside the first gallery page`() {
        val firstPage = (1L..200L).map(::item)
        val outsideWindow = item(614)
        val permission = MediaPermissionSnapshot(fullImageAccess = true)

        assertNull(
            GalleryPresentation.retainSelection(
                outsideWindow,
                permission,
                MediaCatalogResult.Available(firstPage),
            ),
        )
        assertEquals(
            outsideWindow,
            CategoryPresentation.retainSelection(
                outsideWindow,
                permission,
                stateWith(outsideWindow),
            ),
        )
    }

    @Test
    fun `category viewer fails closed for stale identity or revoked image access`() {
        val selected = item(614)
        val revised = selected.copy(modifiedEpochSeconds = selected.modifiedEpochSeconds + 1)

        assertNull(
            CategoryPresentation.retainSelection(
                selected,
                MediaPermissionSnapshot(fullImageAccess = true),
                stateWith(revised),
            ),
        )
        assertNull(
            CategoryPresentation.retainSelection(
                selected,
                MediaPermissionSnapshot(),
                stateWith(selected),
            ),
        )
    }

    private fun stateWith(item: MediaCatalogItem) = CategoryUiState(
        catalogLoaded = true,
        catalogComplete = true,
        sourceFolders = listOf(
            SourceFolderCategory("source", "Kaynak", listOf(item)),
        ),
    )

    private fun item(id: Long) = MediaCatalogItem(
        mediaStoreId = id,
        volumeName = "external_primary",
        contentUri = "content://media/external_primary/images/media/$id",
        kind = MediaKind.IMAGE,
        displayName = "image-$id.jpg",
        mimeType = "image/jpeg",
        sizeBytes = 128,
        modifiedEpochSeconds = id,
        relativePath = "Pictures/",
    )
}
