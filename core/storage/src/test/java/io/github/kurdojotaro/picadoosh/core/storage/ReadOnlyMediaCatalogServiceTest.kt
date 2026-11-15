package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogCountResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPagePosition
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogStreamKey
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogVolumeRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import java.io.FileNotFoundException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadOnlyMediaCatalogServiceTest {
    @Test
    fun `count reports the stable filtered total across volumes without loading metadata`() {
        val secondary = revision("secondary")
        val source = FakeSource(
            items = mapOf(
                MediaKind.IMAGE to listOf(
                    item(1, MediaKind.IMAGE, 1),
                    item(2, MediaKind.IMAGE, 2),
                    item(3, MediaKind.IMAGE, 3).copy(
                        volumeName = secondary.volumeName,
                        contentUri = "content://synthetic/secondary/3",
                    ),
                ),
                MediaKind.VIDEO to listOf(item(4, MediaKind.VIDEO, 4)),
            ),
            revisions = listOf(revision(), secondary),
        )
        val service = ReadOnlyMediaCatalogService(source)
        val permission = MediaPermissionSnapshot(fullImageAccess = true, fullVideoAccess = true)

        assertEquals(
            MediaCatalogCountResult.Available(3, listOf(revision(), secondary)),
            service.countVisibleMedia(permission, MediaCatalogFilter.IMAGES),
        )
        assertEquals(
            MediaCatalogCountResult.Available(4, listOf(revision(), secondary)),
            service.countVisibleMedia(permission, MediaCatalogFilter.ALL),
        )
        assertTrue(source.queriedKinds.isEmpty())
    }

    @Test
    fun `count fails closed when permission or catalog revision changes`() {
        val deniedSource = FakeSource()
        assertEquals(
            MediaCatalogCountResult.PermissionRequired,
            ReadOnlyMediaCatalogService(deniedSource).countVisibleMedia(
                MediaPermissionSnapshot(),
                MediaCatalogFilter.ALL,
            ),
        )
        assertTrue(deniedSource.countedKinds.isEmpty())

        val changingSource = FakeSource(
            items = mapOf(MediaKind.IMAGE to listOf(item(1, MediaKind.IMAGE, 1))),
            revisionChangesAfterQuery = true,
        )
        assertEquals(
            MediaCatalogCountResult.RefreshRequired,
            ReadOnlyMediaCatalogService(changingSource).countVisibleMedia(
                MediaPermissionSnapshot(fullImageAccess = true),
                MediaCatalogFilter.IMAGES,
            ),
        )
    }

    @Test
    fun `six hundred seven records page globally in exact reverse directions`() {
        val items = (1L..607L).map { id -> item(id, MediaKind.IMAGE, modified = id / 3) }
        val service = ReadOnlyMediaCatalogService(FakeSource(mapOf(MediaKind.IMAGE to items)))

        fun all(sort: MediaCatalogSort): List<Long> {
            val found = mutableListOf<Long>()
            var token: MediaCatalogPageToken? = null
            do {
                val page = service.readVisibleMedia(
                    permission = MediaPermissionSnapshot(fullImageAccess = true),
                    limit = 200,
                    after = token,
                    sort = sort,
                    filter = MediaCatalogFilter.IMAGES,
                ) as MediaCatalogResult.Available
                found += page.items.map { it.mediaStoreId }
                token = page.nextPageToken
            } while (token != null)
            return found
        }

        val ascending = all(MediaCatalogSort.OLDEST_FIRST)
        val descending = all(MediaCatalogSort.NEWEST_FIRST)

        assertEquals(607, ascending.size)
        assertEquals(607, ascending.distinct().size)
        assertEquals(descending.reversed(), ascending)
    }

    @Test
    fun `reverse cursor restores the exact preceding page without a boundary gap`() {
        val service = ReadOnlyMediaCatalogService(
            FakeSource(
                mapOf(
                    MediaKind.IMAGE to (1L..807L).map { id ->
                        item(id, MediaKind.IMAGE, modified = id / 3)
                    },
                ),
            ),
        )
        val permission = MediaPermissionSnapshot(fullImageAccess = true)
        val first = service.readVisibleMedia(
            permission,
            limit = 200,
            sort = MediaCatalogSort.NEWEST_FIRST,
            filter = MediaCatalogFilter.IMAGES,
        ) as MediaCatalogResult.Available
        val second = service.readVisibleMedia(
            permission,
            limit = 200,
            after = first.nextPageToken,
            sort = MediaCatalogSort.NEWEST_FIRST,
            filter = MediaCatalogFilter.IMAGES,
        ) as MediaCatalogResult.Available
        val reverse = service.readVisibleMedia(
            permission,
            limit = 200,
            after = second.previousPageToken,
            sort = MediaCatalogSort.OLDEST_FIRST,
            filter = MediaCatalogFilter.IMAGES,
        ) as MediaCatalogResult.Available

        assertEquals(first.items, reverse.items.asReversed())
        assertEquals(200, reverse.items.size)
        assertEquals(first.items.map { it.mediaStoreId }, reverse.items.asReversed().map { it.mediaStoreId })
    }

    @Test
    fun `source filter excludes videos before paging`() {
        val source = FakeSource(
            mapOf(
                MediaKind.IMAGE to listOf(item(2, MediaKind.IMAGE, 2)),
                MediaKind.VIDEO to listOf(item(3, MediaKind.VIDEO, 3)),
            ),
        )
        val result = ReadOnlyMediaCatalogService(source).readVisibleMedia(
            permission = MediaPermissionSnapshot(fullImageAccess = true, fullVideoAccess = true),
            limit = 200,
            after = null,
            sort = MediaCatalogSort.NEWEST_FIRST,
            filter = MediaCatalogFilter.IMAGES,
        ) as MediaCatalogResult.Available

        assertEquals(listOf(2L), result.items.map { it.mediaStoreId })
        assertEquals(listOf(MediaKind.IMAGE), source.queriedKinds)
    }

    @Test
    fun `six hundred seven photos recover across empty video filter transitions`() {
        val service = ReadOnlyMediaCatalogService(
            FakeSource(
                mapOf(
                    MediaKind.IMAGE to (1L..607L).map { id ->
                        item(id, MediaKind.IMAGE, modified = id / 3)
                    },
                ),
            ),
        )
        val permission = MediaPermissionSnapshot(fullImageAccess = true, fullVideoAccess = true)

        fun all(filter: MediaCatalogFilter, sort: MediaCatalogSort): List<Long> {
            val found = mutableListOf<Long>()
            var token: MediaCatalogPageToken? = null
            do {
                val page = service.readVisibleMedia(
                    permission = permission,
                    limit = 200,
                    after = token,
                    sort = sort,
                    filter = filter,
                ) as MediaCatalogResult.Available
                found += page.items.map(MediaCatalogItem::mediaStoreId)
                token = page.nextPageToken
            } while (token != null)
            return found
        }

        val allNewest = all(MediaCatalogFilter.ALL, MediaCatalogSort.NEWEST_FIRST)
        val noVideos = all(MediaCatalogFilter.VIDEOS, MediaCatalogSort.NEWEST_FIRST)
        val photosOldest = all(MediaCatalogFilter.IMAGES, MediaCatalogSort.OLDEST_FIRST)
        val allAgain = all(MediaCatalogFilter.ALL, MediaCatalogSort.NEWEST_FIRST)

        assertEquals(607, allNewest.size)
        assertEquals(emptyList<Long>(), noVideos)
        assertEquals(allNewest.reversed(), photosOldest)
        assertEquals(allNewest, allAgain)
        assertEquals(607, allAgain.distinct().size)
    }

    @Test
    fun `twelve thousand metadata records page without missing or duplicate identity`() {
        val service = ReadOnlyMediaCatalogService(
            FakeSource(
                mapOf(
                    MediaKind.IMAGE to (1L..12_000L).map { id ->
                        item(id, MediaKind.IMAGE, modified = id / 7)
                    },
                ),
            ),
        )
        fun all(sort: MediaCatalogSort): List<Long> {
            val found = mutableListOf<Long>()
            var token: MediaCatalogPageToken? = null
            do {
                val page = service.readVisibleMedia(
                    permission = MediaPermissionSnapshot(fullImageAccess = true),
                    limit = 200,
                    after = token,
                    sort = sort,
                    filter = MediaCatalogFilter.IMAGES,
                ) as MediaCatalogResult.Available
                found += page.items.map { it.mediaStoreId }
                token = page.nextPageToken
            } while (token != null)
            return found
        }

        val newestFirst = all(MediaCatalogSort.NEWEST_FIRST)
        val oldestFirst = all(MediaCatalogSort.OLDEST_FIRST)
        assertEquals(12_000, newestFirst.size)
        assertEquals(12_000, newestFirst.distinct().size)
        assertEquals(newestFirst.reversed(), oldestFirst)
        assertEquals(
            MediaCatalogCountResult.Available(12_000, listOf(revision())),
            service.countVisibleMedia(
                MediaPermissionSnapshot(fullImageAccess = true),
                MediaCatalogFilter.IMAGES,
            ),
        )
    }

    @Test
    fun `sort or filter change invalidates an old page token`() {
        val service = ReadOnlyMediaCatalogService(
            FakeSource(mapOf(MediaKind.IMAGE to (1L..3L).map { item(it, MediaKind.IMAGE, it) })),
        )
        val first = service.readVisibleMedia(
            MediaPermissionSnapshot(fullImageAccess = true),
            limit = 1,
            sort = MediaCatalogSort.NEWEST_FIRST,
            filter = MediaCatalogFilter.IMAGES,
        ) as MediaCatalogResult.Available

        assertEquals(
            MediaCatalogResult.RefreshRequired,
            service.readVisibleMedia(
                MediaPermissionSnapshot(fullImageAccess = true),
                limit = 1,
                after = first.nextPageToken,
                sort = MediaCatalogSort.OLDEST_FIRST,
                filter = MediaCatalogFilter.IMAGES,
            ),
        )
        assertEquals(
            MediaCatalogResult.RefreshRequired,
            service.readVisibleMedia(
                MediaPermissionSnapshot(fullImageAccess = true),
                limit = 1,
                after = first.nextPageToken,
                sort = MediaCatalogSort.NEWEST_FIRST,
                filter = MediaCatalogFilter.ALL,
            ),
        )
    }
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
    fun `more than five hundred synthetic rows page without gaps or duplicates`() {
        val allItems = (1L..1_205L).map { id ->
            val kind = if (id % 2L == 0L) MediaKind.IMAGE else MediaKind.VIDEO
            val volume = if (id % 3L == 0L) "secondary" else "external_primary"
            item(id, kind, modified = 10_000 - id).copy(
                volumeName = volume,
                contentUri = "content://$volume/${kind.name.lowercase()}/$id",
            )
        }
        val service = ReadOnlyMediaCatalogService(
            FakeSource(
                items = allItems.groupBy(MediaCatalogItem::kind),
                revisions = listOf(revision(), revision("secondary")),
            ),
        )
        val loaded = mutableListOf<MediaCatalogItem>()
        var token: MediaCatalogPageToken? = null

        do {
            val page = service.readVisibleMedia(
                permission = MediaPermissionSnapshot(selectedVisualAccess = true),
                limit = 200,
                after = token,
            ) as MediaCatalogResult.Available
            loaded += page.items
            token = page.nextPageToken
        } while (token != null)

        assertEquals(1_205, loaded.size)
        assertEquals(1_205, loaded.map { it.contentUri }.distinct().size)
        assertEquals(allItems, loaded)
    }

    @Test
    fun `provider visible download jpeg and webp remain newest across six hundred eleven rows`() {
        val existing = (1L..601L).map { id ->
            item(id, MediaKind.IMAGE, modified = 10_000 - id).copy(
                displayName = "archive-$id.jpg",
                relativePath = "Pictures/PicadooshArchiveScale01/Run_601/",
            )
        }
        val downloads = (602L..611L).map { id ->
            val webp = id % 2L == 0L
            item(id, MediaKind.IMAGE, modified = 20_000 + id).copy(
                displayName = "download-$id.${if (webp) "webp" else "jpeg"}",
                mimeType = if (webp) "image/webp" else "image/jpeg",
                relativePath = "Download/",
            )
        }
        val service = ReadOnlyMediaCatalogService(
            FakeSource(items = mapOf(MediaKind.IMAGE to existing + downloads)),
        )
        val loaded = mutableListOf<MediaCatalogItem>()
        var token: MediaCatalogPageToken? = null

        do {
            val page = service.readVisibleMedia(
                permission = MediaPermissionSnapshot(fullImageAccess = true),
                limit = 200,
                after = token,
            ) as MediaCatalogResult.Available
            loaded += page.items
            token = page.nextPageToken
        } while (token != null)

        assertEquals(611, loaded.size)
        assertEquals(611, loaded.map { it.contentUri }.distinct().size)
        assertEquals(downloads.reversed().map { it.contentUri }, loaded.take(10).map { it.contentUri })
        assertEquals(setOf("image/jpeg", "image/webp"), loaded.take(10).map { it.mimeType }.toSet())
        assertTrue(loaded.take(10).all { it.relativePath == "Download/" })
    }

    @Test
    fun `equal timestamps use descending id across page boundary`() {
        val service = ReadOnlyMediaCatalogService(
            FakeSource(
                items = mapOf(
                    MediaKind.IMAGE to (1L..7L).map { id ->
                        item(id, MediaKind.IMAGE, modified = 100)
                    },
                ),
            ),
        )
        val first = service.readVisibleMedia(
            MediaPermissionSnapshot(fullImageAccess = true),
            limit = 3,
        ) as MediaCatalogResult.Available
        val second = service.readVisibleMedia(
            MediaPermissionSnapshot(fullImageAccess = true),
            limit = 3,
            after = first.nextPageToken,
        ) as MediaCatalogResult.Available

        assertEquals(listOf(7L, 6L, 5L), first.items.map(MediaCatalogItem::mediaStoreId))
        assertEquals(listOf(4L, 3L, 2L), second.items.map(MediaCatalogItem::mediaStoreId))
    }

    @Test
    fun `image video and concrete volumes merge in deterministic order`() {
        val secondaryImage = item(9, MediaKind.IMAGE, modified = 100).copy(
            volumeName = "secondary",
            contentUri = "content://secondary/image/9",
        )
        val source = FakeSource(
            items = mapOf(
                MediaKind.IMAGE to listOf(
                    item(9, MediaKind.IMAGE, modified = 100),
                    secondaryImage,
                ),
                MediaKind.VIDEO to listOf(item(9, MediaKind.VIDEO, modified = 100)),
            ),
            revisions = listOf(revision(), revision("secondary")),
        )

        val result = ReadOnlyMediaCatalogService(source).readVisibleMedia(
            MediaPermissionSnapshot(selectedVisualAccess = true),
            limit = 10,
        ) as MediaCatalogResult.Available

        assertEquals(
            listOf(
                "secondary|IMAGE",
                "external_primary|VIDEO",
                "external_primary|IMAGE",
            ),
            result.items.map { "${it.volumeName}|${it.kind}" },
        )
    }

    @Test
    fun `catalog revision change during page fails closed`() {
        val result = ReadOnlyMediaCatalogService(
            FakeSource(
                items = mapOf(MediaKind.IMAGE to listOf(item(1, MediaKind.IMAGE, 10))),
                revisionChangesAfterQuery = true,
            ),
        ).readVisibleMedia(
            MediaPermissionSnapshot(fullImageAccess = true),
            limit = 10,
        )

        assertEquals(MediaCatalogResult.RefreshRequired, result)
    }

    @Test
    fun `page token survives a new service instance without repeating rows`() {
        val source = FakeSource(
            items = mapOf(
                MediaKind.IMAGE to (1L..5L).map { id ->
                    item(id, MediaKind.IMAGE, modified = id)
                },
            ),
        )
        val permission = MediaPermissionSnapshot(fullImageAccess = true)
        val first = ReadOnlyMediaCatalogService(source).readVisibleMedia(
            permission,
            limit = 2,
        ) as MediaCatalogResult.Available
        val second = ReadOnlyMediaCatalogService(source).readVisibleMedia(
            permission,
            limit = 2,
            after = first.nextPageToken,
        ) as MediaCatalogResult.Available

        assertEquals(listOf(5L, 4L), first.items.map(MediaCatalogItem::mediaStoreId))
        assertEquals(listOf(3L, 2L), second.items.map(MediaCatalogItem::mediaStoreId))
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
        private val revisions: List<MediaCatalogVolumeRevision> = listOf(revision()),
        private val revisionChangesAfterQuery: Boolean = false,
    ) : MediaStoreQuerySource {
        val queriedKinds = mutableListOf<MediaKind>()
        val countedKinds = mutableListOf<MediaKind>()
        private var operationCount = 0

        override fun volumeRevisions(): List<MediaCatalogVolumeRevision> =
            if (revisionChangesAfterQuery && operationCount > 0) {
                revisions.map { it.copy(generation = it.generation + 1) }
            } else {
                revisions
            }

        override fun query(
            stream: MediaCatalogStreamKey,
            after: MediaCatalogPagePosition?,
            limit: Int,
            sort: MediaCatalogSort,
        ): List<MediaCatalogItem> {
            queriedKinds += stream.kind
            operationCount++
            queryFailure?.let { throw it }
            return items[stream.kind].orEmpty()
                .asSequence()
                .filter { it.volumeName == stream.volumeName }
                .filter { candidate ->
                    after == null || when (sort) {
                        MediaCatalogSort.NEWEST_FIRST ->
                            candidate.modifiedEpochSeconds < after.modifiedEpochSeconds ||
                                (candidate.modifiedEpochSeconds == after.modifiedEpochSeconds &&
                                    candidate.mediaStoreId < after.mediaStoreId)
                        MediaCatalogSort.OLDEST_FIRST ->
                            candidate.modifiedEpochSeconds > after.modifiedEpochSeconds ||
                                (candidate.modifiedEpochSeconds == after.modifiedEpochSeconds &&
                                    candidate.mediaStoreId > after.mediaStoreId)
                    }
                }
                .sortedWith(if (sort == MediaCatalogSort.NEWEST_FIRST) DESC_ORDER else ASC_ORDER)
                .take(limit)
                .toList()
        }

        override fun count(stream: MediaCatalogStreamKey): Int {
            countedKinds += stream.kind
            operationCount++
            queryFailure?.let { throw it }
            return items[stream.kind].orEmpty().count { it.volumeName == stream.volumeName }
        }

        override fun canOpen(contentUri: String): Boolean {
            readFailure?.let { throw it }
            return readable
        }
    }

    companion object {
        private val ASC_ORDER = compareBy<MediaCatalogItem> { it.modifiedEpochSeconds }
            .thenBy { it.mediaStoreId }
        private val DESC_ORDER = ASC_ORDER.reversed()

        private fun revision(volume: String = "external_primary") = MediaCatalogVolumeRevision(
            volumeName = volume,
            version = "synthetic-v1",
            generation = 1,
        )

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
