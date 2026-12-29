package io.github.kurdojotaro.picadoosh.core.storage

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryStore
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryWriteResult

/**
 * Fail-closed app-private storage for human category decisions. This store cannot read or mutate
 * media bytes. Android Auto Backup and D2D are excluded by the application extraction rules;
 * explicit encrypted metadata backup remains a separate user-controlled flow.
 */
class SQLiteUserCategoryStore private constructor(
    context: Context,
    databaseName: String,
    databaseVersion: Int,
) : UserCategoryStore, UserCategoryRestoreTarget {
    private val helper = UserCategoryOpenHelper(
        context = context.applicationContext,
        databaseName = databaseName,
        databaseVersion = databaseVersion,
    )

    constructor(context: Context) : this(context, DATABASE_NAME, DATABASE_VERSION)

    override fun readAll(): UserCategoryReadResult {
        val database = try {
            helper.readableDatabase
        } catch (_: SQLiteException) {
            return UserCategoryReadResult.Failure
        }
        var started = false
        var result: UserCategoryReadResult = UserCategoryReadResult.Failure
        try {
            database.beginTransaction()
            started = true
            val categories = database.rawQuery(
                "SELECT * FROM $CATEGORY_TABLE ORDER BY created_at, category_id",
                null,
            ).use { cursor ->
                buildList(cursor.count) {
                    while (cursor.moveToNext()) add(cursor.toCategory())
                }
            }
            val decisions = database.rawQuery(
                "SELECT * FROM $DECISION_TABLE ORDER BY created_at, category_id, volume_name, media_store_id",
                null,
            ).use { cursor ->
                buildList(cursor.count) {
                    while (cursor.moveToNext()) add(cursor.toDecision())
                }
            }
            result = UserCategoryReadResult.Success(UserCategorySnapshot(categories, decisions))
            database.setTransactionSuccessful()
        } catch (_: SQLiteException) {
            result = UserCategoryReadResult.Failure
        } catch (_: RuntimeException) {
            result = UserCategoryReadResult.Corrupt
        } finally {
            if (started) {
                try {
                    database.endTransaction()
                } catch (_: SQLiteException) {
                    result = UserCategoryReadResult.Failure
                }
            }
        }
        return result
    }

    override fun createWithPositiveExample(
        category: UserCategory,
        positiveExample: CategoryDecision,
    ): UserCategoryWriteResult {
        if (
            positiveExample.categoryId != category.id ||
            positiveExample.kind != CategoryDecisionKind.POSITIVE_EXAMPLE
        ) {
            return UserCategoryWriteResult.Failure
        }
        val database = writableDatabaseOrNull() ?: return UserCategoryWriteResult.Failure
        var result: UserCategoryWriteResult = UserCategoryWriteResult.Failure
        var started = false
        try {
            database.beginTransaction()
            started = true
            val existingById = database.readCategoryById(category.id)
            val existingByName = database.readCategoryByName(category.normalizedName)
            result = when {
                existingById != null || existingByName != null -> {
                    val existing = existingById ?: existingByName
                    val decision = database.readDecision(
                        category.id,
                        positiveExample.media,
                    )
                    if (existing == category && decision == positiveExample) {
                        UserCategoryWriteResult.NoChanges
                    } else {
                        UserCategoryWriteResult.Conflict
                    }
                }
                else -> {
                    database.insertOrThrow(CATEGORY_TABLE, null, category.toValues())
                    database.insertOrThrow(DECISION_TABLE, null, positiveExample.toValues())
                    database.setTransactionSuccessful()
                    UserCategoryWriteResult.Applied
                }
            }
        } catch (_: SQLiteConstraintException) {
            result = UserCategoryWriteResult.Conflict
        } catch (_: SQLiteException) {
            result = UserCategoryWriteResult.Failure
        } finally {
            if (started) {
                try {
                    database.endTransaction()
                } catch (_: SQLiteException) {
                    result = UserCategoryWriteResult.Failure
                }
            }
        }
        return result
    }

    override fun recordDecision(decision: CategoryDecision): UserCategoryWriteResult =
        recordDecisions(listOf(decision))

    override fun recordDecisions(decisions: List<CategoryDecision>): UserCategoryWriteResult {
        if (decisions.isEmpty()) return UserCategoryWriteResult.NoChanges
        val categoryIds = decisions.mapTo(hashSetOf()) { it.categoryId }
        if (decisions.mapTo(hashSetOf()) { it.categoryId to it.media.stableKey }.size != decisions.size) {
            return UserCategoryWriteResult.Failure
        }
        val database = writableDatabaseOrNull() ?: return UserCategoryWriteResult.Failure
        var result: UserCategoryWriteResult = UserCategoryWriteResult.Failure
        var started = false
        try {
            database.beginTransaction()
            started = true
            if (categoryIds.any { !database.categoryExists(it) }) {
                result = UserCategoryWriteResult.MissingCategory
            } else {
                val pending = mutableListOf<CategoryDecision>()
                var conflict: UserCategoryWriteResult? = null
                for (decision in decisions) {
                    val existing = database.readDecision(decision.categoryId, decision.media)
                    when {
                        existing?.hasSameIntentAs(decision) == true -> Unit
                        existing != null && existing.media != decision.media -> {
                            conflict = UserCategoryWriteResult.IdentityConflict
                            break
                        }
                        existing != null -> {
                            conflict = UserCategoryWriteResult.Conflict
                            break
                        }
                        else -> pending += decision
                    }
                }
                if (conflict != null) {
                    result = conflict
                } else {
                    pending.forEach { decision ->
                        database.insertOrThrow(DECISION_TABLE, null, decision.toValues())
                    }
                    database.setTransactionSuccessful()
                    result = if (pending.isEmpty()) {
                        UserCategoryWriteResult.NoChanges
                    } else {
                        UserCategoryWriteResult.Applied
                    }
                }
            }
        } catch (_: SQLiteConstraintException) {
            result = UserCategoryWriteResult.Conflict
        } catch (_: SQLiteException) {
            result = UserCategoryWriteResult.Failure
        } finally {
            if (started) {
                try {
                    database.endTransaction()
                } catch (_: SQLiteException) {
                    result = UserCategoryWriteResult.Failure
                }
            }
        }
        return result
    }

    override fun applyRestorePlan(plan: UserCategoryRestorePlan): UserCategoryRestoreApplyResult {
        if (plan.appliedCount == 0) {
            return UserCategoryRestoreApplyResult.NoChanges
        }
        val database = writableDatabaseOrNull() ?: return UserCategoryRestoreApplyResult.Failure
        var result: UserCategoryRestoreApplyResult = UserCategoryRestoreApplyResult.Failure
        var started = false
        try {
            database.beginTransaction()
            started = true
            val current = database.readSnapshot()
            if (current != plan.expectedCurrent) {
                result = UserCategoryRestoreApplyResult.Conflict
            } else {
                UserCategorySnapshot(
                    categories = current.categories + plan.categoriesToAdd,
                    decisions = current.decisions + plan.decisionsToAdd,
                )
                plan.categoriesToAdd.forEach { category ->
                    database.insertOrThrow(CATEGORY_TABLE, null, category.toValues())
                }
                plan.decisionsToAdd.forEach { decision ->
                    database.insertOrThrow(DECISION_TABLE, null, decision.toValues())
                }
                plan.moveHistoryToAdd.forEach { record ->
                    MoveJournalMetadataMapper.decodeHistory(record)
                    database.insertOrThrow("restored_move_history", null, ContentValues().apply {
                        put("entity_id", record.entityId)
                        put("payload", record.payload)
                    })
                }
                database.setTransactionSuccessful()
                result = UserCategoryRestoreApplyResult.Applied(
                    categoryCount = plan.categoriesToAdd.size,
                    decisionCount = plan.decisionsToAdd.size,
                    moveHistoryCount = plan.moveHistoryToAdd.size,
                )
            }
        } catch (_: SQLiteConstraintException) {
            result = UserCategoryRestoreApplyResult.Conflict
        } catch (_: IllegalArgumentException) {
            result = UserCategoryRestoreApplyResult.Conflict
        } catch (_: SQLiteException) {
            result = UserCategoryRestoreApplyResult.Failure
        } finally {
            if (started) {
                try {
                    database.endTransaction()
                } catch (_: SQLiteException) {
                    result = UserCategoryRestoreApplyResult.Failure
                }
            }
        }
        return result
    }

    fun readArchivedMoveHistory(): List<io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord>? {
        return try {
            helper.readableDatabase.rawQuery(
                "SELECT entity_id, payload FROM restored_move_history ORDER BY entity_id", null,
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val record = MoveJournalMetadataMapper.fromHistoryPayload(cursor.getString(1))
                        require(record.entityId == cursor.getString(0))
                        add(record)
                    }
                }
            }
        } catch (_: RuntimeException) {
            null
        } catch (_: java.io.IOException) {
            null
        }
    }

    override fun close() {
        helper.close()
    }

    private fun writableDatabaseOrNull(): SQLiteDatabase? = try {
        helper.writableDatabase
    } catch (_: SQLiteException) {
        null
    }

    companion object {
        const val DATABASE_NAME = "picadoosh_user_categories.db"
        const val DATABASE_VERSION = 2
        internal const val TEST_DATABASE_PREFIX = "dev_03a_test_"

        internal fun createForTest(
            context: Context,
            databaseName: String,
            databaseVersion: Int = DATABASE_VERSION,
        ): SQLiteUserCategoryStore {
            require(databaseName.startsWith(TEST_DATABASE_PREFIX))
            require(databaseName != DATABASE_NAME)
            require(databaseVersion > 0)
            return SQLiteUserCategoryStore(context, databaseName, databaseVersion)
        }

        private const val CATEGORY_TABLE = "user_category"
        private const val DECISION_TABLE = "category_decision"
    }
}

