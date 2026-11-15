package io.github.kurdojotaro.picadoosh

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import io.github.kurdojotaro.picadoosh.core.storage.AndroidMediaPermissionReader
import io.github.kurdojotaro.picadoosh.core.storage.AndroidReadOnlyMediaCatalog
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ArchiveScaleMediaStoreInstrumentedTest {
    @Test
    fun pagesExactSyntheticArchiveWithoutGapsOrDuplicates() {
        assertEquals(35, Build.VERSION.SDK_INT)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val permissionReader = AndroidMediaPermissionReader(context)
        val catalog = AndroidReadOnlyMediaCatalog(context, context.contentResolver)

        assertTrue(permissionReader.readCurrent().fullImageAccess)
        val pages = mutableListOf<List<MediaCatalogItem>>()
        var token: MediaCatalogPageToken? = null
        do {
            val page = catalog.readVisibleMedia(
                permission = permissionReader.readCurrent(),
                limit = PAGE_SIZE,
                after = token,
            ) as MediaCatalogResult.Available
            pages += page.items
            token = page.nextPageToken
        } while (token != null)

        assertEquals(listOf(200, 200, 200, 1), pages.map { it.size })
        val allItems = pages.flatten()
        assertExactSyntheticArchive(allItems)
        assertBeyondFiveHundredItemReadableAndDecodable(
            item = allItems[500],
            loader = MediaThumbnailLoader(context.contentResolver),
        )

    }

    @Test
    fun catalogFailsClosedWhenMediaPermissionIsAbsent() {
        assertEquals(35, Build.VERSION.SDK_INT)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val permission = AndroidMediaPermissionReader(context).readCurrent()

        assertFalse(permission.canReadVisualMedia)
        assertEquals(
            MediaCatalogResult.PermissionRequired,
            AndroidReadOnlyMediaCatalog(context, context.contentResolver).readVisibleMedia(
                permission = permission,
                limit = PAGE_SIZE,
            ),
        )
    }

    private fun assertExactSyntheticArchive(items: List<MediaCatalogItem>) {
        assertEquals(SYNTHETIC_COUNT, items.size)
        assertEquals(SYNTHETIC_COUNT, items.map(MediaCatalogItem::contentUri).distinct().size)
        assertEquals(SYNTHETIC_COUNT, items.map(MediaCatalogItem::mediaStoreId).distinct().size)
        assertTrue(items.all { it.kind == MediaKind.IMAGE })
        assertTrue(items.all { it.volumeName == "external_primary" })
        assertTrue(items.all { it.mimeType == "image/jpeg" })
        assertTrue(items.all { it.sizeBytes == SYNTHETIC_SIZE_BYTES })
        assertTrue(items.all { it.relativePath == SYNTHETIC_RELATIVE_PATH })

        val expectedNames = (1..SYNTHETIC_COUNT).map { index ->
            "PICADOOSH_AS01_${index.toString().padStart(4, '0')}.jpg"
        }.toSet()
        assertEquals(expectedNames, items.map(MediaCatalogItem::displayName).toSet())
    }

    private fun assertBeyondFiveHundredItemReadableAndDecodable(
        item: MediaCatalogItem,
        loader: MediaThumbnailLoader,
    ) {
        assertTrue(item.displayName.startsWith(SYNTHETIC_PREFIX))
        val catalog = AndroidReadOnlyMediaCatalog(
            InstrumentationRegistry.getInstrumentation().targetContext,
            InstrumentationRegistry.getInstrumentation().targetContext.contentResolver,
        )
        assertEquals(MediaUriReadability.READABLE, catalog.checkReadability(item))

        val result = AtomicReference<ThumbnailLoadResult?>()
        val finished = CountDownLatch(1)
        try {
            loader.load(item.contentUri, 128, 128) { loadResult ->
                result.set(loadResult)
                finished.countDown()
            }
            assertTrue("Thumbnail decode timed out", finished.await(10, TimeUnit.SECONDS))
            assertTrue(result.get() is ThumbnailLoadResult.Success)
        } finally {
            loader.close()
        }
    }

    private companion object {
        const val PAGE_SIZE = 200
        const val SYNTHETIC_COUNT = 601
        const val SYNTHETIC_SIZE_BYTES = 230L
        const val SYNTHETIC_PREFIX = "PICADOOSH_AS01_"
        const val SYNTHETIC_RELATIVE_PATH = "Pictures/PicadooshArchiveScale01/Run_601/"
    }
}
