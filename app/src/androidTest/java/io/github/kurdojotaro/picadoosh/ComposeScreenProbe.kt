package io.github.kurdojotaro.picadoosh

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario
import java.util.concurrent.TimeUnit

/** Reads the Activity's own Compose tree without depending on the active accessibility window. */
internal class ComposeScreenProbe(private val scenario: ActivityScenario<MainActivity>) {
    fun awaitText(text: String) = awaitNode(text) { true }

    fun clickText(text: String) = awaitNode(text) { node ->
        val action = generateSequence(node) { it.parent }
            .firstNotNullOfOrNull { it.config.getOrNull(SemanticsActions.OnClick)?.action }
            ?: return@awaitNode false
        check(action()) { "Compose action for '$text' was not handled" }
        true
    }

    private fun awaitNode(text: String, onMatch: (SemanticsNode) -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (System.nanoTime() < deadline) {
            var matched = false
            scenario.onActivity { activity ->
                val nodes = findComposeRoot(activity.window.decorView)?.semanticsOwner
                    ?.getAllSemanticsNodes(mergingEnabled = false).orEmpty()
                matched = nodes.any { node ->
                    node.layoutInfo.isPlaced && !node.boundsInRoot.isEmpty &&
                        node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                            .any { it.text.contains(text) } && onMatch(node)
                }
            }
            if (matched) return
            Thread.sleep(100)
        }
        throw AssertionError("Compose text/action not found: $text")
    }

    private fun findComposeRoot(view: View): RootForTest? {
        if (view is RootForTest) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findComposeRoot(view.getChildAt(index))?.let { return it }
            }
        }
        return null
    }
}
