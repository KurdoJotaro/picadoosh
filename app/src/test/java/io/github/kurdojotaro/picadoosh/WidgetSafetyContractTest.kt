package io.github.kurdojotaro.picadoosh

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSafetyContractTest {
    @Test
    fun `release manifest declares three non-exported widget providers without new permissions`() {
        val appRoot = findAppRoot()
        val manifest = appRoot.resolve("src/main/AndroidManifest.xml").readText()

        assertTrue(manifest.contains("MinimalPicadooshWidgetProvider"))
        assertTrue(manifest.contains("ProgressPicadooshWidgetProvider"))
        assertTrue(manifest.contains("DiagnosticsPicadooshWidgetProvider"))
        assertEqualsCount(3, manifest, "android.appwidget.action.APPWIDGET_UPDATE")
        listOf(
            "MinimalPicadooshWidgetProvider",
            "ProgressPicadooshWidgetProvider",
            "DiagnosticsPicadooshWidgetProvider",
        ).forEach { provider ->
            assertTrue(
                manifest.contains(
                    "android:name=\".$provider\"\r\n            android:exported=\"false\"",
                ) || manifest.contains(
                    "android:name=\".$provider\"\n            android:exported=\"false\"",
                ),
            )
        }
        assertTrue(manifest.contains("AutomaticBackupJobService"))
        assertTrue(manifest.contains("android:permission=\"android.permission.BIND_JOB_SERVICE\""))
        assertFalse(manifest.contains("android.permission.INTERNET"))
        assertFalse(manifest.contains("MANAGE_EXTERNAL_STORAGE"))
        assertFalse(manifest.contains("android.permission.RECEIVE_BOOT_COMPLETED"))
    }

    @Test
    fun `widget implementation cannot mutate media or start background work`() {
        val source = findAppRoot()
            .resolve("src/main/java/io/github/kurdojotaro/picadoosh/PicadooshWidgets.kt")
            .readText()

        listOf(
            "ContentResolver",
            "MediaStore",
            "createWriteRequest",
            "createDeleteRequest",
            "createTrashRequest",
            "startService",
            "JobScheduler",
            "WorkManager",
        ).forEach { forbidden -> assertFalse("Found $forbidden", source.contains(forbidden)) }
        assertTrue(source.contains("PendingIntent.getActivity"))
        assertTrue(source.contains("MainActivity::class.java"))
    }

    private fun assertEqualsCount(expected: Int, source: String, token: String) {
        assertTrue("Expected $expected occurrences of $token", source.windowed(token.length).count { it == token } == expected)
    }

    private fun findAppRoot(): File {
        val workingDirectory = File(checkNotNull(System.getProperty("user.dir"))).canonicalFile
        return generateSequence(workingDirectory) { it.parentFile }
            .mapNotNull { directory ->
                when {
                    directory.resolve("src/main/AndroidManifest.xml").isFile -> directory
                    directory.resolve("app/src/main/AndroidManifest.xml").isFile -> directory.resolve("app")
                    else -> null
                }
            }
            .firstOrNull()
            ?: error("Unable to locate the app module source tree")
    }
}
