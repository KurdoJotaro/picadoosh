package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadOnlyMediaCatalogServiceTest {
    @Test
    fun `denied access does not query media store`() {
        val source = FakeSource()
        val result = ReadOnlyMediaCatalogService(source).readVisibleMedia(
            permission = MediaPermissionSnapshot(),
            limit = 100,
        )

        assertEquals(MediaCatalogResult.PermissionRequired, result)
        assertTrue(source.queriedKinds.isEmpty())
    }

    @Test
    fun `selected access queries both types and returns bounded newest synthetic items`() {
        val source = FakeSource(
            items = mapOf(
                MediaKind.IMAGE to listOf(item(1, MediaKind.IMAGE, modified = 10)),
                MediaKind.VIDEO to listOf(item(2, MediaKind.VIDEO, modified = 20)),
            ),
        )
        val result = ReadOnlyMediaCatalogService(source).readVisibleMedia(
            permission = MediaPermissionSnapshot(selectedVisualAccess = true),
            limit = 1,
        )

        assertEquals(listOf(MediaKind.IMAGE, MediaKind.VIDEO), source.queriedKinds)
        assertEquals(
            listOf(2L),
            (result as MediaCatalogResult.Available).items.map { it.mediaStoreId },
        )
    }

    @Test
    fun `image-only access never queries videos`() {
        val source = FakeSource()
        ReadOnlyMediaCatalogService(source).readVisibleMedia(
            permission = MediaPermissionSnapshot(fullImageAccess = true),
            limit = 100,
        )

        assertEquals(listOf(MediaKind.IMAGE), source.queriedKinds)
    }

    @Test
    fun `empty visible collection is a successful empty result`() {
        val result = ReadOnlyMediaCatalogService(FakeSource()).readVisibleMedia(
            permission = MediaPermissionSnapshot(fullVideoAccess = true),
            limit = 100,
        )

        assertEquals(emptyList<MediaCatalogItem>(), (result as MediaCatalogResult.Available).items)
    }

    @Test
    fun `permission loss during query is explicit`() {
        val result = ReadOnlyMediaCatalogService(
            FakeSource(queryFailure = SecurityException("synthetic revoked access")),
        ).readVisibleMedia(
            permission = MediaPermissionSnapshot(selectedVisualAccess = true),
            limit = 100,
        )

        assertEquals(MediaCatalogResult.AccessRevokedOrMissing, result)
    }

    @Test
    fun `stale or inaccessible uri is not reported as deleted`() {
        val service = ReadOnlyMediaCatalogService(FakeSource(readable = false))

        assertEquals(
            MediaUriReadability.ACCESS_REVOKED_OR_MISSING,
            service.checkReadability(item(7, MediaKind.IMAGE, modified = 30)),
        )
    }

    private class FakeSource(
        private val items: Map<MediaKind, List<MediaCatalogItem>> = emptyMap(),
        private val queryFailure: RuntimeException? = null,
        private val readable: Boolean = true,
    ) : MediaStoreQuerySource {
        val queriedKinds = mutableListOf<MediaKind>()

        override fun query(kind: MediaKind, limit: Int): List<MediaCatalogItem> {
            queriedKinds += kind
            queryFailure?.let { throw it }
            return items[kind].orEmpty()
        }

        override fun canOpen(contentUri: String): Boolean = readable
    }

    companion object {
        private fun item(id: Long, kind: MediaKind, modified: Long) = MediaCatalogItem(
            mediaStoreId = id,
            volumeName = "external_primary",
            contentUri = "content://synthetic/$id",
            kind = kind,
            displayName = "synthetic-$id",
            mimeType = if (kind == MediaKind.IMAGE) "image/png" else "video/mp4",
            sizeBytes = 128,
            modifiedEpochSeconds = modified,
        )
    }
}
