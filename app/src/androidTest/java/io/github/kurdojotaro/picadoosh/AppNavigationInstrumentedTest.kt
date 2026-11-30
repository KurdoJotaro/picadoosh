package io.github.kurdojotaro.picadoosh

import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.AppDestination
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationInstrumentedTest {
    @Test
    fun diagnosticsWidgetStartsAtTopButNormalSettingsReentryRestoresScroll() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            val screen = ComposeScreenProbe(scenario)
            screen.clickText("Ayarlar")
            screen.awaitText("Yerel tanılama")
            screen.scrollVerticallyBy(800f)
            screen.awaitVerticalScroll(atTop = false)

            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            screen.awaitText("Yerel AI arama")
            screen.clickText("Ayarlar")
            screen.awaitVerticalScroll(atTop = false)

            repeat(2) { attempt ->
                if (attempt > 0) {
                    screen.scrollVerticallyBy(800f)
                    screen.awaitVerticalScroll(atTop = false)
                }
                scenario.onActivity { activity ->
                    val scenarioIntent = activity.intent
                    val intent = Intent(activity, MainActivity::class.java).apply {
                        action = ACTION_OPEN_FROM_WIDGET
                        putExtra(EXTRA_WIDGET_DESTINATION, AppDestination.SETTINGS.name)
                    }
                    InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(activity, intent)
                    // ActivityScenario matches lifecycle events using the original launch intent.
                    activity.intent = scenarioIntent
                }
                screen.awaitVerticalScroll(atTop = true)
                screen.awaitText("Ayarlar")
            }
        } finally {
            scenario.close()
        }
    }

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
            screen.awaitText("Türkçe fotoğraf araması")
            screen.scrollVerticallyBy(160f)
            screen.clickText("Model ve indeks ayarları")
            screen.awaitText("Fotoğraflar otomatik indekslenmez")
        } finally {
            scenario.close()
        }
    }

}
