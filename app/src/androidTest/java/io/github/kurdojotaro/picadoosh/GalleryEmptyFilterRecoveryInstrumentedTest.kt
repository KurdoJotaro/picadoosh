package io.github.kurdojotaro.picadoosh

import android.widget.FrameLayout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionChange
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.ui.GalleryScreen
import io.github.kurdojotaro.picadoosh.ui.theme.PicadooshTheme
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GalleryEmptyFilterRecoveryInstrumentedTest {
    @Test
    fun emptyVideoFilterKeepsRecoveryControlsVisible() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val loader = mutableStateOf<MediaThumbnailLoader?>(null)
        try {
            scenario.onActivity { activity ->
                val currentFilter = mutableStateOf(MediaCatalogFilter.VIDEOS)
                val thumbnailLoader = MediaThumbnailLoader(activity.contentResolver)
                loader.value = thumbnailLoader
                val composeView = ComposeView(activity)
                composeView.setContent {
                    PicadooshTheme {
                        GalleryScreen(
                            permission = MediaPermissionSnapshot(
                                fullImageAccess = true,
                                fullVideoAccess = true,
                            ),
                            permissionChange = MediaPermissionChange.UNCHANGED,
                            catalogResult = MediaCatalogResult.Available(emptyList()),
                            catalogLoading = false,
                            catalogFilter = currentFilter.value,
                            selectedItem = null,
                            thumbnailLoader = thumbnailLoader,
                            onRequestPermission = {},
                            onRefreshCatalog = {},
                            onCatalogQueryChange = { _, filter -> currentFilter.value = filter },
                            onSelectItem = {},
                            onCloseViewer = {},
                        )
                    }
                }
                activity.setContentView(FrameLayout(activity).apply { addView(composeView) })
            }

            val screen = ComposeScreenProbe(scenario)
            screen.awaitText("Bu filtrede erişilebilir medya yok.")
            screen.awaitText("Erişilebilir medyayı tara")
            screen.clickText("Tümü")
            screen.awaitText("Erişilebilir medya koleksiyonu boş.")
            screen.clickText("Fotoğraf")
            screen.awaitText("Bu filtrede erişilebilir medya yok.")
        } finally {
            scenario.close()
            loader.value?.close()
        }
    }

}
