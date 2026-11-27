package io.github.kurdojotaro.picadoosh

import android.content.ContentResolver
import android.content.ContentUris
import android.os.Looper
import android.provider.MediaStore
import android.os.SystemClock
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
import io.github.kurdojotaro.picadoosh.feature.ai.AtomicVectorIndexFile
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingGemma2ProductConfig
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingInput
import io.github.kurdojotaro.picadoosh.feature.ai.OfflineEmbeddingRuntime
import io.github.kurdojotaro.picadoosh.feature.ai.runtime.LiteRtOfflineEmbeddingRuntime
import io.github.kurdojotaro.picadoosh.ui.GalleryExperience
import io.github.kurdojotaro.picadoosh.ui.GalleryScreen
import io.github.kurdojotaro.picadoosh.ui.theme.PicadooshTheme
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Runs actual inference and the result screen using one exact synthetic fixture and a test index. */
@RunWith(AndroidJUnit4::class)
class LocalAiSearchResultInstrumentedTest {
    @Test
    fun realTurkishInferenceResolvesOnlyTheExactSyntheticFixture() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("productAcceptance") == "disposable")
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

        val completions = LinkedBlockingQueue<LocalAiSearchUiState>()
        val executor = Executors.newSingleThreadExecutor()
        val indexFile = File(context.cacheDir, "product-acceptance-${UUID.randomUUID()}.index")
        val config = EmbeddingGemma2ProductConfig
        val artifact = File(File(context.cacheDir, TEST_MODEL_DIRECTORY), config.MODEL_FILE_NAME)
        val runtime = LiteRtOfflineEmbeddingRuntime(config.manifest)
        val embeddingMillis = mutableListOf<Long>()
        val controller = LocalAiSearchController(
            context = context,
            contentResolver = context.contentResolver,
            permissionProvider = permissionReader::readCurrent,
            readabilityProvider = catalog::checkReadability,
            postToMain = { action ->
                if (Looper.myLooper() == Looper.getMainLooper()) action()
                else instrumentation.runOnMainSync(action)
            },
            publishState = { state ->
                if (state.taskStatus == LocalAiTaskStatus.COMPLETED ||
                    state.taskStatus == LocalAiTaskStatus.FAILED ||
                    state.taskStatus == LocalAiTaskStatus.CANCELLED
                ) {
                    completions.add(state)
                }
            },
            executor = executor,
            modelFile = artifact,
            indexStore = AtomicVectorIndexFile(indexFile, config.manifest.vectorSpaceId, config.EMBEDDING_DIMENSION),
            runtimeFactory = {
                object : OfflineEmbeddingRuntime by runtime {
                    override fun embed(input: EmbeddingInput) = run {
                        val started = SystemClock.elapsedRealtime()
                        val vector = runtime.embed(input)
                        if (input is EmbeddingInput.Text) {
                            embeddingMillis += SystemClock.elapsedRealtime() - started
                        }
                        vector
                    }
                }
            },
        )

        fun awaitCompleted(): LocalAiSearchUiState {
            val result = checkNotNull(completions.poll(120, TimeUnit.SECONDS)) { "Inference timed out" }
            assertNull("The production model reported a failure", result.failure)
            assertEquals(LocalAiTaskStatus.COMPLETED, result.taskStatus)
            return result
        }
        fun search(query: String, ordinal: Int): LocalAiSearchUiState {
            val started = SystemClock.elapsedRealtime()
            instrumentation.runOnMainSync { controller.searchByUser(query, listOf(fixture)) }
            val completed = awaitCompleted()
            val searchMillis = SystemClock.elapsedRealtime() - started
            assertEquals(query, completed.submittedQuery)
            assertEquals(listOf(fixture.contentUri), completed.resultItems?.map { it.item.contentUri })
            println("PRODUCT_ACCEPTANCE query=$ordinal embedding_ms=${embeddingMillis[ordinal - 1]} total_ms=$searchMillis")
            return completed
        }
        try {
            instrumentation.runOnMainSync { controller.startIndexingByUser(listOf(fixture)) }
            assertEquals(1, awaitCompleted().indexedCount)
            search("mor renkli görsel", 1)
            val finalResult = search("tek renkli fotoğraf", 2)

            val screenContent = LocalAiGalleryPresentation.content(
                state = finalResult,
                permissionGranted = permission.canReadVisualMedia,
                catalogLoading = false,
                catalogResult = MediaCatalogResult.Available(emptyList()),
                expanded = false,
            )
            assertEquals(LocalAiGalleryContent.Results(listOf(fixture)), screenContent)
            assertLoadsRealFixtureThumbnail(context.contentResolver, fixture)
            assertComposeResultVisibleAndSelectable(fixture, finalResult)
        } finally {
            controller.close()
            assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS))
            if (indexFile.exists()) assertTrue(indexFile.delete())
        }
    }

    private fun assertComposeResultVisibleAndSelectable(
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
                            catalogResult = MediaCatalogResult.Available(emptyList()),
                            catalogLoading = false,
                            selectedItem = selectedItem.value,
                            thumbnailLoader = loader,
                            onRequestPermission = {},
                            onRefreshCatalog = {},
                            onSelectItem = { item -> selectedItem.value = item },
                            onCloseViewer = { selectedItem.value = null },
                            localAiState = searchState,
                            experience = GalleryExperience.LOCAL_AI,
                        )
                    }
                }
                activity.setContentView(FrameLayout(activity).apply { addView(composeView) })
            }

            val screen = ComposeScreenProbe(scenario)
            screen.clickText(fixture.displayName)
            screen.clickText("Geri")
            screen.awaitText(fixture.displayName)
            screen.replaceInput("farklı sorgu")
            screen.awaitText("Yeni sonuçlar için")
            screen.clickText("Sil")
            screen.awaitText("Aramak istediğiniz fotoğrafı tarif edin.")
        } finally {
            scenario.close()
            thumbnailLoader.getAndSet(null)?.close()
        }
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
            MediaStore.MediaColumns.RELATIVE_PATH,
        )
        val rows = resolver.query(
            collection,
            projection,
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND " +
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
            arrayOf(FIXTURE_PATH, FIXTURE_NAME),
            null,
        )?.use { cursor ->
            buildList {
                val id = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val volume = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.VOLUME_NAME)
                val name = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val mime = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val size = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val modified = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val path = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    add(
                        Pair(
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
                            cursor.getString(path),
                        ),
                    )
                }
            }
        } ?: emptyList()

        assertEquals("One hash-pinned synthetic JPEG must be present", 1, rows.size)
        val (item, path) = rows.single()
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
        const val TEST_MODEL_DIRECTORY = "product-completion-acceptance"
        const val FIXTURE_NAME = "PICADOOSH_M0_02D1_FIXTURE_IMAGE.jpg"
        const val FIXTURE_PATH = "Pictures/PicadooshM0FixtureSource/"
        const val FIXTURE_SIZE_BYTES = 230L
        const val EXPECTED_IMAGE_SHA256 =
            "0893A95C6D8FF3ABCAB02C54E6334D556112C79EECCA27A38086E32CA8D3F837"
    }
}
