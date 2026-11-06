package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import java.io.FileNotFoundException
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
        assertTrue(result.isTruncated)
        assertEquals(1, result.windowLimit)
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
    fun `video-only access never queries images`() {
        val source = FakeSource()
        ReadOnlyMediaCatalogService(source).readVisibleMedia(
            permission = MediaPermissionSnapshot(fullVideoAccess = true),
            limit = 100,
        )

        assertEquals(listOf(MediaKind.VIDEO), source.queriedKinds)
    }

    @Test
    fun `mixed full-image and selected access queries both types`() {
        val source = FakeSource()
        ReadOnlyMediaCatalogService(source).readVisibleMedia(
            permission = MediaPermissionSnapshot(
                fullImageAccess = true,
                selectedVisualAccess = true,
            ),
            limit = 100,
        )

        assertEquals(listOf(MediaKind.IMAGE, MediaKind.VIDEO), source.queriedKinds)
    }

    @Test
    fun `empty visible collection is a successful empty result`() {
        val result = ReadOnlyMediaCatalogService(FakeSource()).readVisibleMedia(
            permission = MediaPermissionSnapshot(fullVideoAccess = true),
            limit = 100,
        )

        result as MediaCatalogResult.Available
        assertEquals(emptyList<MediaCatalogItem>(), result.items)
        assertEquals(false, result.isTruncated)
        assertEquals(100, result.windowLimit)
    }

    @Test
    fun `an exact bounded window is not claimed to be truncated without a probe row`() {
        val result = ReadOnlyMediaCatalogService(
            FakeSource(
                items = mapOf(
                    MediaKind.IMAGE to listOf(item(1, MediaKind.IMAGE, modified = 10)),
                ),
            ),
        ).readVisibleMedia(
            permission = MediaPermissionSnapshot(fullImageAccess = true),
            limit = 1,
        ) as MediaCatalogResult.Available

        assertEquals(listOf(1L), result.items.map(MediaCatalogItem::mediaStoreId))
        assertEquals(false, result.isTruncated)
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
    fun `non-security query failure is not reported as an empty collection`() {
        val result = ReadOnlyMediaCatalogService(
            FakeSource(queryFailure = IllegalStateException("synthetic query failure")),
        ).readVisibleMedia(
            permission = MediaPermissionSnapshot(fullImageAccess = true),
            limit = 100,
        )

        assertEquals(MediaCatalogResult.QueryFailed, result)
    }

    @Test
    fun `null descriptor represented by unavailable uri is not reported as deleted`() {
        val service = ReadOnlyMediaCatalogService(FakeSource(readable = false))

        assertEquals(
            MediaUriReadability.ACCESS_REVOKED_OR_MISSING,
            service.checkReadability(item(7, MediaKind.IMAGE, modified = 30)),
        )
    }

    @Test
    fun `missing uri file not found is access loss rather than an escaped exception`() {
        val service = ReadOnlyMediaCatalogService(
            FakeSource(readFailure = FileNotFoundException("synthetic missing uri")),
        )

        assertEquals(
            MediaUriReadability.ACCESS_REVOKED_OR_MISSING,
            service.checkReadability(item(8, MediaKind.IMAGE, modified = 40)),
        )
    }

    @Test
    fun `revoked permission while opening a cached uri is access loss`() {
        val service = ReadOnlyMediaCatalogService(
            FakeSource(readFailure = SecurityException("synthetic revoked uri")),
        )

        assertEquals(
            MediaUriReadability.ACCESS_REVOKED_OR_MISSING,
            service.checkReadability(item(9, MediaKind.VIDEO, modified = 50)),
        )
    }

    @Test(expected = IllegalStateException::class)
    fun `unexpected readability failure is not silently classified as access loss`() {
        ReadOnlyMediaCatalogService(
            FakeSource(readFailure = IllegalStateException("synthetic programming failure")),
        ).checkReadability(item(10, MediaKind.IMAGE, modified = 60))
    }

    private class FakeSource(
        private val items: Map<MediaKind, List<MediaCatalogItem>> = emptyMap(),
        private val queryFailure: RuntimeException? = null,
        private val readable: Boolean = true,
        private val readFailure: Exception? = null,
    ) : MediaStoreQuerySource {
        val queriedKinds = mutableListOf<MediaKind>()

        override fun query(kind: MediaKind, limit: Int): List<MediaCatalogItem> {
            queriedKinds += kind
            queryFailure?.let { throw it }
            return items[kind].orEmpty()
        }

        override fun canOpen(contentUri: String): Boolean {
            readFailure?.let { throw it }
            return readable
        }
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
