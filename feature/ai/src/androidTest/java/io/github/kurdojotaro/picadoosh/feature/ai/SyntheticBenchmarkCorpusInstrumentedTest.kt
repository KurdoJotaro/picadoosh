package io.github.kurdojotaro.picadoosh.feature.ai

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyntheticBenchmarkCorpusInstrumentedTest {
    @Test
    fun corpusIsControlledCompleteAndRenderOnly() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val sceneRows = instrumentation.context.assets.open("M0-04_BENCHMARK_SCENES.tsv")
            .bufferedReader().useLines { lines -> lines.drop(1).filter(String::isNotBlank).toList() }
        val queryRows = instrumentation.context.assets.open("M0-04_BENCHMARK_QUERIES.tsv")
            .bufferedReader().useLines { lines -> lines.drop(1).filter(String::isNotBlank).toList() }
        assertEquals(36, sceneRows.size)
        assertEquals(60, queryRows.size)
        assertTrue(queryRows.all { it.substringAfterLast('\t') == "GOLD_DEFINED" })

        val output = File(instrumentation.targetContext.cacheDir, "m0-04-synthetic-benchmark")
        check(!output.exists() || output.deleteRecursively())
        check(output.mkdirs())
        val renderer = SyntheticBenchmarkSceneRenderer()
        sceneRows.forEach { row ->
            val sceneId = row.substringBefore('\t')
            val image = File(output, "$sceneId.jpg")
            renderer.render(sceneId, image)
            assertTrue("$sceneId was not rendered", image.length() > 1_000)
        }
        assertEquals(36, output.listFiles()?.size)
        assertTrue(output.deleteRecursively())
    }
}
