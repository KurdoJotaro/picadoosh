package io.github.kurdojotaro.picadoosh

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionScope
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppStatusWidgetInstrumentedTest {
    private lateinit var context: Context
    private lateinit var preferenceName: String

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        preferenceName = "dev04c-test-${System.nanoTime()}"
    }

    @After
    fun tearDown() {
        context.deleteSharedPreferences(preferenceName)
    }

    @Test
    fun redactedStatusPersistsAndAllWidgetLayoutsRender() {
        val store = AppStatusStore(
            context = context,
            preferenceName = preferenceName,
            now = { 1234L },
            notifyWidgets = {},
        )
        val expected = AppStatusSnapshot(
            permissionScope = MediaPermissionScope.FULL,
            catalogStatus = CatalogDiagnosticStatus.PARTIAL_WINDOW,
            catalogLoadedCount = 200,
            catalogTotalCount = 601,
            modelStatus = LocalAiModelStatus.READY,
            aiTaskStatus = LocalAiTaskStatus.INDEXING,
            aiProgressPercent = 40,
            indexedCount = 250,
            backupStatus = BackupDiagnosticStatus.VERIFIED,
        )

        val published = store.publish(expected)
        val restored = AppStatusStore(
            context = context,
            preferenceName = preferenceName,
            notifyWidgets = {},
        ).read()

        assertEquals(1234L, published.updatedAtEpochMillis)
        assertEquals(published, restored)
        assertTrue(store.recentEvents().isNotEmpty())
        PicadooshWidgetKind.entries.forEach { kind ->
            assertEquals(
                kind.layoutId,
                PicadooshWidgetViews.create(context, kind, restored, nowEpochMillis = 1235L).layoutId,
            )
        }
    }

    @Test
    fun malformedStoredValuesFailClosedToSafeDefaults() {
        context.getSharedPreferences(preferenceName, Context.MODE_PRIVATE)
            .edit()
            .putString("permission", "UNKNOWN_SCOPE")
            .putString("catalog", "UNKNOWN_CATALOG")
            .putInt("catalog_loaded", 12)
            .putInt("catalog_total", 2)
            .putInt("ai_progress", 999)
            .putInt("indexed_count", -4)
            .putString("events", "private/path\n-1,PERMISSION_CHANGED\n9,UNKNOWN")
            .commit()

        val store = AppStatusStore(context, preferenceName, notifyWidgets = {})
        val restored = store.read()

        assertEquals(MediaPermissionScope.NONE, restored.permissionScope)
        assertEquals(CatalogDiagnosticStatus.NOT_RUN, restored.catalogStatus)
        assertEquals(12, restored.catalogLoadedCount)
        assertEquals(12, restored.catalogTotalCount)
        assertEquals(100, restored.aiProgressPercent)
        assertEquals(0, restored.indexedCount)
        assertTrue(store.recentEvents().isEmpty())
    }
}
