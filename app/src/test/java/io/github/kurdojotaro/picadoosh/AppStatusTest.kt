package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogVolumeRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionScope
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStatusTest {
    @Test
    fun `not-run states remain distinct from failures`() {
        val snapshot = buildAppStatusSnapshot(
            permission = MediaPermissionSnapshot(),
            catalogResult = null,
            catalogLoading = false,
            localAiState = LocalAiSearchUiState(),
            backupState = BackupUiState(),
        )

        assertEquals(MediaPermissionScope.NONE, snapshot.permissionScope)
        assertEquals(CatalogDiagnosticStatus.NOT_RUN, snapshot.catalogStatus)
        assertEquals(BackupDiagnosticStatus.NOT_RUN, snapshot.backupStatus)
        assertNull(snapshot.catalogTotalCount)
    }

    @Test
    fun `paged catalog and AI progress are represented without media identity`() {
        val snapshot = buildAppStatusSnapshot(
            permission = MediaPermissionSnapshot(fullImageAccess = true, fullVideoAccess = true),
            catalogResult = MediaCatalogResult.Available(
                items = listOf(item(4)),
                nextPageToken = io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogPageToken(
                    streamPositions = emptyList(),
                    volumeRevisions = listOf(MediaCatalogVolumeRevision("external_primary", "v1", 1)),
                ),
                totalCount = 601,
            ),
            catalogLoading = false,
            localAiState = LocalAiSearchUiState(
                modelStatus = LocalAiModelStatus.READY,
                taskStatus = LocalAiTaskStatus.INDEXING,
                completed = 25,
                total = 100,
                indexedCount = 220,
            ),
            backupState = BackupUiState(phase = BackupPhase.EXPORT_SUCCEEDED),
        )

        assertEquals(MediaPermissionScope.FULL, snapshot.permissionScope)
        assertEquals(CatalogDiagnosticStatus.PARTIAL_WINDOW, snapshot.catalogStatus)
        assertEquals(1, snapshot.catalogLoadedCount)
        assertEquals(601, snapshot.catalogTotalCount)
        assertEquals(25, snapshot.aiProgressPercent)
        assertEquals(220, snapshot.indexedCount)
    }

    @Test
    fun `redacted report contains no media path URI or secret field`() {
        val lines = DiagnosticReportPresenter.lines(
            AppStatusSnapshot(
                permissionScope = MediaPermissionScope.SELECTED,
                catalogStatus = CatalogDiagnosticStatus.REFRESH_REQUIRED,
                indexedCount = 12,
                backupStatus = BackupDiagnosticStatus.VERIFIED,
            ),
            listOf(DiagnosticEvent(10, DiagnosticEventCode.PERMISSION_CHANGED)),
        )
        val report = lines.joinToString("\n").lowercase()

        assertTrue(report.contains("ağ gönderimi: kapalı"))
        assertFalse(report.contains("content://"))
        assertFalse(report.contains("pictures/"))
        assertFalse(report.contains("password"))
        assertFalse(report.contains("sha-256"))
    }

    @Test
    fun `same redacted state ignores only update timestamp`() {
        val first = AppStatusSnapshot(indexedCount = 9, updatedAtEpochMillis = 10)
        val second = AppStatusSnapshot(indexedCount = 9, updatedAtEpochMillis = 99)
        val changed = AppStatusSnapshot(indexedCount = 10, updatedAtEpochMillis = 99)

        assertTrue(first.sameRedactedState(second))
        assertFalse(first.sameRedactedState(changed))
    }

    @Test
    fun `large indexing publishes at percentage boundaries instead of every item`() {
        val previous = AppStatusSnapshot(
            aiTaskStatus = LocalAiTaskStatus.INDEXING,
            aiProgressPercent = 4,
            indexedCount = 410,
        )

        val samePercent = coalesceHighFrequencyStatus(
            previous = previous,
            candidate = previous.copy(indexedCount = 411),
        )
        val nextPercent = coalesceHighFrequencyStatus(
            previous = previous,
            candidate = previous.copy(aiProgressPercent = 5, indexedCount = 500),
        )

        assertEquals(410, samePercent.indexedCount)
        assertEquals(500, nextPercent.indexedCount)
    }

    private fun item(id: Long) = MediaCatalogItem(
        mediaStoreId = id,
        volumeName = "external_primary",
        contentUri = "content://fixture/$id",
        kind = MediaKind.IMAGE,
        displayName = "synthetic.jpg",
        mimeType = "image/jpeg",
        sizeBytes = 12,
        modifiedEpochSeconds = 30,
    )
}
