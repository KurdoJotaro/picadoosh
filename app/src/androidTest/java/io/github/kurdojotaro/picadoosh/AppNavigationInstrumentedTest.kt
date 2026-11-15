package io.github.kurdojotaro.picadoosh

import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationInstrumentedTest {
    @Test
    fun routesRestoreSmallStateAndBackReturnsToGalleryWithoutMediaAccess() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            val automation = instrumentation.uiAutomation
            awaitVisibleText(automation, "Galeri")
            clickVisibleText(automation, "Kategoriler")
            awaitVisibleText(automation, "Kategori içeriği için erişilebilir medya kataloğunu yükleyin")

            scenario.recreate()
            awaitVisibleText(automation, "Kategori içeriği için erişilebilir medya kataloğunu yükleyin")
            scenario.onActivity { activity -> activity.onBackPressedDispatcher.onBackPressed() }
            awaitVisibleText(automation, "Yerel AI arama")

            clickVisibleText(automation, "Kişiler")
            awaitVisibleText(automation, "Yüz modeli ve kişi kümeleri")
            clickVisibleText(automation, "Yerel AI aramayı aç")
            awaitVisibleText(automation, "Fotoğraflar otomatik indekslenmez")
        } finally {
            scenario.close()
        }
    }

    private fun clickVisibleText(automation: android.app.UiAutomation, text: String) {
        val node = awaitVisibleText(automation, text)
        var current: AccessibilityNodeInfo? = node
        while (current != null && !current.isClickable) current = current.parent
        assertNotNull("No clickable node found for $text", current)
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
            root?.findAccessibilityNodeInfosByText(text)
                .orEmpty()
                .firstOrNull { it.isVisibleToUser }
                ?.let { return it }
            root?.recycle()
            Thread.sleep(100)
        }
        throw AssertionError("Visible text not found: $text")
    }
}
