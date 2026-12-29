package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.BackupIdentityStatus
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataEntityType
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryStore

sealed interface UserCategoryBackupDecodeResult {
    data class Success(
        val snapshot: UserCategorySnapshot,
        val decisionProofs: Map<String, String>,
        val moveHistory: List<MetadataBackupRecord> = emptyList(),
    ) : UserCategoryBackupDecodeResult

    data object UnsupportedContent : UserCategoryBackupDecodeResult

    data object Malformed : UserCategoryBackupDecodeResult
}

/**
 * Strict portable decoder for user-owned category metadata. Derived source-folder categories,
 * media bytes, model files and AI index records are never accepted by this codec.
 */
object UserCategoryBackupDecoder {
    fun decode(snapshot: MetadataSnapshot): UserCategoryBackupDecodeResult {
        return try {
            if (snapshot.records.any {
                it.entityType != MetadataEntityType.CATEGORY &&
                    it.entityType != MetadataEntityType.USER_LABEL &&
                    it.entityType != MetadataEntityType.MOVE_JOURNAL
            }
            ) {
                return UserCategoryBackupDecodeResult.UnsupportedContent
            }
            val categories = snapshot.records
                .filter { it.entityType == MetadataEntityType.CATEGORY }
                .map(UserCategoryMetadataMapper::decodeCategory)
            val decisionRecords = snapshot.records
                .filter { it.entityType == MetadataEntityType.USER_LABEL }
            val decisions = decisionRecords.map(UserCategoryMetadataMapper::decodeDecision)
            val proofs = decisionRecords.mapNotNull { record ->
                val identity = record.mediaIdentity ?: return@mapNotNull null
                if (identity.status != BackupIdentityStatus.VERIFIED) return@mapNotNull null
                val hash = identity.contentSha256 ?: return@mapNotNull null
                require(identity.mediaUuid == "sha256:$hash")
                record.entityId to hash.uppercase()
            }.toMap()
            UserCategoryBackupDecodeResult.Success(
                snapshot = UserCategorySnapshot(categories, decisions),
                decisionProofs = proofs,
                moveHistory = snapshot.records.filter { it.entityType == MetadataEntityType.MOVE_JOURNAL }
                    .onEach { MoveJournalMetadataMapper.decodeHistory(it) },
            )
        } catch (_: IllegalArgumentException) {
            UserCategoryBackupDecodeResult.Malformed
        } catch (_: IllegalStateException) {
            UserCategoryBackupDecodeResult.Malformed
        } catch (_: java.io.IOException) {
            UserCategoryBackupDecodeResult.Malformed
        }
    }
}

enum class UserCategoryRestoreIssue {
    UNSUPPORTED_CONTENT,
    MALFORMED_CONTENT,
    STORAGE_UNAVAILABLE,
}

sealed interface UserCategoryRestorePlanResult {
    data class Ready(val plan: UserCategoryRestorePlan) : UserCategoryRestorePlanResult

    data class Rejected(val issue: UserCategoryRestoreIssue) : UserCategoryRestorePlanResult
}

data class UserCategoryRestorePlan(
    val expectedCurrent: UserCategorySnapshot,
    val categoriesToAdd: List<UserCategory>,
    val decisionsToAdd: List<CategoryDecision>,
    val unchangedCount: Int,
    val conflictEntityIds: List<String>,
    val reviewEntityIds: List<String>,
    val moveHistoryToAdd: List<MetadataBackupRecord> = emptyList(),
) {
    val appliedCount: Int
        get() = categoriesToAdd.size + decisionsToAdd.size + moveHistoryToAdd.size

    val skippedCount: Int
        get() = unchangedCount + conflictEntityIds.size + reviewEntityIds.size
}

/**
 * Produces a non-destructive merge plan. Media-bound decisions are eligible only when the Android
 * layer has revalidated their exact MediaStore identity and SHA-256 proof. Nothing is deleted or
 * rebound by filename.
 */
