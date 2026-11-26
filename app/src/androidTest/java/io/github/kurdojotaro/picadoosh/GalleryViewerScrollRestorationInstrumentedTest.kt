package io.github.kurdojotaro.picadoosh

import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogSort
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionChange
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.ui.GalleryScreen
import io.github.kurdojotaro.picadoosh.ui.theme.PicadooshTheme
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GalleryViewerScrollRestorationInstrumentedTest {
    @Test
    fun narrowGalleryWithLargeArchiveKeepsSortVisibleAndReachesLastItem() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val gridStateRef = AtomicReference<LazyGridState>()
        val loaderRef = AtomicReference<MediaThumbnailLoader>()
        val items = (11_801L..12_000L).map(::item)
        try {
            scenario.onActivity { activity ->
                val loader = MediaThumbnailLoader(activity.contentResolver)
                loaderRef.set(loader)
                val composeView = ComposeView(activity)
                composeView.setContent {
                    PicadooshTheme {
                        val density = LocalDensity.current
                        CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                            Box {
                                val gridState = rememberLazyGridState()
                                gridStateRef.set(gridState)
                                GalleryScreen(
                                    modifier = Modifier.size(width = 320.dp, height = 580.dp),
                                    permission = MediaPermissionSnapshot(fullImageAccess = true),
                                    permissionChange = MediaPermissionChange.SCOPE_CHANGED,
                                    catalogResult = MediaCatalogResult.Available(
                                        items = items,
                                        previousPageToken = MediaCatalogPageToken(emptyList(), emptyList()),
                                        totalCount = 12_000,
                                        loadedStartIndex = 11_800,
                                    ),
                                    catalogLoading = false,
                                    catalogJump = CatalogJump.END,
                                    catalogJumpSequence = 1,
                                    selectedItem = null,
                                    thumbnailLoader = loader,
                                    onRequestPermission = {},
                                    onRefreshCatalog = {},
                                    onSelectItem = {},
                                    onCloseViewer = {},
                                    gridState = gridState,
                                )
                            }
                        }
                    }
                }
                activity.setContentView(FrameLayout(activity).apply { addView(composeView) })
            }

            val screen = ComposeScreenProbe(scenario)
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            screen.awaitText(context.getString(R.string.gallery_sort_newest))
            var measured = "grid not composed"
            awaitCondition("usable grid viewport at the true end", details = { measured }) {
                var atEnd = false
                scenario.onActivity {
                    val state = gridStateRef.get() ?: return@onActivity
                    val density = Density(it)
                    val width = with(density) { 320.dp.roundToPx() }
                    val minHeight = with(density) { 144.dp.roundToPx() }
                    val lastVisible = state.layoutInfo.visibleItemsInfo.any { entry ->
                        entry.key == items.last().catalogStableKey()
                    }
                    measured = "viewport=${state.layoutInfo.viewportSize}, width=$width, " +
                        "minHeight=$minHeight, canScrollForward=${state.canScrollForward}, lastVisible=$lastVisible"
                    atEnd = !state.canScrollForward &&
                        state.layoutInfo.viewportSize.width == width &&
                        state.layoutInfo.viewportSize.height >= minHeight &&
                        lastVisible
                }
                atEnd
            }
        } finally {
            scenario.close()
            loaderRef.get()?.close()
        }
    }

    @Test
    fun viewerBackDoesNotReplayConsumedStartJumpOrLoseDeepGridPosition() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val selectedItem = mutableStateOf<MediaCatalogItem?>(null)
        val widgetScrollRequest = mutableStateOf<Long?>(null)
        val requestDeepScroll = mutableStateOf(false)
        val deepScrollCompleted = mutableStateOf(false)
        val composedSelection = AtomicReference<MediaCatalogItem?>()
        val gridStateRef = AtomicReference<LazyGridState>()
        val loaderRef = AtomicReference<MediaThumbnailLoader>()
        val items = (1L..611L).map(::item)

        try {
            scenario.onActivity { activity ->
                val thumbnailLoader = MediaThumbnailLoader(activity.contentResolver)
                loaderRef.set(thumbnailLoader)
                val composeView = ComposeView(activity)
                composeView.setContent {
                    PicadooshTheme {
                        val gridState = rememberLazyGridState()
                        gridStateRef.set(gridState)
                        LaunchedEffect(requestDeepScroll.value) {
                            if (requestDeepScroll.value) {
                                gridState.scrollToItem(DEEP_ITEM_INDEX, DEEP_SCROLL_OFFSET)
                                deepScrollCompleted.value = true
                            }
                        }
                        val selection = selectedItem.value
                        GalleryScreen(
                            permission = MediaPermissionSnapshot(fullImageAccess = true),
                            permissionChange = MediaPermissionChange.UNCHANGED,
                            catalogResult = MediaCatalogResult.Available(
                                items = items,
                                totalCount = items.size,
                            ),
                            catalogLoading = false,
                            catalogSort = MediaCatalogSort.NEWEST_FIRST,
                            catalogFilter = MediaCatalogFilter.IMAGES,
                            catalogJump = CatalogJump.START,
                            catalogJumpSequence = 1,
                            selectedItem = selection,
                            thumbnailLoader = thumbnailLoader,
                            onRequestPermission = {},
                            onRefreshCatalog = {},
                            onSelectItem = { selectedItem.value = it },
                            onCloseViewer = { selectedItem.value = null },
                            gridState = gridState,
                            widgetScrollRequest = widgetScrollRequest.value,
                            onWidgetScrollApplied = { widgetScrollRequest.value = null },
                        )
                        SideEffect { composedSelection.set(selection) }
                    }
                }
                activity.setContentView(FrameLayout(activity).apply { addView(composeView) })
            }

            instrumentation.waitForIdleSync()
            scenario.onActivity { requestDeepScroll.value = true }
            awaitCondition("deep catalog scroll") {
                deepScrollCompleted.value && readPosition(scenario, gridStateRef).index > 500
            }
            val beforeViewer = readPosition(scenario, gridStateRef)

            scenario.onActivity { selectedItem.value = items[DEEP_ITEM_INDEX] }
            awaitCondition("viewer composition") { composedSelection.get() == items[DEEP_ITEM_INDEX] }
            instrumentation.waitForIdleSync()

            scenario.onActivity { activity -> activity.onBackPressedDispatcher.onBackPressed() }
            awaitCondition("viewer close") { selectedItem.value == null }
            instrumentation.waitForIdleSync()
            val afterViewer = readPosition(scenario, gridStateRef)

            assertTrue("Expected a position beyond the 600-record boundary", beforeViewer.index > 500)
            assertEquals(beforeViewer, afterViewer)

            scenario.onActivity { widgetScrollRequest.value = 1L }
            awaitCondition("widget scrolls the gallery to the top") {
                readPosition(scenario, gridStateRef) == GridPosition(0, 0)
            }
        } finally {
            scenario.close()
            loaderRef.get()?.close()
        }
    }

    private fun readPosition(
        scenario: ActivityScenario<MainActivity>,
        stateRef: AtomicReference<LazyGridState>,
    ): GridPosition {
        var result: GridPosition? = null
        scenario.onActivity {
            val state = stateRef.get()
            result = GridPosition(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
        }
        return checkNotNull(result)
    }

    private fun awaitCondition(label: String, details: () -> String = { "" }, condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (System.nanoTime() < deadline) {
            if (condition()) return
            Thread.sleep(100)
        }
        throw AssertionError(listOf("Timed out waiting for $label", details()).filter(String::isNotBlank).joinToString(". "))
    }

    private data class GridPosition(val index: Int, val offset: Int)

    private companion object {
        const val DEEP_ITEM_INDEX = 603
        const val DEEP_SCROLL_OFFSET = 19

        fun item(id: Long) = MediaCatalogItem(
            mediaStoreId = id,
            volumeName = "external_primary",
            contentUri = "content://synthetic/images/$id",
            kind = MediaKind.IMAGE,
            displayName = "synthetic-$id.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 128,
            modifiedEpochSeconds = id,
        )
    }
}
