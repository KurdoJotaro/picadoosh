package io.github.kurdojotaro.picadoosh.core.storage

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import io.github.kurdojotaro.picadoosh.core.contracts.CorruptMoveJournalRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaStoreVolumeSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreListResult
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreWriteResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveFailureReason
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveCheckEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveEvidenceOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveFingerprintVerification
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemPhase
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecordValidator
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalAtomicRestoreResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalAtomicRestoreTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalStore
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationLink
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MovePreconditions
import io.github.kurdojotaro.picadoosh.core.contracts.MoveScope
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetOptionId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveUnknownReason
import io.github.kurdojotaro.picadoosh.core.contracts.PostUpdateResolution
import io.github.kurdojotaro.picadoosh.core.contracts.SafeMoveRequest
import io.github.kurdojotaro.picadoosh.core.contracts.UpdateInvocationObservation

/**
 * App-private SQLite journal. This class persists intent and observations only; it has no media
 * mutation API. Database version 3 is intentionally fail-closed: migrations are additive and
 * legacy evidence remains absent; no destructive migration or
 * corruption deletion is permitted.
 */
class SQLiteMoveJournalStore private constructor(
    context: Context,
    databaseName: String,
    databaseVersion: Int,
) : MoveJournalStore, MoveJournalAtomicRestoreTarget, AutoCloseable {
    private val helper = MoveJournalOpenHelper(
        context = context.applicationContext,
        databaseName = databaseName,
        databaseVersion = databaseVersion,
    )

    constructor(context: Context) : this(context, DATABASE_NAME, DATABASE_VERSION)

    override fun close() {
        helper.close()
    }

    companion object {
        const val DATABASE_NAME = "picadoosh_move_journal.db"
        const val DATABASE_VERSION = 3
        internal const val TEST_DATABASE_PREFIX = "m0_02b_v_test_"

        private const val OPERATION_TABLE = "move_operation"
        private const val ITEM_TABLE = "move_item"

        internal fun createForTest(
            context: Context,
            testDatabaseName: String,
            testDatabaseVersion: Int = DATABASE_VERSION,
        ): SQLiteMoveJournalStore = SQLiteMoveJournalStore(
            context = context,
            databaseName = validatedTestDatabaseName(testDatabaseName),
            databaseVersion = validatedTestDatabaseVersion(testDatabaseVersion),
        )

        private fun validatedTestDatabaseName(testDatabaseName: String): String {
            require(testDatabaseName.startsWith(TEST_DATABASE_PREFIX)) {
                "Test journal database must use the isolated test prefix"
            }
            require(testDatabaseName != DATABASE_NAME) {
                "Production move journal cannot be opened through the test constructor"
            }
            return testDatabaseName
        }

        private fun validatedTestDatabaseVersion(testDatabaseVersion: Int): Int {
            require(testDatabaseVersion > 0) { "Test database version must be positive" }
            return testDatabaseVersion
        }
    }

    override fun insert(record: MoveJournalRecord): JournalStoreWriteResult {
        try {
            MoveJournalRecordValidator.validate(record)
        } catch (_: CorruptMoveJournalRecord) {
            return JournalStoreWriteResult.Failure
        }
        val expectedInitial = try {
            MoveJournalRecord.initial(
                record.request,
                record.createdAtEpochMillis,
                record.lastProcessSessionId,
                record.approvalEvidence,
            )
        } catch (_: IllegalArgumentException) {
            return JournalStoreWriteResult.Failure
        }
        if (record != expectedInitial) {
            return JournalStoreWriteResult.Failure
        }
        val database = try {
            helper.writableDatabase
        } catch (_: SQLiteException) {
            return JournalStoreWriteResult.Failure
        }
        var result: JournalStoreWriteResult = JournalStoreWriteResult.Failure
        var transactionStarted = false
        try {
            database.beginTransaction()
            transactionStarted = true
            val undoOf = record.request.operation.undoOf
            if (undoOf != null && !database.operationExists(undoOf.value)) {
                result = JournalStoreWriteResult.MissingUndoTarget
            } else if (record.approvalEvidence != null && database.hasUnresolvedItem(record)) {
                result = JournalStoreWriteResult.Conflict
            } else {
                database.insertOrThrow(OPERATION_TABLE, null, record.operationValues())
                database.insertOrThrow(ITEM_TABLE, null, record.itemValues())
                database.setTransactionSuccessful()
                result = JournalStoreWriteResult.Applied
            }
        } catch (_: SQLiteConstraintException) {
            result = JournalStoreWriteResult.Conflict
        } catch (_: SQLiteException) {
            result = JournalStoreWriteResult.Failure
        } finally {
            if (transactionStarted) {
                try {
                    database.endTransaction()
                } catch (_: SQLiteException) {
                    result = JournalStoreWriteResult.Failure
                }
            }
        }
        return result
    }

    private fun SQLiteDatabase.hasUnresolvedItem(record: MoveJournalRecord): Boolean = rawQuery(
        "SELECT 1 FROM move_item WHERE source_volume = ? AND source_media_store_id = ? " +
            "AND item_outcome IN ('PENDING', 'UNKNOWN') LIMIT 1",
        arrayOf(record.request.source.volumeName, record.request.source.mediaStoreId.toString()),
    ).use { it.moveToFirst() }

    override fun read(scope: MoveScope): JournalStoreReadResult {
        val database = try {
            helper.readableDatabase
        } catch (_: SQLiteException) {
            return JournalStoreReadResult.Failure
        }
        return try {
            database.rawQuery(
                selectRecord + " WHERE i.operation_id = ? AND i.item_id = ?",
                arrayOf(scope.operationId.value, scope.itemId.value),
            ).use { cursor ->
                if (!cursor.moveToFirst()) {
                    JournalStoreReadResult.Missing
                } else {
                    JournalStoreReadResult.Found(cursor.toRecord())
                }
            }
        } catch (_: SQLiteException) {
            JournalStoreReadResult.Failure
        } catch (_: RuntimeException) {
            JournalStoreReadResult.Corrupt
        }
    }

    override fun replace(
        record: MoveJournalRecord,
        expectedVersion: Long,
    ): JournalStoreWriteResult {
        try {
            MoveJournalRecordValidator.validate(record)
        } catch (_: CorruptMoveJournalRecord) {
            return JournalStoreWriteResult.Failure
        }
        if (
            expectedVersion < 0 ||
            expectedVersion == Long.MAX_VALUE ||
            record.recordVersion != expectedVersion + 1
        ) {
            return JournalStoreWriteResult.Failure
        }
        val database = try {
            helper.writableDatabase
        } catch (_: SQLiteException) {
            return JournalStoreWriteResult.Failure
        }
        var result: JournalStoreWriteResult = JournalStoreWriteResult.Failure
        var transactionStarted = false
        try {
            database.beginTransaction()
            transactionStarted = true
            val itemRows = database.update(
                ITEM_TABLE,
                record.itemValues(includeIdentity = false),
                "operation_id = ? AND item_id = ? AND record_version = ?",
                arrayOf(
                    record.scope.operationId.value,
                    record.scope.itemId.value,
                    expectedVersion.toString(),
                ),
            )
            if (itemRows == 0) {
                result = JournalStoreWriteResult.Conflict
            } else if (itemRows == 1) {
                val operationRows = database.update(
                    OPERATION_TABLE,
                    record.operationValues(includeIdentity = false),
                    "operation_id = ?",
                    arrayOf(record.scope.operationId.value),
                )
                if (operationRows == 1) {
                    database.setTransactionSuccessful()
                    result = JournalStoreWriteResult.Applied
                }
            }
        } catch (_: SQLiteConstraintException) {
            result = JournalStoreWriteResult.Failure
        } catch (_: SQLiteException) {
            result = JournalStoreWriteResult.Failure
        } finally {
            if (transactionStarted) {
                try {
                    database.endTransaction()
                } catch (_: SQLiteException) {
                    result = JournalStoreWriteResult.Failure
                }
            }
        }
        return result
    }

    override fun readAll(): JournalStoreListResult {
        val database = try {
            helper.readableDatabase
        } catch (_: SQLiteException) {
            return JournalStoreListResult.Failure
        }
        return try {
            database.rawQuery(selectRecord + " ORDER BY o.created_at, i.item_id", null).use {
                cursor ->
                val records = ArrayList<MoveJournalRecord>(cursor.count)
                while (cursor.moveToNext()) {
                    records += cursor.toRecord()
                }
                JournalStoreListResult.Found(records)
            }
        } catch (_: SQLiteException) {
            JournalStoreListResult.Failure
        } catch (_: RuntimeException) {
            JournalStoreListResult.Corrupt
        }
    }

    override fun restoreAllAtomically(
        expectedCurrent: List<MoveJournalRecord>,
        replacement: List<MoveJournalRecord>,
    ): MoveJournalAtomicRestoreResult {
        if (!recordsAreRestorable(expectedCurrent) || !recordsAreRestorable(replacement)) {
            return MoveJournalAtomicRestoreResult.Failure
        }
        val expected = expectedCurrent.sortedForRestore()
        val incoming = replacement.sortedForRestore()
        val database = try {
            helper.writableDatabase
        } catch (_: SQLiteException) {
            return MoveJournalAtomicRestoreResult.Failure
        }
        var result: MoveJournalAtomicRestoreResult = MoveJournalAtomicRestoreResult.Failure
        var transactionStarted = false
        try {
            database.beginTransaction()
            transactionStarted = true
            val actual = database.readAllRecords().sortedForRestore()
            result = when {
                actual != expected -> MoveJournalAtomicRestoreResult.Conflict
                actual == incoming -> MoveJournalAtomicRestoreResult.NoChanges
                actual.isNotEmpty() -> MoveJournalAtomicRestoreResult.Conflict
                else -> {
                    val insertionOrder = incoming.restoreInsertionOrder()
                    insertionOrder.forEach { record ->
                        database.insertOrThrow(OPERATION_TABLE, null, record.operationValues())
                    }
                    insertionOrder.forEach { record ->
                        database.insertOrThrow(ITEM_TABLE, null, record.itemValues())
                    }
                    database.setTransactionSuccessful()
                    MoveJournalAtomicRestoreResult.Applied
                }
            }
        } catch (_: SQLiteConstraintException) {
            result = MoveJournalAtomicRestoreResult.Conflict
        } catch (_: SQLiteException) {
            result = MoveJournalAtomicRestoreResult.Failure
        } catch (_: RuntimeException) {
            result = MoveJournalAtomicRestoreResult.Failure
        } finally {
            if (transactionStarted) {
                try {
                    database.endTransaction()
                } catch (_: SQLiteException) {
                    result = MoveJournalAtomicRestoreResult.Failure
                }
            }
        }
        return result
    }

    private fun SQLiteDatabase.readAllRecords(): List<MoveJournalRecord> =
        rawQuery(selectRecord + " ORDER BY o.created_at, i.item_id", null).use { cursor ->
            buildList(cursor.count) {
                while (cursor.moveToNext()) add(cursor.toRecord())
            }
        }

    private fun recordsAreRestorable(records: List<MoveJournalRecord>): Boolean {
        return try {
            records.forEach(MoveJournalRecordValidator::validate)
            val operationIds = records.map { it.request.operation.operationId.value }
            if (operationIds.distinct().size != operationIds.size) return false
            val availableOperations = operationIds.toSet()
            val allReferencesExist = records.all { record ->
                record.request.operation.undoOf?.value?.let(availableOperations::contains) != false
            }
            allReferencesExist && records.restoreInsertionOrder().size == records.size
        } catch (_: RuntimeException) {
            false
        }
    }

    private fun List<MoveJournalRecord>.sortedForRestore(): List<MoveJournalRecord> = sortedWith(
        compareBy<MoveJournalRecord> { it.scope.operationId.value }
            .thenBy { it.scope.itemId.value },
    )

    private fun List<MoveJournalRecord>.restoreInsertionOrder(): List<MoveJournalRecord> {
        val remaining = toMutableList()
        val inserted = mutableSetOf<String>()
        val ordered = ArrayList<MoveJournalRecord>(size)
        while (remaining.isNotEmpty()) {
            val readyIndex = remaining.indexOfFirst { record ->
                val undoOf = record.request.operation.undoOf?.value
                undoOf == null || undoOf in inserted
            }
            require(readyIndex >= 0) { "Move journal undo graph contains a cycle" }
            val record = remaining.removeAt(readyIndex)
            ordered += record
            inserted += record.request.operation.operationId.value
        }
        return ordered
    }

    private val selectRecord = """
            SELECT
                o.operation_id AS operation_id,
                o.undo_of AS undo_of,
                o.operation_outcome AS operation_outcome,
                o.created_at AS operation_created_at,
                o.updated_at AS operation_updated_at,
                o.last_process_session AS operation_process_session,
                i.item_id AS item_id,
                i.phase AS phase,
                i.item_outcome AS item_outcome,
                i.source_uri AS source_uri,
                i.source_volume AS source_volume,
                i.source_media_store_id AS source_media_store_id,
                i.source_display_name AS source_display_name,
                i.source_relative_path AS source_relative_path,
                i.source_size_bytes AS source_size_bytes,
                i.source_modified_seconds AS source_modified_seconds,
                i.source_generation AS source_generation,
                i.target_volume AS target_volume,
                i.target_relative_path AS target_relative_path,
                i.target_display_name AS target_display_name,
                i.approved_target_option_id AS approved_target_option_id,
                i.approved_media_kind AS approved_media_kind,
                i.approved_mime_type AS approved_mime_type,
                i.approved_store_version AS approved_store_version,
                i.approved_volume_generation AS approved_volume_generation,
                i.approved_fingerprint_sha256 AS approved_fingerprint_sha256,
                i.approved_fingerprint_verified AS approved_fingerprint_verified,
                i.approved_owner_package AS approved_owner_package,
                i.pre_evidence_outcome AS pre_evidence_outcome,
                i.pre_evidence_volume AS pre_evidence_volume,
                i.pre_evidence_store_version AS pre_evidence_store_version,
                i.pre_evidence_volume_generation AS pre_evidence_volume_generation,
                i.pre_evidence_item_generation AS pre_evidence_item_generation,
                i.pre_evidence_target_visibility AS pre_evidence_target_visibility,
                i.pre_evidence_target_count AS pre_evidence_target_count,
                i.pre_evidence_fingerprint_status AS pre_evidence_fingerprint_status,
                i.pre_evidence_fingerprint_sha256 AS pre_evidence_fingerprint_sha256,
                i.pre_evidence_owner_package AS pre_evidence_owner_package,
                i.pre_evidence_observed_path AS pre_evidence_observed_path,
                i.pre_evidence_observed_name AS pre_evidence_observed_name,
                i.pre_evidence_checked_at AS pre_evidence_checked_at,
                i.post_evidence_outcome AS post_evidence_outcome,
                i.post_evidence_volume AS post_evidence_volume,
                i.post_evidence_store_version AS post_evidence_store_version,
                i.post_evidence_volume_generation AS post_evidence_volume_generation,
                i.post_evidence_item_generation AS post_evidence_item_generation,
                i.post_evidence_target_visibility AS post_evidence_target_visibility,
                i.post_evidence_target_count AS post_evidence_target_count,
                i.post_evidence_fingerprint_status AS post_evidence_fingerprint_status,
                i.post_evidence_fingerprint_sha256 AS post_evidence_fingerprint_sha256,
                i.post_evidence_owner_package AS post_evidence_owner_package,
                i.post_evidence_observed_path AS post_evidence_observed_path,
                i.post_evidence_observed_name AS post_evidence_observed_name,
                i.post_evidence_checked_at AS post_evidence_checked_at,
                i.user_approved AS user_approved,
                i.user_approval_at AS user_approval_at,
                i.write_authorized AS write_authorized,
                i.write_authorization_at AS write_authorization_at,
                i.pre_write_access_valid AS pre_write_access_valid,
                i.pre_source_readable AS pre_source_readable,
                i.pre_identity_matches AS pre_identity_matches,
                i.pre_revision_matches AS pre_revision_matches,
                i.pre_same_volume AS pre_same_volume,
                i.pre_target_compatible AS pre_target_compatible,
                i.pre_target_name_available AS pre_target_name_available,
                i.preconditions_checked_at AS preconditions_checked_at,
                i.journal_persisted_at AS journal_persisted_at,
                i.journal_persistence_failed_at AS journal_persistence_failed_at,
                i.update_dispatched_at AS update_dispatched_at,
                i.update_observation AS update_observation,
                i.update_affected_rows AS update_affected_rows,
                i.update_observed_at AS update_observed_at,
                i.post_resolution AS post_resolution,
                i.post_resolved_at AS post_resolved_at,
                i.failure_reason AS failure_reason,
                i.unknown_reason AS unknown_reason,
                i.created_at AS item_created_at,
                i.updated_at AS item_updated_at,
                i.last_process_session AS last_process_session,
                i.record_version AS record_version
            FROM move_item i
            INNER JOIN move_operation o ON o.operation_id = i.operation_id
        """
}

