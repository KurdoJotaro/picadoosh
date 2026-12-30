package io.github.kurdojotaro.picadoosh

import android.content.Context
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord
import io.github.kurdojotaro.picadoosh.core.storage.MoveJournalSnapshotResult
import io.github.kurdojotaro.picadoosh.core.storage.MoveJournalSnapshotService
import io.github.kurdojotaro.picadoosh.core.storage.SQLiteMoveJournalStore
import io.github.kurdojotaro.picadoosh.core.storage.SQLiteUserCategoryStore

internal fun moveHistoryForBackup(context: Context, categories: SQLiteUserCategoryStore):
    (Long, String) -> List<MetadataBackupRecord>? {
    val appContext = context.applicationContext
    return read@{ timestamp, installationId ->
        val archived = categories.readArchivedMoveHistory() ?: return@read null
        val live = SQLiteMoveJournalStore(appContext).use { journal ->
            MoveJournalSnapshotService(journal).createSnapshot(timestamp, installationId)
                as? MoveJournalSnapshotResult.Success
        } ?: return@read null
        val liveRecords = live.snapshot.records
        val liveIds = liveRecords.mapTo(hashSetOf()) { it.entityId }
        liveRecords + archived.filterNot { it.entityId in liveIds }
    }
}
