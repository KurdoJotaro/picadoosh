package io.github.kurdojotaro.picadoosh.core.storage

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SQLiteUserCategoryRestoreInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val databaseName = SQLiteUserCategoryStore.TEST_DATABASE_PREFIX +
        "restore_${UUID.randomUUID()}.db"

    @After
    fun cleanOnlyThisTestDatabase() {
        context.deleteDatabase(databaseName)
    }

    @Test
    fun restorePlanCommitsAtomicallyAndSurvivesReopen() {
        val category = category()
        val decision = decision(category.id)
        val manualLabel = decision.copy(
            media = decision.media.copy(
                mediaStoreId = 203,
                contentUri = "content://media/external_primary/images/media/203",
            ),
            kind = CategoryDecisionKind.ACCEPTED_LABEL,
            evidenceVectorSpaceId = null,
        )
        val empty = UserCategorySnapshot(emptyList(), emptyList())
        val plan = UserCategoryRestorePlan(
            expectedCurrent = empty,
            categoriesToAdd = listOf(category),
            decisionsToAdd = listOf(decision, manualLabel),
            unchangedCount = 0,
            conflictEntityIds = emptyList(),
            reviewEntityIds = emptyList(),
        )
        SQLiteUserCategoryStore.createForTest(context, databaseName).use { store ->
            assertEquals(
                UserCategoryRestoreApplyResult.Applied(1, 2),
                store.applyRestorePlan(plan),
            )
        }
        SQLiteUserCategoryStore.createForTest(context, databaseName).use { reopened ->
            assertEquals(
                UserCategoryReadResult.Success(
                    UserCategorySnapshot(listOf(category), listOf(decision, manualLabel)),
                ),
                reopened.readAll(),
            )
        }
    }

    @Test
    fun stalePreviewConflictsWithoutPartialInsertion() {
        val category = category()
        val decision = decision(category.id)
        val empty = UserCategorySnapshot(emptyList(), emptyList())
        SQLiteUserCategoryStore.createForTest(context, databaseName).use { store ->
            assertEquals(
                io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryWriteResult.Applied,
                store.createWithPositiveExample(category, decision),
            )
            assertEquals(
                UserCategoryRestoreApplyResult.Conflict,
                store.applyRestorePlan(
                    UserCategoryRestorePlan(
                        expectedCurrent = empty,
                        categoriesToAdd = listOf(category("other")),
                        decisionsToAdd = emptyList(),
                        unchangedCount = 0,
                        conflictEntityIds = emptyList(),
                        reviewEntityIds = emptyList(),
                    ),
                ),
            )
            assertEquals(
                UserCategoryReadResult.Success(
                    UserCategorySnapshot(listOf(category), listOf(decision)),
                ),
                store.readAll(),
            )
        }
    }

    private fun category(id: String = "category") = UserCategory(
        id = UserCategoryId(id),
        displayName = if (id == "category") "Kediler" else "Köpekler",
        createdAtEpochMillis = 10,
    )

    private fun decision(categoryId: UserCategoryId) = CategoryDecision(
        categoryId = categoryId,
        media = CategoryMediaIdentity(
            volumeName = "external_primary",
            mediaStoreId = 42,
            contentUri = "content://media/external_primary/images/media/42",
            kind = MediaKind.IMAGE,
            modifiedEpochSeconds = 123,
            sizeBytes = 456,
        ),
        kind = CategoryDecisionKind.POSITIVE_EXAMPLE,
        evidenceVectorSpaceId = "space-v1",
        createdAtEpochMillis = 20,
    )
}