private fun SQLiteDatabase.readSnapshot(): UserCategorySnapshot {
    val categories = rawQuery(
        "SELECT * FROM user_category ORDER BY created_at, category_id",
        null,
    ).use { cursor ->
        buildList(cursor.count) {
            while (cursor.moveToNext()) add(cursor.toCategory())
        }
    }
    val decisions = rawQuery(
        "SELECT * FROM category_decision ORDER BY created_at, category_id, volume_name, media_store_id",
        null,
    ).use { cursor ->
        buildList(cursor.count) {
            while (cursor.moveToNext()) add(cursor.toDecision())
        }
    }
    return UserCategorySnapshot(categories, decisions)
}

private class UserCategoryOpenHelper(
    context: Context,
    databaseName: String,
    private val databaseVersion: Int,
) : SQLiteOpenHelper(
    context,
    databaseName,
    null,
    databaseVersion,
    FailClosedCategoryErrorHandler,
) {
    override fun onConfigure(database: SQLiteDatabase) {
        database.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(database: SQLiteDatabase) {
        database.execSQL(CREATE_CATEGORY_TABLE)
        database.execSQL(CREATE_DECISION_TABLE)
        if (databaseVersion >= 2) database.execSQL(CREATE_MOVE_HISTORY_TABLE)
    }

    override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion == 1 && newVersion == 2) {
            database.execSQL(CREATE_MOVE_HISTORY_TABLE)
            return
        }
        throw SQLiteException("No approved category migration from $oldVersion to $newVersion")
    }

    override fun onDowngrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw SQLiteException("Category downgrade from $oldVersion to $newVersion is not supported")
    }

    private companion object {
        const val CREATE_MOVE_HISTORY_TABLE = """
            CREATE TABLE restored_move_history (
                entity_id TEXT PRIMARY KEY NOT NULL,
                payload TEXT NOT NULL
            )
        """
        const val CREATE_CATEGORY_TABLE = """
            CREATE TABLE user_category (
                category_id TEXT PRIMARY KEY NOT NULL,
                display_name TEXT NOT NULL,
                normalized_name TEXT UNIQUE NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                revision INTEGER NOT NULL
            )
        """

        const val CREATE_DECISION_TABLE = """
            CREATE TABLE category_decision (
                category_id TEXT NOT NULL REFERENCES user_category(category_id),
                volume_name TEXT NOT NULL,
                media_store_id INTEGER NOT NULL,
                content_uri TEXT NOT NULL,
                media_kind TEXT NOT NULL,
                modified_seconds INTEGER NOT NULL,
                size_bytes INTEGER NOT NULL,
                decision_kind TEXT NOT NULL,
                evidence_vector_space TEXT,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                revision INTEGER NOT NULL,
                PRIMARY KEY (category_id, volume_name, media_store_id)
            )
        """
    }
}

