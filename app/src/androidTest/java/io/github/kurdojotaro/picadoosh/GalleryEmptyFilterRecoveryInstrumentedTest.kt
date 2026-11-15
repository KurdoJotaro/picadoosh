package io.github.kurdojotaro.picadoosh

import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionChange
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.ui.GalleryScreen
import io.github.kurdojotaro.picadoosh.ui.theme.PicadooshTheme
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GalleryEmptyFilterRecoveryInstrumentedTest {
    @Test
    fun emptyVideoFilterKeepsRecoveryControlsVisible() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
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

            val automation = instrumentation.uiAutomation
            awaitVisibleText(automation, "Bu filtrede erişilebilir medya yok.")
            awaitVisibleText(automation, "Erişilebilir medyayı tara")
            clickVisibleText(automation, "Tümü")
            awaitVisibleText(automation, "Erişilebilir medya koleksiyonu boş.")
            clickVisibleText(automation, "Fotoğraf")
            awaitVisibleText(automation, "Bu filtrede erişilebilir medya yok.")
        } finally {
            scenario.close()
            loader.value?.close()
        }
    }

    private fun clickVisibleText(automation: android.app.UiAutomation, text: String) {
        val node = awaitVisibleText(automation, text)
        var current: AccessibilityNodeInfo? = node
        while (current != null && !current.isClickable) current = current.parent
        assertNotNull("No clickable Compose node found for $text", current)
        assertTrue(current!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    @Suppress("DEPRECATION")
    private fun awaitVisibleText(
        automation: android.app.UiAutomation,
        text: String,
    ): AccessibilityNodeInfo {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (System.nanoTime() < deadline) {
            val root = automation.rootInActiveWindow
            val match = root?.findAccessibilityNodeInfosByText(text)
                .orEmpty()
                .firstOrNull { it.isVisibleToUser }
            if (match != null) return match
            root?.recycle()
            Thread.sleep(100)
        }
        throw AssertionError("Compose screen did not expose visible text: $text")
    }
}
