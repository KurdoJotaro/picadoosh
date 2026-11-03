package io.github.kurdojotaro.picadoosh

import androidx.compose.ui.unit.Dp

/** Keeps a stable viewport for media results while allowing a long control header to scroll. */
internal object GalleryLayoutPolicy {
    fun maxHeaderHeight(availableHeight: Dp, localAiExpanded: Boolean): Dp =
        availableHeight * if (localAiExpanded) LOCAL_AI_HEADER_FRACTION else GALLERY_HEADER_FRACTION

    private const val LOCAL_AI_HEADER_FRACTION = 0.42f
    private const val GALLERY_HEADER_FRACTION = 0.34f
}
