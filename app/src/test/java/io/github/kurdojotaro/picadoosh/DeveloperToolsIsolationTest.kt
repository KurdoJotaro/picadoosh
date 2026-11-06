package io.github.kurdojotaro.picadoosh

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeveloperToolsIsolationTest {
    @Test
    fun syntheticMoveUiAndControllerAreOnlyInTheDebugSourceSet() {
        val appRoot = findAppRoot()
        val mainManifest = appRoot.resolve("src/main/AndroidManifest.xml").readText()
        val debugManifest = appRoot.resolve("src/debug/AndroidManifest.xml").readText()
        val mainGallery = appRoot.resolve(
            "src/main/java/io/github/kurdojotaro/picadoosh/ui/GalleryScreen.kt",
        ).readText()
        val mainNavigation = appRoot.resolve(
            "src/main/java/io/github/kurdojotaro/picadoosh/ui/PicadooshApp.kt",
        ).readText()

        assertFalse(mainManifest.contains("DeveloperToolsActivity"))
        assertTrue(debugManifest.contains("DeveloperToolsActivity"))
        assertTrue(
            appRoot.resolve("src/debug/java/io/github/kurdojotaro/picadoosh/DeveloperToolsActivity.kt")
                .isFile,
        )
        assertTrue(
            appRoot.resolve(
                "src/debug/java/io/github/kurdojotaro/picadoosh/SyntheticMoveExperimentController.kt",
            ).isFile,
        )
        assertFalse(
            appRoot.resolve(
                "src/main/java/io/github/kurdojotaro/picadoosh/SyntheticMoveExperimentController.kt",
            ).exists(),
        )
        assertFalse(mainGallery.contains("SyntheticMoveExperiment"))
        assertFalse(mainGallery.contains("M0–02 test araçları"))
        assertFalse(mainNavigation.contains("DeveloperToolsActivity"))
        assertFalse(mainNavigation.contains("SyntheticMoveExperiment"))
    }

    private fun findAppRoot(): File {
        val workingDirectory = File(checkNotNull(System.getProperty("user.dir"))).canonicalFile
        return generateSequence(workingDirectory) { it.parentFile }
            .mapNotNull { directory ->
                when {
                    directory.resolve("src/main/AndroidManifest.xml").isFile -> directory
                    directory.resolve("app/src/main/AndroidManifest.xml").isFile ->
                        directory.resolve("app")
                    else -> null
                }
            }
            .firstOrNull()
            ?: error("Unable to locate the app module source tree")
    }
}
