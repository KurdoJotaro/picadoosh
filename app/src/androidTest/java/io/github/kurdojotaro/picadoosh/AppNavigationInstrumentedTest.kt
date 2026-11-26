package io.github.kurdojotaro.picadoosh

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationInstrumentedTest {
    @Test
    fun routesRestoreSmallStateAndBackReturnsToGalleryWithoutMediaAccess() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            val screen = ComposeScreenProbe(scenario)
            screen.awaitText("Galeri")
            screen.clickText("Kategoriler")
            screen.awaitText("Kategori içeriği için erişilebilir medya kataloğunu yükleyin")

            scenario.recreate()
            screen.awaitText("Kategori içeriği için erişilebilir medya kataloğunu yükleyin")
            scenario.onActivity { activity -> activity.onBackPressedDispatcher.onBackPressed() }
            screen.awaitText("Yerel AI arama")

            screen.clickText("Kişiler")
            screen.awaitText("Yüz modeli ve kişi kümeleri")
            screen.clickText("Yerel AI aramayı aç")
            screen.awaitText("Fotoğraflar otomatik indekslenmez")
        } finally {
            scenario.close()
        }
    }

}