private object FailClosedCategoryErrorHandler : DatabaseErrorHandler {
    override fun onCorruption(database: SQLiteDatabase) {
        throw SQLiteException("User category corruption detected; automatic deletion is forbidden")
    }
}

private fun SQLiteDatabase.categoryExists(id: UserCategoryId): Boolean = rawQuery(
    "SELECT 1 FROM user_category WHERE category_id = ? LIMIT 1",
    arrayOf(id.value),
).use(Cursor::moveToFirst)

private fun SQLiteDatabase.readCategoryById(id: UserCategoryId): UserCategory? = rawQuery(
    "SELECT * FROM user_category WHERE category_id = ? LIMIT 1",
    arrayOf(id.value),
).use { cursor -> if (cursor.moveToFirst()) cursor.toCategory() else null }

private fun SQLiteDatabase.readCategoryByName(normalizedName: String): UserCategory? = rawQuery(
    "SELECT * FROM user_category WHERE normalized_name = ? LIMIT 1",
    arrayOf(normalizedName),
).use { cursor -> if (cursor.moveToFirst()) cursor.toCategory() else null }

private fun SQLiteDatabase.readDecision(
    categoryId: UserCategoryId,
    media: CategoryMediaIdentity,
): CategoryDecision? {
    return rawQuery(
        "SELECT * FROM category_decision " +
            "WHERE category_id = ? AND volume_name = ? AND media_store_id = ? LIMIT 1",
        arrayOf(categoryId.value, media.volumeName, media.mediaStoreId.toString()),
    ).use { cursor -> if (cursor.moveToFirst()) cursor.toDecision() else null }
}

