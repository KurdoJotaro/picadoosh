package io.github.kurdojotaro.picadoosh

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.SystemClock
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import io.github.kurdojotaro.picadoosh.core.storage.AndroidMediaPermissionReader
import io.github.kurdojotaro.picadoosh.core.storage.AndroidReadOnlyMediaCatalog
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QaLargeArchiveMediaStoreInstrumentedTest {
    @Test
    fun exactPhotoDecisionValidationRejectsWrongRevisionAndUri() {
        assertEquals(35, Build.VERSION.SDK_INT)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("qa01Archive") == "disposable")
        val avdName = ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.uiAutomation.executeShellCommand("getprop ro.boot.qemu.avd_name"),
        ).bufferedReader().use { it.readText().trim() }
        assertEquals("Picadoosh-DEV04-Disposable-API35-20261121", avdName)
        val context = instrumentation.targetContext
        val resolver = context.contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val relativePath = "Pictures/PicadooshQA01/${UUID.randomUUID()}/"
        val bytes = onePixelJpeg()
        val uri = insertImage(resolver, collection, relativePath, "${NAME_PREFIX}exact.jpg", bytes, BASE_EPOCH_SECONDS)
        try {
            val item = resolver.query(uri, arrayOf(MediaStore.MediaColumns.DATE_MODIFIED), null, null, null)
                ?.use { cursor ->
                    check(cursor.moveToFirst())
                    MediaCatalogItem(
                        mediaStoreId = ContentUris.parseId(uri),
                        volumeName = MediaStore.VOLUME_EXTERNAL_PRIMARY,
                        contentUri = uri.toString(),
                        kind = io.github.kurdojotaro.picadoosh.core.contracts.MediaKind.IMAGE,
                        displayName = "${NAME_PREFIX}exact.jpg",
                        mimeType = "image/jpeg",
                        sizeBytes = bytes.size.toLong(),
                        modifiedEpochSeconds = cursor.getLong(0),
                        relativePath = relativePath,
                    )
                } ?: error("Exact synthetic photo not found")
            val catalog = AndroidReadOnlyMediaCatalog(context, resolver)
            assertTrue(catalog.isCurrentReadableImage(item))
            assertFalse(catalog.isCurrentReadableImage(item.copy(modifiedEpochSeconds = item.modifiedEpochSeconds + 1)))
            assertFalse(catalog.isCurrentReadableImage(item.copy(contentUri = "$collection")))
        } finally {
            assertEquals(1, resolver.delete(uri, null, null))
        }
    }

    @Test
    fun physicalTwelveThousandArchiveIsStableReadableAndMeasured() {
        assertEquals(35, Build.VERSION.SDK_INT)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("qa01Archive") == "disposable")
        val avdName = ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.uiAutomation.executeShellCommand("getprop ro.boot.qemu.avd_name"),
        ).bufferedReader().use { it.readText().trim() }
        assertEquals("Picadoosh-DEV04-Disposable-API35-20261121", avdName)
        val context = instrumentation.targetContext
        val resolver = context.contentResolver
        val runId = UUID.randomUUID().toString()
        val relativePath = "Pictures/PicadooshQA01/$runId/"
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val jpegBytes = onePixelJpeg()
        assertEquals(0, countExactRun(resolver, collection, relativePath))
        val insertStarted = SystemClock.elapsedRealtime()

        try {
            repeat(SYNTHETIC_COUNT) { zeroBased ->
                insertImage(
                    resolver = resolver,
                    collection = collection,
                    relativePath = relativePath,
                    displayName = "$NAME_PREFIX${(zeroBased + 1).toString().padStart(5, '0')}.jpg",
                    bytes = jpegBytes,
                    modifiedEpochSeconds = BASE_EPOCH_SECONDS + zeroBased,
                )
                val insertedCount = zeroBased + 1
                if (insertedCount in COUNT_CHECKPOINTS) {
                    assertEquals(insertedCount, countExactRun(resolver, collection, relativePath))
                }
            }
            val insertElapsed = SystemClock.elapsedRealtime() - insertStarted
            assertEquals(SYNTHETIC_COUNT, countExactRun(resolver, collection, relativePath))

            val permission = AndroidMediaPermissionReader(context).readCurrent()
            assertTrue("Full image access is required for the isolated QA archive", permission.fullImageAccess)
            val catalog = AndroidReadOnlyMediaCatalog(context, resolver)
            awaitStableGeneration(context)
            val runtime = Runtime.getRuntime()
            settleGc()
            val pssBefore = Debug.getPss().toLong() * 1024
            val javaHeapBefore = runtime.totalMemory() - runtime.freeMemory()
            val nativeHeapBefore = Debug.getNativeHeapAllocatedSize()

            val newestStarted = SystemClock.elapsedRealtime()
            val newest = readExactRunWithRefreshRetries(
                context = context,
                catalog = catalog,
                permission = permission,
                relativePath = relativePath,
                sort = MediaCatalogSort.NEWEST_FIRST,
            )
            val newestElapsed = SystemClock.elapsedRealtime() - newestStarted
            val oldestStarted = SystemClock.elapsedRealtime()
            val oldest = readExactRunWithRefreshRetries(
                context = context,
                catalog = catalog,
                permission = permission,
                relativePath = relativePath,
                sort = MediaCatalogSort.OLDEST_FIRST,
            )
            val oldestElapsed = SystemClock.elapsedRealtime() - oldestStarted
            settleGc()
            val pssWithCatalogs = Debug.getPss().toLong() * 1024
            val javaHeapWithCatalogs = runtime.totalMemory() - runtime.freeMemory()

            assertEquals(SYNTHETIC_COUNT, newest.items.size)
            assertEquals(SYNTHETIC_COUNT, newest.items.map { it.stableQaKey() }.distinct().size)
            assertTrue(newest.pageSizes.all { it in 1..PAGE_SIZE })
            assertEquals(SYNTHETIC_COUNT, oldest.items.size)
            assertEquals(newest.items.map { it.mediaStoreId }.reversed(), oldest.items.map { it.mediaStoreId })

            val probes = listOf(newest.items.first(), newest.items[SYNTHETIC_COUNT / 2], newest.items.last())
            probes.forEach { item ->
                assertEquals(MediaUriReadability.READABLE, catalog.checkReadability(item))
            }
            val thumbnailLoader = MediaThumbnailLoader(resolver)
            val thumbnailStarted = SystemClock.elapsedRealtime()
            try {
                probes.forEach { item -> assertThumbnailLoads(thumbnailLoader, item.contentUri) }
                newest.items.filterIndexed { index, _ -> index % 200 == 0 }.take(THUMBNAIL_SAMPLE_COUNT)
                    .forEach { item -> assertThumbnailLoads(thumbnailLoader, item.contentUri) }
                val thumbnailElapsed = SystemClock.elapsedRealtime() - thumbnailStarted
                val pssWithMetadataAndThumbnails = Debug.getPss().toLong() * 1024
                val javaHeapWithThumbnails = runtime.totalMemory() - runtime.freeMemory()
                val nativeHeapWithThumbnails = Debug.getNativeHeapAllocatedSize()

                val added = insertImage(
                    resolver = resolver,
                    collection = collection,
                    relativePath = relativePath,
                    displayName = "${NAME_PREFIX}ADDED.jpg",
                    bytes = jpegBytes,
                    modifiedEpochSeconds = BASE_EPOCH_SECONDS + SYNTHETIC_COUNT,
                )
                assertEquals(SYNTHETIC_COUNT + 1, countExactRun(resolver, collection, relativePath))
                assertEquals(1, resolver.delete(added, null, null))
                assertEquals(SYNTHETIC_COUNT, countExactRun(resolver, collection, relativePath))

                instrumentation.sendStatus(
                    0,
                    Bundle().apply {
                        putString("qa01_archive_count", SYNTHETIC_COUNT.toString())
                        putString("qa01_insert_ms", insertElapsed.toString())
                        putString("qa01_newest_scan_ms", newestElapsed.toString())
                        putString("qa01_oldest_scan_ms", oldestElapsed.toString())
                        putString("qa01_thumbnail_sample_ms", thumbnailElapsed.toString())
                        putString("qa01_pss_before_bytes", pssBefore.toString())
                        putString("qa01_pss_catalogs_bytes", pssWithCatalogs.toString())
                        putString("qa01_pss_after_bytes", pssWithMetadataAndThumbnails.toString())
                        putString("qa01_java_catalog_delta_bytes", (javaHeapWithCatalogs - javaHeapBefore).toString())
                        putString("qa01_java_thumbnail_phase_delta_bytes", (javaHeapWithThumbnails - javaHeapWithCatalogs).toString())
                        putString("qa01_native_heap_delta_bytes", (nativeHeapWithThumbnails - nativeHeapBefore).toString())
                        putString("qa01_page_count", newest.pageSizes.size.toString())
                    },
                )
            } finally {
                thumbnailLoader.close()
            }
        } finally {
            deleteExactRun(resolver, collection, relativePath)
            assertEquals(0, countExactRun(resolver, collection, relativePath))
        }
    }

    private fun readExactRunWithRefreshRetries(
        context: Context,
        catalog: AndroidReadOnlyMediaCatalog,
        permission: io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot,
        relativePath: String,
        sort: MediaCatalogSort,
    ): PagedRun {
        repeat(MAX_REFRESH_ATTEMPTS) {
            awaitStableGeneration(context)
            readExactRunAttempt(catalog, permission, relativePath, sort)?.let { return it }
            SystemClock.sleep(GENERATION_SAMPLE_DELAY_MS)
        }
        error("MediaStore generation did not stabilize after $MAX_REFRESH_ATTEMPTS bounded catalog retries")
    }

    private fun readExactRunAttempt(
        catalog: AndroidReadOnlyMediaCatalog,
        permission: io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot,
        relativePath: String,
        sort: MediaCatalogSort,
    ): PagedRun? {
        val items = mutableListOf<MediaCatalogItem>()
        val pageSizes = mutableListOf<Int>()
        var token: MediaCatalogPageToken? = null
        do {
            val result = catalog.readVisibleMedia(
                permission = permission,
                limit = PAGE_SIZE,
                after = token,
                sort = sort,
                filter = MediaCatalogFilter.IMAGES,
            )
            if (result == MediaCatalogResult.RefreshRequired) return null
            val page = result as? MediaCatalogResult.Available
                ?: error("Unexpected catalog result during isolated QA scan: $result")
            pageSizes += page.items.size
            items += page.items.filter { it.relativePath == relativePath && it.displayName.startsWith(NAME_PREFIX) }
            token = page.nextPageToken
        } while (token != null)
        return PagedRun(items, pageSizes)
    }

    private fun awaitStableGeneration(context: Context) {
        var previous = Long.MIN_VALUE
        var stableSamples = 0
        repeat(MAX_GENERATION_SAMPLES) {
            val current = MediaStore.getGeneration(context, MediaStore.VOLUME_EXTERNAL_PRIMARY)
            stableSamples = if (current == previous) stableSamples + 1 else 0
            if (stableSamples >= REQUIRED_STABLE_GENERATION_SAMPLES) return
            previous = current
            SystemClock.sleep(GENERATION_SAMPLE_DELAY_MS)
        }
        error("MediaStore generation did not stabilize within the bounded QA wait")
    }

    private fun insertImage(
        resolver: ContentResolver,
        collection: Uri,
        relativePath: String,
        displayName: String,
        bytes: ByteArray,
        modifiedEpochSeconds: Int,
    ): Uri {
        val uri = resolver.insert(
            collection,
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.DATE_MODIFIED, modifiedEpochSeconds)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            },
        )
        assertNotNull("Synthetic MediaStore insert failed for $displayName", uri)
        val inserted = checkNotNull(uri)
        try {
            resolver.openOutputStream(inserted, "w")?.use { output -> output.write(bytes) }
                ?: error("Synthetic output stream unavailable")
            assertEquals(
                1,
                resolver.update(
                    inserted,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null,
                ),
            )
            return inserted
        } catch (failure: Throwable) {
            resolver.delete(inserted, null, null)
            throw failure
        }
    }

    private fun countExactRun(resolver: ContentResolver, collection: Uri, relativePath: String): Int =
        resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
            arrayOf(relativePath, "$NAME_PREFIX%"),
            null,
        )?.use { cursor -> cursor.count } ?: error("Synthetic MediaStore count query failed")

    private fun deleteExactRun(resolver: ContentResolver, collection: Uri, relativePath: String) {
        val ids = mutableListOf<Long>()
        resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
            arrayOf(relativePath, "$NAME_PREFIX%"),
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) ids += cursor.getLong(0)
        } ?: error("Synthetic MediaStore cleanup query failed")

        val deleted = ids.chunked(DELETE_BATCH_SIZE).sumOf { batch ->
            resolver.delete(
                collection,
                "${MediaStore.MediaColumns._ID} IN (${batch.joinToString(",") { "?" }})",
                batch.map(Long::toString).toTypedArray(),
            )
        }
        assertEquals(ids.size, deleted)
        ids.forEach { id ->
            assertEquals(
                0,
                resolver.query(ContentUris.withAppendedId(collection, id), arrayOf(MediaStore.MediaColumns._ID), null, null, null)
                    ?.use { it.count } ?: 0,
            )
        }
    }

    private fun assertThumbnailLoads(loader: MediaThumbnailLoader, uri: String) {
        val result = AtomicReference<ThumbnailLoadResult?>()
        val latch = CountDownLatch(1)
        loader.load(uri, THUMBNAIL_EDGE, THUMBNAIL_EDGE) { loaded ->
            result.set(loaded)
            latch.countDown()
        }
        assertTrue("Thumbnail timed out for synthetic QA item", latch.await(THUMBNAIL_TIMEOUT_SECONDS, TimeUnit.SECONDS))
        assertTrue("Thumbnail failed for synthetic QA item: ${result.get()}", result.get() is ThumbnailLoadResult.Success)
    }

    private fun onePixelJpeg(): ByteArray = ByteArrayOutputStream().use { output ->
        val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(0xff6949b8.toInt())
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output))
            output.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    private fun settleGc() {
        repeat(2) {
            Runtime.getRuntime().gc()
            System.runFinalization()
        }
    }

    private data class PagedRun(
        val items: List<MediaCatalogItem>,
        val pageSizes: List<Int>,
    )

    private fun MediaCatalogItem.stableQaKey(): String = "$volumeName|${kind.name}|$mediaStoreId|$contentUri"

    private companion object {
        const val SYNTHETIC_COUNT = 12_000
        const val PAGE_SIZE = 200
        const val NAME_PREFIX = "PICADOOSH_QA01_"
        val COUNT_CHECKPOINTS = setOf(1, 199, 200, 201, 601, 614, 1_000, 10_000)
        const val DELETE_BATCH_SIZE = 200
        const val MAX_REFRESH_ATTEMPTS = 4
        const val MAX_GENERATION_SAMPLES = 30
        const val REQUIRED_STABLE_GENERATION_SAMPLES = 2
        const val GENERATION_SAMPLE_DELAY_MS = 500L
        const val BASE_EPOCH_SECONDS = 1_800_000_000
        const val THUMBNAIL_EDGE = 128
        const val THUMBNAIL_SAMPLE_COUNT = 32
        const val THUMBNAIL_TIMEOUT_SECONDS = 10L
    }
}
