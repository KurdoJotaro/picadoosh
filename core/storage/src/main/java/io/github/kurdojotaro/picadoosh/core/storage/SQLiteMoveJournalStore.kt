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
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreListResult
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreWriteResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveFailureReason
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemPhase
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecordValidator
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalStore
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationLink
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MovePreconditions
import io.github.kurdojotaro.picadoosh.core.contracts.MoveScope
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveUnknownReason
import io.github.kurdojotaro.picadoosh.core.contracts.PostUpdateResolution
import io.github.kurdojotaro.picadoosh.core.contracts.SafeMoveRequest
import io.github.kurdojotaro.picadoosh.core.contracts.UpdateInvocationObservation

/**
 * App-private SQLite journal. This class persists intent and observations only; it has no media
 * mutation API. Database version 1 is intentionally fail-closed: no destructive migration or
 * corruption deletion is permitted.
 */
class SQLiteMoveJournalStore private constructor(
    context: Context,
    databaseName: String,
    databaseVersion: Int,
) : MoveJournalStore, AutoCloseable {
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
        const val DATABASE_VERSION = 1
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
        throw SQLiteException(
            "No approved move journal migration from $oldVersion to $newVersion",
        )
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
    return MoveJournalRecord(
        request = request,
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
