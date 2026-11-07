package io.github.kurdojotaro.picadoosh

import android.content.ContentResolver
import android.content.ContentUris
import android.provider.MediaStore
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionChange
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import io.github.kurdojotaro.picadoosh.core.storage.AndroidMediaPermissionReader
import io.github.kurdojotaro.picadoosh.core.storage.AndroidReadOnlyMediaCatalog
import io.github.kurdojotaro.picadoosh.ui.GalleryScreen
import io.github.kurdojotaro.picadoosh.ui.theme.PicadooshTheme
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the production model, persisted index lookup, URI resolution, and read-only fixture check. */
@RunWith(AndroidJUnit4::class)
class LocalAiSearchResultInstrumentedTest {
    @Test
    fun realTurkishInferenceResolvesOnlyTheExactSyntheticFixture() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val permissionReader = AndroidMediaPermissionReader(context)
        val permission = permissionReader.readCurrent()
        assumeTrue(
            "Photo read permission is required for this exact synthetic-fixture test",
            permission.canReadVisualMedia,
        )

        val fixture = readExactFixture(context.contentResolver)
        val catalog = AndroidReadOnlyMediaCatalog(context, context.contentResolver)
        assertEquals(MediaUriReadability.READABLE, catalog.checkReadability(fixture))
        assertEquals(EXPECTED_IMAGE_SHA256, sha256(context.contentResolver, fixture.contentUri))

        val finalState = AtomicReference<LocalAiSearchUiState?>()
        val finished = CountDownLatch(1)
        val controller = LocalAiSearchController(
            context = context,
            contentResolver = context.contentResolver,
            permissionProvider = permissionReader::readCurrent,
            readabilityProvider = catalog::checkReadability,
            postToMain = { action -> instrumentation.runOnMainSync(action) },
            publishState = { state ->
                finalState.set(state)
                if (state.searchAttempted && !state.busy &&
                    (state.resultItems != null || state.failure != null)
                ) {
                    finished.countDown()
                }
            },
        )