private fun UserCategory.toValues(): ContentValues = ContentValues().apply {
    put("category_id", id.value)
    put("display_name", displayName)
    put("normalized_name", normalizedName)
    put("created_at", createdAtEpochMillis)
    put("updated_at", updatedAtEpochMillis)
    put("revision", revision)
}

private fun CategoryDecision.toValues(): ContentValues = ContentValues().apply {
    put("category_id", categoryId.value)
    put("volume_name", media.volumeName)
    put("media_store_id", media.mediaStoreId)
    put("content_uri", media.contentUri)
    put("media_kind", media.kind.name)
    put("modified_seconds", media.modifiedEpochSeconds)
    put("size_bytes", media.sizeBytes)
    put("decision_kind", kind.name)
    if (evidenceVectorSpaceId == null) putNull("evidence_vector_space") else {
        put("evidence_vector_space", evidenceVectorSpaceId)
    }
    put("created_at", createdAtEpochMillis)
    put("updated_at", updatedAtEpochMillis)
    put("revision", revision)
}

private fun CategoryDecision.hasSameIntentAs(other: CategoryDecision): Boolean =
    categoryId == other.categoryId &&
        media == other.media &&
        kind == other.kind

private fun Cursor.toCategory(): UserCategory = UserCategory(
    id = UserCategoryId(requiredString("category_id")),
    displayName = requiredString("display_name"),
    normalizedName = requiredString("normalized_name"),
    createdAtEpochMillis = requiredLong("created_at"),
    updatedAtEpochMillis = requiredLong("updated_at"),
    revision = requiredLong("revision"),
)

private fun Cursor.toDecision(): CategoryDecision = CategoryDecision(
    categoryId = UserCategoryId(requiredString("category_id")),
    media = CategoryMediaIdentity(
        volumeName = requiredString("volume_name"),
        mediaStoreId = requiredLong("media_store_id"),
        contentUri = requiredString("content_uri"),
        kind = enumValueOf(requiredString("media_kind")),
        modifiedEpochSeconds = requiredLong("modified_seconds"),
        sizeBytes = requiredLong("size_bytes"),
    ),
    kind = enumValueOf(requiredString("decision_kind")),
    evidenceVectorSpaceId = nullableString("evidence_vector_space"),
    createdAtEpochMillis = requiredLong("created_at"),
    updatedAtEpochMillis = requiredLong("updated_at"),
    revision = requiredLong("revision"),
)

private fun Cursor.requiredString(column: String): String =
    getString(getColumnIndexOrThrow(column)) ?: error("Missing $column")

private fun Cursor.nullableString(column: String): String? =
    getColumnIndexOrThrow(column).let { index -> if (isNull(index)) null else getString(index) }

private fun Cursor.requiredLong(column: String): Long = getLong(getColumnIndexOrThrow(column))
