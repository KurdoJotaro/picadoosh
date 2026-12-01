package io.github.kurdojotaro.picadoosh

import android.widget.FrameLayout
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionChange
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.ui.GalleryExperience
import io.github.kurdojotaro.picadoosh.ui.GalleryScreen
import io.github.kurdojotaro.picadoosh.ui.theme.PicadooshTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.ArrayDeque
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class ProductCompletion02InstrumentedTest {
    @Test
    fun savedFiltersAndScanScopePersistInIsolatedPreferences() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val name = "pc02-test-${System.nanoTime()}"
                val first = ProductPreferenceStore(activity, name)
                val criteria = GalleryFilterCriteria(
                    dateFilter = GalleryDateFilter.LAST_30_DAYS,
                    sourceKeys = setOf("source-a"),
                    categoryIds = setOf("category-a"),
                )
                first.saveActiveCriteria(criteria)
                first.saveSavedFilters(listOf(SavedGalleryFilter("id", "Son ay", criteria)))
                first.saveScanScope(AiScanScope(setOf("source-b")))

                val reopened = ProductPreferenceStore(activity, name)
                assertEquals(criteria, reopened.loadActiveCriteria())
                assertEquals("Son ay", reopened.loadSavedFilters().single().name)
                assertEquals(setOf("source-b"), reopened.loadScanScope().excludedSourceKeys)
                activity.getSharedPreferences(name, 0).edit().clear().commit()
            }
        }
    }

    @Test
    fun galleryFilterAndSmartScopeDialogsPublishExplicitChoices() {
        val criteria = mutableStateOf(GalleryFilterCriteria())
        val scope = mutableStateOf(AiScanScope())
        val experience = mutableStateOf(GalleryExperience.GALLERY)
        var loader: MediaThumbnailLoader? = null
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                scenario.onActivity { activity ->
                    val thumbnailLoader = MediaThumbnailLoader(activity.contentResolver)
                    loader = thumbnailLoader
                    val source = SourceFolderOption("source-a", "Pictures/Test", 12, 12)
                    val view = ComposeView(activity).apply {
                        setContent {
                            PicadooshTheme {
                                GalleryScreen(
                                    permission = MediaPermissionSnapshot(fullImageAccess = true),
                                    permissionChange = MediaPermissionChange.UNCHANGED,
                                    catalogResult = MediaCatalogResult.Available(emptyList()),
                                    catalogLoading = false,
                                    selectedItem = null,
                                    thumbnailLoader = thumbnailLoader,
                                    onRequestPermission = {},
                                    onRefreshCatalog = {},
                                    onSelectItem = {},
                                    onCloseViewer = {},
                                    filterUiState = GalleryFilterUiState(criteria = criteria.value, sources = listOf(source)),
                                    onApplyGalleryFilter = { criteria.value = it },
                                    experience = experience.value,
                                    scanScopeState = AiScanScopeUiState(scope = scope.value, sources = listOf(source), candidateCount = 12),
                                    onUpdateScanScope = { scope.value = it },
                                )
                            }
                        }
                    }
                    activity.setContentView(FrameLayout(activity).apply { addView(view) })
                }
                val screen = ComposeScreenProbe(scenario)
                screen.clickText("Birleşik filtreler")
                clickAccessibilityText("Son 7 gün")
                clickAccessibilityText("Uygula")
                screen.awaitText("Son 7 gün")
                scenario.onActivity { experience.value = GalleryExperience.LOCAL_AI }
                screen.clickText("Model ve indeks ayarları")
                screen.scrollVerticallyBy(1_000f)
                screen.clickText("AI tarama kapsamını seç")
                clickAccessibilityText("Pictures/Test (12)")
                clickAccessibilityText("Kapsamı kaydet")
                scenario.onActivity {
                    assertEquals(GalleryDateFilter.LAST_7_DAYS, criteria.value.dateFilter)
                    assertEquals(setOf("source-a"), scope.value.excludedSourceKeys)
                }
            } finally {
                loader?.close()
            }
        }
    }

    private fun clickAccessibilityText(text: String) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (System.nanoTime() < deadline) {
            val root = automation.rootInActiveWindow
            if (root != null) {
                val queue = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
                while (queue.isNotEmpty()) {
                    val node = queue.removeFirst()
                    repeat(node.childCount) { index -> node.getChild(index)?.let(queue::add) }
                    if (node.text?.toString()?.contains(text) == true) {
                        var clickable: AccessibilityNodeInfo? = node
                        while (clickable != null && !clickable.isClickable) clickable = clickable.parent
                        if (clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return
                    }
                }
            }
            Thread.sleep(100)
        }
        throw AssertionError("Accessibility action not found: $text")
    }
}
