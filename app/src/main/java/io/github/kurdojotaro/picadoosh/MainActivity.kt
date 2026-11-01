package io.github.kurdojotaro.picadoosh

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import io.github.kurdojotaro.picadoosh.core.contracts.AppDestination
import io.github.kurdojotaro.picadoosh.core.contracts.AppLaunchContract
import io.github.kurdojotaro.picadoosh.ui.GalleryEmptyScreen
import io.github.kurdojotaro.picadoosh.ui.theme.PicadooshTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PicadooshTheme {
                when (AppLaunchContract.initialDestination) {
                    AppDestination.GALLERY -> GalleryEmptyScreen()
                }
            }
        }
    }
}
