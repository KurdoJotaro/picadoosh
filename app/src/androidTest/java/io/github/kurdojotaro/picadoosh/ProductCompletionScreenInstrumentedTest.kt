package io.github.kurdojotaro.picadoosh

import android.widget.FrameLayout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionChange
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.ui.GalleryExperience
import io.github.kurdojotaro.picadoosh.ui.GalleryScreen
import io.github.kurdojotaro.picadoosh.ui.theme.PicadooshTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProductCompletionScreenInstrumentedTest {
    @Test
    fun editsAndClearsOnSmartScreenAndViewerReturnsToTheSameQuery() {
        val photo = MediaCatalogItem(
            mediaStoreId = 201,
            volumeName = "external_primary",
            contentUri = "content://picadoosh.synthetic/images/201",
            kind = MediaKind.IMAGE,
            displayName = "synthetic-result-201.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 200,
            modifiedEpochSeconds = 1,
        )
        val available = LocalAiSearchUiState(modelStatus = LocalAiModelStatus.READY, indexedCount = 1)
        val state = mutableStateOf(available)
        val viewer = mutableStateOf<MediaCatalogItem?>(null)
        val submitted = mutableListOf<String>()
        val editedPhotos = mutableListOf<MediaCatalogItem>()
        var loader: MediaThumbnailLoader? = null
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                scenario.onActivity { activity ->
                    val thumbnailLoader = MediaThumbnailLoader(activity.contentResolver)
                    loader = thumbnailLoader
                    val view = ComposeView(activity).apply {
                        setContent {
                            PicadooshTheme {
                                GalleryScreen(
                                    permission = MediaPermissionSnapshot(fullImageAccess = true),
                                    permissionChange = MediaPermissionChange.UNCHANGED,
                                    catalogResult = MediaCatalogResult.Available(emptyList()),
                                    catalogLoading = false,
                                    selectedItem = viewer.value,
                                    thumbnailLoader = thumbnailLoader,
                                    onRequestPermission = {},
                                    onRefreshCatalog = {},
                                    onSelectItem = { error("Search used the Gallery selection callback") },
                                    onSelectLocalAiResult = { viewer.value = it },
                                    onCloseViewer = { viewer.value = null },
                                    onEditPhotoCategories = editedPhotos::add,
                                    experience = GalleryExperience.LOCAL_AI,
                                    localAiState = state.value,
                                    onClearLocalAiResults = { state.value = available },
                                    onLocalAiSearch = { query ->
                                        submitted += query
                                        state.value = available.copy(
                                            taskStatus = LocalAiTaskStatus.COMPLETED,
                                            submittedQuery = query.trim(),
                                            searchAttempted = true,
                                            resultItems = listOf(LocalAiSearchResult(photo, 0.91f)),
                                        )
                                    },
                                )
                            }
                        }
                    }
                    activity.setContentView(FrameLayout(activity).apply { addView(view) })
                }

                val screen = ComposeScreenProbe(scenario)
                screen.awaitText("Aramak istediğiniz fotoğrafı tarif edin.")
                screen.replaceInput("deniz")
                screen.awaitText("Yeni sonuçlar için")
                screen.clickText("Yerel olarak ara")
                screen.clickText(photo.displayName)
                screen.clickText("Kategorilere ekle")
                screen.clickText("Geri")
                screen.awaitText(photo.displayName)
                screen.replaceInput("dağ")
                screen.awaitText("Yeni sonuçlar için")
                screen.clickText("Yerel olarak ara")
                screen.awaitText(photo.displayName)
                screen.clickText("Sil")
                screen.awaitText("Aramak istediğiniz fotoğrafı tarif edin.")
                scenario.onActivity {
                    assertEquals(listOf("deniz", "dağ"), submitted)
                    assertEquals(listOf(photo), editedPhotos)
                }
            } finally {
                loader?.close()
            }
        }
    }
}
