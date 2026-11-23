package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStatusPresenterTest {
    @Test
    fun `minimal widget shows missing permission without private media`() {
        val text = WidgetStatusPresenter.present(
            PicadooshWidgetKind.MINIMAL,
            AppStatusSnapshot(),
            nowEpochMillis = 100,
        )

        assertEquals("Medya izni gerekli", text.status)
        assertTrue(text.detail.contains("Uygulamayı açarak"))
    }

    @Test
    fun `progress widget presents bounded percentage and no automatic action`() {
        val text = WidgetStatusPresenter.present(
            PicadooshWidgetKind.PROGRESS,
            AppStatusSnapshot(
                permissionScope = MediaPermissionScope.FULL,
                aiTaskStatus = LocalAiTaskStatus.INDEXING,
                aiProgressPercent = 45,
                updatedAtEpochMillis = 90,
            ),
            nowEpochMillis = 100,
        )

        assertTrue(text.status.contains("%45"))
        assertTrue(text.detail.contains("Otomatik çalışma kapalı"))
    }

    @Test
    fun `diagnostics widget exposes only redacted state`() {
        val text = WidgetStatusPresenter.present(
            PicadooshWidgetKind.DIAGNOSTICS,
            AppStatusSnapshot(
                permissionScope = MediaPermissionScope.FULL,
                catalogStatus = CatalogDiagnosticStatus.READY,
                modelStatus = LocalAiModelStatus.READY,
                backupStatus = BackupDiagnosticStatus.RESTORED,
                updatedAtEpochMillis = 1,
            ),
            nowEpochMillis = 31 * 60 * 1000L,
        )
        val combined = "${text.status} ${text.detail}".lowercase()

        assertTrue(combined.contains("son durum güncel olmayabilir"))
        assertTrue(combined.contains("tam"))
        assertTrue(combined.contains("geri yükleme"))
    }
}
