package io.github.kurdojotaro.picadoosh

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryLayoutPolicyTest {
    @Test
    fun expandedAiControlsCannotConsumeTheResultViewport() {
        val screenHeight = 600.dp

        val header = GalleryLayoutPolicy.maxHeaderHeight(screenHeight, localAiExpanded = true)

        assertTrue(screenHeight - header >= 348.dp)
    }

    @Test
    fun collapsedAiControlsLeaveMostHeightForTheNormalGalleryGrid() {
        val screenHeight = 600.dp

        val header = GalleryLayoutPolicy.maxHeaderHeight(screenHeight, localAiExpanded = false)

        assertTrue(screenHeight - header >= 396.dp)
    }
}