private class MoveJournalOpenHelper(
    context: Context,
    databaseName: String,
    databaseVersion: Int,
) : SQLiteOpenHelper(
    context,
    databaseName,
    null,
    databaseVersion,
    FailClosedJournalErrorHandler,
) {
    override fun onConfigure(database: SQLiteDatabase) {
        database.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(database: SQLiteDatabase) {
        database.execSQL(CREATE_OPERATION_TABLE)
        database.execSQL(CREATE_ITEM_TABLE)
    }

    override fun onUpgrade(
        database: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int,
    ) {
        var migratedVersion = oldVersion
        if (migratedVersion == 1 && newVersion >= 2) {
            V1_TO_V2_COLUMNS.forEach { definition ->
                database.execSQL("ALTER TABLE move_item ADD COLUMN $definition")
            }
            migratedVersion = 2
        }
        if (migratedVersion == 2 && newVersion >= 3) {
            V2_TO_V3_COLUMNS.forEach { definition ->
                database.execSQL("ALTER TABLE move_item ADD COLUMN $definition")
            }
            migratedVersion = 3
        }
        if (migratedVersion != newVersion) {
            throw SQLiteException(
                "No approved move journal migration from $oldVersion to $newVersion",
            )
        }
    }

    override fun onDowngrade(
        database: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int,
    ) {
        throw SQLiteException(
            "Move journal downgrade from $oldVersion to $newVersion is not supported",
        )
    }

    companion object {
        private const val CREATE_OPERATION_TABLE = """
            CREATE TABLE move_operation (
                operation_id TEXT PRIMARY KEY NOT NULL,
                undo_of TEXT REFERENCES move_operation(operation_id),
                operation_outcome TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                last_process_session TEXT NOT NULL
            )
        """

        private const val CREATE_ITEM_TABLE = """
            CREATE TABLE move_item (
                operation_id TEXT NOT NULL REFERENCES move_operation(operation_id),
                item_id TEXT NOT NULL,
                phase TEXT NOT NULL,
                item_outcome TEXT NOT NULL,
                source_uri TEXT NOT NULL,
                source_volume TEXT NOT NULL,
                source_media_store_id INTEGER NOT NULL,
                source_display_name TEXT NOT NULL,
                source_relative_path TEXT NOT NULL,
                source_size_bytes INTEGER NOT NULL,
                source_modified_seconds INTEGER NOT NULL,
                source_generation INTEGER,
                target_volume TEXT NOT NULL,
                target_relative_path TEXT NOT NULL,
                target_display_name TEXT NOT NULL,
                approved_target_option_id TEXT,
                approved_media_kind TEXT,
                approved_mime_type TEXT,
                approved_store_version TEXT,
                approved_volume_generation INTEGER,
                approved_fingerprint_sha256 TEXT,
                approved_fingerprint_verified INTEGER,
                approved_owner_package TEXT,
                pre_evidence_outcome TEXT,
                pre_evidence_volume TEXT,
                pre_evidence_store_version TEXT,
                pre_evidence_volume_generation INTEGER,
                pre_evidence_item_generation INTEGER,
                pre_evidence_target_visibility TEXT,
                pre_evidence_target_count INTEGER,
                pre_evidence_fingerprint_status TEXT,
                pre_evidence_fingerprint_sha256 TEXT,
                pre_evidence_owner_package TEXT,
                pre_evidence_observed_path TEXT,
                pre_evidence_observed_name TEXT,
                pre_evidence_checked_at INTEGER,
                post_evidence_outcome TEXT,
                post_evidence_volume TEXT,
                post_evidence_store_version TEXT,
                post_evidence_volume_generation INTEGER,
                post_evidence_item_generation INTEGER,
                post_evidence_target_visibility TEXT,
                post_evidence_target_count INTEGER,
                post_evidence_fingerprint_status TEXT,
                post_evidence_fingerprint_sha256 TEXT,
                post_evidence_owner_package TEXT,
                post_evidence_observed_path TEXT,
                post_evidence_observed_name TEXT,
                post_evidence_checked_at INTEGER,
                user_approved INTEGER,
                user_approval_at INTEGER,
                write_authorized INTEGER,
                write_authorization_at INTEGER,
                pre_write_access_valid INTEGER,
                pre_source_readable INTEGER,
                pre_identity_matches INTEGER,
                pre_revision_matches INTEGER,
                pre_same_volume INTEGER,
                pre_target_compatible INTEGER,
                pre_target_name_available INTEGER,
                preconditions_checked_at INTEGER,
                journal_persisted_at INTEGER,
                journal_persistence_failed_at INTEGER,
                update_dispatched_at INTEGER,
                update_observation TEXT,
                update_affected_rows INTEGER,
                update_observed_at INTEGER,
                post_resolution TEXT,
                post_resolved_at INTEGER,
                failure_reason TEXT,
                unknown_reason TEXT,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                last_process_session TEXT NOT NULL,
                record_version INTEGER NOT NULL,
                PRIMARY KEY (operation_id, item_id)
            )
        """

        private val V1_TO_V2_COLUMNS = listOf(
            "approved_target_option_id TEXT",
            "approved_media_kind TEXT",
            "approved_mime_type TEXT",
            "approved_store_version TEXT",
            "approved_volume_generation INTEGER",
            "approved_fingerprint_sha256 TEXT",
            "approved_fingerprint_verified INTEGER",
            "pre_evidence_outcome TEXT",
            "pre_evidence_volume TEXT",
            "pre_evidence_store_version TEXT",
            "pre_evidence_volume_generation INTEGER",
            "pre_evidence_item_generation INTEGER",
            "pre_evidence_target_visibility TEXT",
            "pre_evidence_target_count INTEGER",
            "pre_evidence_fingerprint_status TEXT",
            "pre_evidence_fingerprint_sha256 TEXT",
            "pre_evidence_observed_path TEXT",
            "pre_evidence_observed_name TEXT",
            "pre_evidence_checked_at INTEGER",
            "post_evidence_outcome TEXT",
            "post_evidence_volume TEXT",
            "post_evidence_store_version TEXT",
            "post_evidence_volume_generation INTEGER",
            "post_evidence_item_generation INTEGER",
            "post_evidence_target_visibility TEXT",
            "post_evidence_target_count INTEGER",
            "post_evidence_fingerprint_status TEXT",
            "post_evidence_fingerprint_sha256 TEXT",
            "post_evidence_observed_path TEXT",
            "post_evidence_observed_name TEXT",
            "post_evidence_checked_at INTEGER",
        )

        private val V2_TO_V3_COLUMNS = listOf(
            "approved_owner_package TEXT",
            "pre_evidence_owner_package TEXT",
            "post_evidence_owner_package TEXT",
        )
    }
}

private object FailClosedJournalErrorHandler : DatabaseErrorHandler {
    override fun onCorruption(database: SQLiteDatabase) {
        throw SQLiteException("Move journal corruption detected; automatic deletion is forbidden")
    }
}

private fun SQLiteDatabase.operationExists(operationId: String): Boolean = rawQuery(
    "SELECT 1 FROM move_operation WHERE operation_id = ? LIMIT 1",
    arrayOf(operationId),
).use { it.moveToFirst() }

private fun MoveJournalRecord.operationValues(includeIdentity: Boolean = true): ContentValues =
    ContentValues().apply {
        if (includeIdentity) {
            put("operation_id", scope.operationId.value)
            putNullableString("undo_of", request.operation.undoOf?.value)
            put("created_at", createdAtEpochMillis)
        }
        put("operation_outcome", operationOutcome.name)
        put("updated_at", updatedAtEpochMillis)
        put("last_process_session", lastProcessSessionId)
    }

private fun MoveJournalRecord.itemValues(includeIdentity: Boolean = true): ContentValues =
    ContentValues().apply {
        if (includeIdentity) {
            put("operation_id", scope.operationId.value)
            put("item_id", scope.itemId.value)
            put("source_uri", request.source.contentUri)
            put("source_volume", request.source.volumeName)
            put("source_media_store_id", request.source.mediaStoreId)
            put("source_display_name", request.approvedRevision.displayName)
            put("source_relative_path", request.approvedRevision.relativePath)
            put("source_size_bytes", request.approvedRevision.sizeBytes)
            put("source_modified_seconds", request.approvedRevision.modifiedEpochSeconds)
            putNullableLong("source_generation", request.approvedRevision.generationModified)
            put("target_volume", request.target.volumeName)
            put("target_relative_path", request.target.relativePath)
            put("target_display_name", request.target.displayName)
            put("created_at", createdAtEpochMillis)
        }
        put("phase", phase.name)
        put("item_outcome", itemOutcome.name)
        putApprovalEvidence(approvalEvidence)
        putCheckEvidence("pre_evidence", preflightEvidence)
        putCheckEvidence("post_evidence", postflightEvidence)
        putNullableBoolean("user_approved", userApproved)
        putNullableLong("user_approval_at", userApprovalAtEpochMillis)
        putNullableBoolean("write_authorized", writeAuthorized)
        putNullableLong("write_authorization_at", writeAuthorizationAtEpochMillis)
        putNullableBoolean("pre_write_access_valid", checkedPreconditions?.writeAccessStillValid)
        putNullableBoolean("pre_source_readable", checkedPreconditions?.sourceIsReadable)
        putNullableBoolean("pre_identity_matches", checkedPreconditions?.sourceIdentityMatches)
        putNullableBoolean("pre_revision_matches", checkedPreconditions?.sourceRevisionMatches)
        putNullableBoolean(
            "pre_same_volume",
            checkedPreconditions?.sourceAndTargetShareVolume,
        )
        putNullableBoolean("pre_target_compatible", checkedPreconditions?.targetPathIsCompatible)
        putNullableBoolean(
            "pre_target_name_available",
            checkedPreconditions?.targetNameIsAvailable,
        )
        putNullableLong("preconditions_checked_at", preconditionsCheckedAtEpochMillis)
        putNullableLong("journal_persisted_at", journalPersistedAtEpochMillis)
        putNullableLong("journal_persistence_failed_at", journalPersistenceFailedAtEpochMillis)
        putNullableLong("update_dispatched_at", updateDispatchedAtEpochMillis)
        putNullableString("update_observation", updateInvocationObservation?.name)
        putNullableInt("update_affected_rows", updateAffectedRows)
        putNullableLong("update_observed_at", updateInvocationObservedAtEpochMillis)
        putNullableString("post_resolution", postUpdateResolution?.name)
        putNullableLong("post_resolved_at", postUpdateResolvedAtEpochMillis)
        putNullableString("failure_reason", failureReason?.name)
        putNullableString("unknown_reason", unknownReason?.name)
        put("updated_at", updatedAtEpochMillis)
        put("last_process_session", lastProcessSessionId)
        put("record_version", recordVersion)
    }

private fun ContentValues.putApprovalEvidence(evidence: MoveApprovalEvidence?) {
    putNullableString("approved_target_option_id", evidence?.approvedTargetOptionId?.value)
    putNullableString("approved_media_kind", evidence?.mediaKind?.name)
    putNullableString("approved_mime_type", evidence?.mimeType)
    putNullableString("approved_store_version", evidence?.approvedVolume?.version)
    putNullableLong("approved_volume_generation", evidence?.approvedVolume?.generation)
    putNullableString("approved_fingerprint_sha256", evidence?.syntheticContentSha256)
    putNullableBoolean("approved_fingerprint_verified", evidence?.syntheticFingerprintVerified)
    putNullableString("approved_owner_package", evidence?.expectedOwnerPackageName)
}

private fun ContentValues.putCheckEvidence(prefix: String, evidence: MoveCheckEvidence?) {
    putNullableString("${prefix}_outcome", evidence?.outcome?.name)
    putNullableString("${prefix}_volume", evidence?.volume?.volumeName)
    putNullableString("${prefix}_store_version", evidence?.volume?.version)
    putNullableLong("${prefix}_volume_generation", evidence?.volume?.generation)
    putNullableLong("${prefix}_item_generation", evidence?.itemGenerationModified)
    putNullableString("${prefix}_target_visibility", evidence?.targetVisibility?.name)
    putNullableInt("${prefix}_target_count", evidence?.targetCandidateCount)
    putNullableString("${prefix}_fingerprint_status", evidence?.fingerprintVerification?.name)
    putNullableString("${prefix}_fingerprint_sha256", evidence?.syntheticContentSha256)
    putNullableString("${prefix}_owner_package", evidence?.observedOwnerPackageName)
    putNullableString("${prefix}_observed_path", evidence?.observedRelativePath)
    putNullableString("${prefix}_observed_name", evidence?.observedDisplayName)
    putNullableLong("${prefix}_checked_at", evidence?.checkedAtEpochMillis)
}

private fun ContentValues.putNullableString(key: String, value: String?) {
    if (value == null) putNull(key) else put(key, value)
}

private fun ContentValues.putNullableLong(key: String, value: Long?) {
    if (value == null) putNull(key) else put(key, value)
}

private fun ContentValues.putNullableInt(key: String, value: Int?) {
    if (value == null) putNull(key) else put(key, value)
}

private fun ContentValues.putNullableBoolean(key: String, value: Boolean?) {
    if (value == null) putNull(key) else put(key, if (value) 1 else 0)
}

private fun Cursor.toRecord(): MoveJournalRecord {
    val operationId = MoveOperationId(requiredString("operation_id"))
    val itemId = MoveItemId(requiredString("item_id"))
    val operation = MoveOperationLink(
        operationId = operationId,
        undoOf = nullableString("undo_of")?.let(::MoveOperationId),
    )
    val preconditionsCheckedAt = nullableLong("preconditions_checked_at")
    val preconditions = if (preconditionsCheckedAt == null) {
        null
    } else {
        MovePreconditions(
            writeAccessStillValid = requiredBoolean("pre_write_access_valid"),
            sourceIsReadable = requiredBoolean("pre_source_readable"),
            sourceIdentityMatches = requiredBoolean("pre_identity_matches"),
            sourceRevisionMatches = requiredBoolean("pre_revision_matches"),
            sourceAndTargetShareVolume = requiredBoolean("pre_same_volume"),
            targetPathIsCompatible = requiredBoolean("pre_target_compatible"),
            targetNameIsAvailable = requiredBoolean("pre_target_name_available"),
        )
    }
    val request = SafeMoveRequest(
        operation = operation,
        source = MoveSourceIdentity(
            itemId = itemId,
            contentUri = requiredString("source_uri"),
            volumeName = requiredString("source_volume"),
            mediaStoreId = requiredLong("source_media_store_id"),
        ),
        approvedRevision = MoveSourceRevision(
            displayName = requiredString("source_display_name"),
            relativePath = requiredString("source_relative_path"),
            sizeBytes = requiredLong("source_size_bytes"),
            modifiedEpochSeconds = requiredLong("source_modified_seconds"),
            generationModified = nullableLong("source_generation"),
        ),
        target = MoveTarget(
            volumeName = requiredString("target_volume"),
            relativePath = requiredString("target_relative_path"),
            displayName = requiredString("target_display_name"),
        ),
    )
    val approvalEvidence = readApprovalEvidence(request)
    val scope = request.scope
    return MoveJournalRecord(
        request = request,
        approvalEvidence = approvalEvidence,
        preflightEvidence = readCheckEvidence("pre_evidence", scope),
        postflightEvidence = readCheckEvidence("post_evidence", scope),
        phase = enumValueOf(requiredString("phase")),
        itemOutcome = enumValueOf(requiredString("item_outcome")),
        operationOutcome = enumValueOf(requiredString("operation_outcome")),
        userApproved = nullableBoolean("user_approved"),
        userApprovalAtEpochMillis = nullableLong("user_approval_at"),
        writeAuthorized = nullableBoolean("write_authorized"),
        writeAuthorizationAtEpochMillis = nullableLong("write_authorization_at"),
        checkedPreconditions = preconditions,
        preconditionsCheckedAtEpochMillis = preconditionsCheckedAt,
        journalPersistedAtEpochMillis = nullableLong("journal_persisted_at"),
        journalPersistenceFailedAtEpochMillis = nullableLong("journal_persistence_failed_at"),
        updateDispatchedAtEpochMillis = nullableLong("update_dispatched_at"),
        updateInvocationObservation = nullableString("update_observation")?.let {
            enumValueOf<UpdateInvocationObservation>(it)
        },
        updateAffectedRows = nullableInt("update_affected_rows"),
        updateInvocationObservedAtEpochMillis = nullableLong("update_observed_at"),
        postUpdateResolution = nullableString("post_resolution")?.let {
            enumValueOf<PostUpdateResolution>(it)
        },
        postUpdateResolvedAtEpochMillis = nullableLong("post_resolved_at"),
        failureReason = nullableString("failure_reason")?.let { enumValueOf<MoveFailureReason>(it) },
        unknownReason = nullableString("unknown_reason")?.let { enumValueOf<MoveUnknownReason>(it) },
        createdAtEpochMillis = requiredLong("item_created_at"),
        updatedAtEpochMillis = requiredLong("item_updated_at"),
        lastProcessSessionId = requiredString("last_process_session"),
        recordVersion = requiredLong("record_version"),
    ).also {
        require(requiredLong("operation_created_at") == it.createdAtEpochMillis)
        require(requiredLong("operation_updated_at") == it.updatedAtEpochMillis)
        require(requiredString("operation_process_session") == it.lastProcessSessionId)
    }
}

private fun Cursor.readApprovalEvidence(request: SafeMoveRequest): MoveApprovalEvidence? {
    val optionId = nullableString("approved_target_option_id") ?: return null
    return MoveApprovalEvidence(
        request = request,
        approvedTargetOptionId = MoveTargetOptionId(optionId),
        mediaKind = enumValueOf(requiredString("approved_media_kind")),
        mimeType = requiredString("approved_mime_type"),
        approvedVolume = MediaStoreVolumeSnapshot(
            volumeName = request.source.volumeName,
            version = requiredString("approved_store_version"),
            generation = requiredLong("approved_volume_generation"),
        ),
        syntheticContentSha256 = nullableString("approved_fingerprint_sha256"),
        syntheticFingerprintVerified = nullableBoolean("approved_fingerprint_verified"),
        expectedOwnerPackageName = nullableString("approved_owner_package"),
    )
}

private fun Cursor.readCheckEvidence(prefix: String, scope: MoveScope): MoveCheckEvidence? {
    val outcome = nullableString("${prefix}_outcome") ?: return null
    val volumeName = nullableString("${prefix}_volume")
    val storeVersion = nullableString("${prefix}_store_version")
    val volumeGeneration = nullableLong("${prefix}_volume_generation")
    val volume = if (volumeName == null && storeVersion == null && volumeGeneration == null) {
        null
    } else {
        MediaStoreVolumeSnapshot(
            volumeName = requireNotNull(volumeName),
            version = requireNotNull(storeVersion),
            generation = requireNotNull(volumeGeneration),
        )
    }
    return MoveCheckEvidence(
        scope = scope,
        outcome = enumValueOf(outcome),
        volume = volume,
        itemGenerationModified = nullableLong("${prefix}_item_generation"),
        targetVisibility = enumValueOf(requiredString("${prefix}_target_visibility")),
        targetCandidateCount = nullableInt("${prefix}_target_count"),
        fingerprintVerification = enumValueOf(
            requiredString("${prefix}_fingerprint_status"),
        ),
        syntheticContentSha256 = nullableString("${prefix}_fingerprint_sha256"),
        observedOwnerPackageName = nullableString("${prefix}_owner_package"),
        observedRelativePath = nullableString("${prefix}_observed_path"),
        observedDisplayName = nullableString("${prefix}_observed_name"),
        checkedAtEpochMillis = requiredLong("${prefix}_checked_at"),
    )
}

private fun Cursor.requiredString(column: String): String = getString(requiredIndex(column)).also {
    require(it != null)
}

private fun Cursor.nullableString(column: String): String? = index(column).let { index ->
    if (index == -1 || isNull(index)) null else getString(index)
}

private fun Cursor.requiredLong(column: String): Long = requiredIndex(column).let { index ->
    require(!isNull(index))
    getLong(index)
}

private fun Cursor.nullableLong(column: String): Long? = index(column).let { index ->
    if (index == -1 || isNull(index)) null else getLong(index)
}

private fun Cursor.nullableInt(column: String): Int? = index(column).let { index ->
    if (index == -1 || isNull(index)) null else getInt(index)
}

private fun Cursor.requiredBoolean(column: String): Boolean = requiredIndex(column).let { index ->
    require(!isNull(index))
    getInt(index).toStrictBoolean()
}

private fun Cursor.nullableBoolean(column: String): Boolean? = index(column).let { index ->
    if (index == -1 || isNull(index)) null else getInt(index).toStrictBoolean()
}

private fun Int.toStrictBoolean(): Boolean = when (this) {
    0 -> false
    1 -> true
    else -> throw IllegalArgumentException("Invalid persisted boolean")
}

private fun Cursor.requiredIndex(column: String): Int = getColumnIndexOrThrow(column)

private fun Cursor.index(column: String): Int = getColumnIndex(column)