class UserCategoryRestorePlanner(private val store: UserCategoryStore) {
    fun preview(
        snapshot: MetadataSnapshot,
        verifiedDecisionEntityIds: Set<String>,
    ): UserCategoryRestorePlanResult {
        val decoded = when (val decoded = UserCategoryBackupDecoder.decode(snapshot)) {
            is UserCategoryBackupDecodeResult.Success -> decoded
            UserCategoryBackupDecodeResult.UnsupportedContent -> return UserCategoryRestorePlanResult.Rejected(
                UserCategoryRestoreIssue.UNSUPPORTED_CONTENT,
            )
            UserCategoryBackupDecodeResult.Malformed -> return UserCategoryRestorePlanResult.Rejected(
                UserCategoryRestoreIssue.MALFORMED_CONTENT,
            )
        }
        val incoming = decoded.snapshot
        val storedHistory = if (decoded.moveHistory.isEmpty()) emptyList() else
            (store as? SQLiteUserCategoryStore)?.readArchivedMoveHistory()
                ?: return UserCategoryRestorePlanResult.Rejected(UserCategoryRestoreIssue.STORAGE_UNAVAILABLE)
        val current = when (val read = store.readAll()) {
            is UserCategoryReadResult.Success -> read.snapshot
            UserCategoryReadResult.Corrupt,
            UserCategoryReadResult.Failure,
            -> return UserCategoryRestorePlanResult.Rejected(
                UserCategoryRestoreIssue.STORAGE_UNAVAILABLE,
            )
        }

        val categoriesToAdd = mutableListOf<UserCategory>()
        val conflictIds = linkedSetOf<String>()
        var unchanged = 0
        val archived = storedHistory.associateBy { it.entityId }
        val historyToAdd = decoded.moveHistory.filter { record ->
            val existing = archived[record.entityId]
            when {
                existing == null -> true
                existing == record -> { unchanged++; false }
                else -> { conflictIds += "move-history:${record.entityId}"; false }
            }
        }
        val currentCategoriesById = current.categories.associateBy(UserCategory::id)
        val currentCategoriesByName = current.categories.associateBy(UserCategory::normalizedName)
        incoming.categories.forEach { category ->
            val byId = currentCategoriesById[category.id]
            val byName = currentCategoriesByName[category.normalizedName]
            when {
                byId == category && (byName == null || byName.id == category.id) -> unchanged++
                byId != null || byName != null -> conflictIds += "category:${category.id.value}"
                else -> categoriesToAdd += category
            }
        }

        val availableCategoryIds = current.categories.mapTo(hashSetOf()) { it.id }.apply {
            addAll(categoriesToAdd.map { it.id })
        }
        val decisionsToAdd = mutableListOf<CategoryDecision>()
        val reviewIds = linkedSetOf<String>()
        val currentDecisionsByIdentity = current.decisions.associateBy {
            it.categoryId to it.media.stableKey
        }
        incoming.decisions.forEach { decision ->
            val entityId = decision.backupEntityId()
            if (decision.categoryId !in availableCategoryIds ||
                "category:${decision.categoryId.value}" in conflictIds
            ) {
                conflictIds += entityId
                return@forEach
            }
            val existing = currentDecisionsByIdentity[
                decision.categoryId to decision.media.stableKey
            ]
            when {
                existing?.hasSameIntentAs(decision) == true -> unchanged++
                existing != null -> conflictIds += entityId
                entityId !in verifiedDecisionEntityIds -> reviewIds += entityId
                else -> decisionsToAdd += decision
            }
        }

        return UserCategoryRestorePlanResult.Ready(
            UserCategoryRestorePlan(
                expectedCurrent = current,
                categoriesToAdd = categoriesToAdd,
                decisionsToAdd = decisionsToAdd,
                unchangedCount = unchanged,
                conflictEntityIds = conflictIds.toList(),
                reviewEntityIds = reviewIds.toList(),
                moveHistoryToAdd = historyToAdd,
            ),
        )
    }
}

sealed interface UserCategoryRestoreApplyResult {
    data class Applied(val categoryCount: Int, val decisionCount: Int, val moveHistoryCount: Int = 0) :
        UserCategoryRestoreApplyResult

    data object NoChanges : UserCategoryRestoreApplyResult

    data object Conflict : UserCategoryRestoreApplyResult

    data object Failure : UserCategoryRestoreApplyResult
}

interface UserCategoryRestoreTarget {
    fun applyRestorePlan(plan: UserCategoryRestorePlan): UserCategoryRestoreApplyResult
}

private fun CategoryDecision.backupEntityId(): String = listOf(
    categoryId.value,
    media.volumeName,
    media.mediaStoreId.toString(),
).joinToString("/")

private fun CategoryDecision.hasSameIntentAs(other: CategoryDecision): Boolean =
    categoryId == other.categoryId && media == other.media && kind == other.kind