        try {
            controller.searchByUser(QUERY, listOf(fixture))
            assertTrue(
                "Real local inference did not finish in time",
                finished.await(90, TimeUnit.SECONDS),
            )
            val result = checkNotNull(finalState.get())
            assertNull("The production search path reported a failure", result.failure)
            assertEquals(LocalAiTaskStatus.COMPLETED, result.taskStatus)
            assertEquals(listOf(fixture.contentUri), result.resultItems?.map { it.item.contentUri })

            val screenContent = LocalAiGalleryPresentation.content(
                state = result,
                permissionGranted = permission.canReadVisualMedia,
                catalogLoading = false,
                catalogResult = MediaCatalogResult.Available(listOf(fixture)),
                expanded = false,
            )
            assertEquals(LocalAiGalleryContent.Results(listOf(fixture)), screenContent)
            assertLoadsRealFixtureThumbnail(context.contentResolver, fixture)
            assertComposeResultVisibleAndSelectable(instrumentation, fixture, result)
        } finally {
            controller.close()
        }
    }

    private fun assertComposeResultVisibleAndSelectable(
        instrumentation: android.app.Instrumentation,
        fixture: MediaCatalogItem,
        searchState: LocalAiSearchUiState,
    ) {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val thumbnailLoader = AtomicReference<MediaThumbnailLoader?>()
        try {
            scenario.onActivity { activity ->
                val loader = MediaThumbnailLoader(activity.contentResolver)
                thumbnailLoader.set(loader)
                val selectedItem = mutableStateOf<MediaCatalogItem?>(null)
                val composeView = ComposeView(activity)
                composeView.setContent {
                    PicadooshTheme {
                        GalleryScreen(
                            permission = MediaPermissionSnapshot(fullImageAccess = true),
                            permissionChange = MediaPermissionChange.UNCHANGED,
                            catalogResult = MediaCatalogResult.Available(listOf(fixture)),
                            catalogLoading = false,
                            selectedItem = selectedItem.value,
                            thumbnailLoader = loader,
                            onRequestPermission = {},
                            onRefreshCatalog = {},
                            onSelectItem = { item -> selectedItem.value = item },
                            onCloseViewer = { selectedItem.value = null },
                            localAiState = searchState,
                        )
                    }
                }
                activity.setContentView(FrameLayout(activity).apply { addView(composeView) })
            }

            val automation = instrumentation.uiAutomation
            clickVisibleText(automation, "Yerel AI arama")
            awaitVisibleText(automation, "En yakın AI sonucu: 1")
            val fixtureNode = awaitVisibleText(automation, FIXTURE_NAME)
            clickNodeOrClickableAncestor(fixtureNode)
            awaitVisibleText(automation, "Geri")
            clickVisibleText(automation, "Geri")
            awaitVisibleText(automation, "En yakın AI sonucu: 1")
            awaitVisibleText(automation, FIXTURE_NAME)
        } finally {
            scenario.close()
            thumbnailLoader.getAndSet(null)?.close()
        }
    }

    private fun clickVisibleText(
        automation: android.app.UiAutomation,
        text: String,
    ) {
        val node = awaitVisibleText(automation, text)
        clickNodeOrClickableAncestor(node)
    }

    private fun clickNodeOrClickableAncestor(node: AccessibilityNodeInfo) {
        var current: AccessibilityNodeInfo? = node
        while (current != null && !current.isClickable) current = current.parent
        assertNotNull("No clickable Compose node found for ${node.text}", current)
        assertTrue("Compose click failed for ${node.text}", current!!.performAction(
            AccessibilityNodeInfo.ACTION_CLICK,
        ))
    }

    @Suppress("DEPRECATION")
    private fun awaitVisibleText(
        automation: android.app.UiAutomation,
        text: String,
    ): AccessibilityNodeInfo {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (System.nanoTime() < deadline) {
            val root = automation.rootInActiveWindow
            val matches = root?.findAccessibilityNodeInfosByText(text).orEmpty()
            matches.firstOrNull { it.isVisibleToUser }?.let { return it }
            root?.recycle()
            Thread.sleep(100)
        }
        throw AssertionError("Compose screen did not expose visible text: $text")
    }

    private fun assertLoadsRealFixtureThumbnail(
        resolver: ContentResolver,
        item: MediaCatalogItem,
    ) {
        val thumbnail = AtomicReference<ThumbnailLoadResult?>()
        val finished = CountDownLatch(1)
        val loader = MediaThumbnailLoader(resolver)
        try {
            loader.load(item.contentUri, width = 320, height = 320) { result ->
                thumbnail.set(result)
                finished.countDown()
            }
            assertTrue(
                "Exact synthetic fixture thumbnail did not finish loading",
                finished.await(30, TimeUnit.SECONDS),
            )
            assertTrue(
                "Exact synthetic fixture produced no thumbnail",
                thumbnail.get() is ThumbnailLoadResult.Success,
            )
        } finally {
            loader.close()
        }
    }

    private fun readExactFixture(resolver: ContentResolver): MediaCatalogItem {
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.VOLUME_NAME,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.OWNER_PACKAGE_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
        )
        val rows = resolver.query(
            collection,
            projection,
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND " +
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND " +
                "${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ?",
            arrayOf(FIXTURE_PATH, FIXTURE_NAME, FIXTURE_OWNER),
            null,
        )?.use { cursor ->
            buildList {
                val id = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val volume = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.VOLUME_NAME)
                val name = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val mime = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val size = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val modified = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val owner = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.OWNER_PACKAGE_NAME)
                val path = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    add(
                        Triple(
                            MediaCatalogItem(
                                mediaStoreId = cursor.getLong(id),
                                volumeName = cursor.getString(volume),
                                contentUri = ContentUris.withAppendedId(
                                    MediaStore.Images.Media.getContentUri(cursor.getString(volume)),
                                    cursor.getLong(id),
                                ).toString(),
                                kind = MediaKind.IMAGE,
                                displayName = cursor.getString(name),
                                mimeType = cursor.getString(mime),
                                sizeBytes = cursor.getLong(size),
                                modifiedEpochSeconds = cursor.getLong(modified),
                            ),
                            cursor.getString(owner),
                            cursor.getString(path),
                        ),
                    )
                }
            }
        } ?: emptyList()

        assumeTrue("One exact helper-owned synthetic JPEG must be present", rows.size == 1)
        val (item, owner, path) = rows.single()
        assertEquals(FIXTURE_OWNER, owner)
        assertEquals(FIXTURE_PATH, path)
        assertEquals(FIXTURE_NAME, item.displayName)
        assertEquals(MediaStore.VOLUME_EXTERNAL_PRIMARY, item.volumeName)
        assertEquals("image/jpeg", item.mimeType)
        assertEquals(FIXTURE_SIZE_BYTES, item.sizeBytes)
        return item
    }

    private fun sha256(resolver: ContentResolver, contentUri: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        resolver.openInputStream(android.net.Uri.parse(contentUri))?.use { input ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        } ?: error("Exact synthetic fixture could not be opened")
        return digest.digest().joinToString("") { byte -> "%02X".format(byte) }
    }

    private companion object {
        const val QUERY = "mor renkli görsel"
        const val FIXTURE_OWNER = "io.github.kurdojotaro.picadoosh.fixtureowner"
        const val FIXTURE_NAME = "PICADOOSH_M0_02D1_FIXTURE_IMAGE.jpg"
        const val FIXTURE_PATH = "Pictures/PicadooshM0FixtureSource/"
        const val FIXTURE_SIZE_BYTES = 230L
        const val EXPECTED_IMAGE_SHA256 =
            "0893A95C6D8FF3ABCAB02C54E6334D556112C79EECCA27A38086E32CA8D3F837"
    }
}
