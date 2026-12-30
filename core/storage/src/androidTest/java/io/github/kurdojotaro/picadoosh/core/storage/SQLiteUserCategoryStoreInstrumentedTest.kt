package io.github.kurdojotaro.picadoosh.core.storage

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationLink
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.SafeMoveRequest
import io.github.kurdojotaro.picadoosh.core.contracts.MediaStoreVolumeSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveCheckEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveEvidenceOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveFingerprintVerification
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemPhase
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MovePreconditions
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetOptionId
import io.github.kurdojotaro.picadoosh.core.contracts.PostUpdateResolution
import io.github.kurdojotaro.picadoosh.core.contracts.ProductionMovePolicy
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreListResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryWriteResult
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SQLiteUserCategoryStoreInstrumentedTest {
    private lateinit var context: Context
    private val databases = mutableSetOf<String>()

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
    }

    @After
    fun tearDown() {
        databases.forEach { name ->
            require(name.startsWith(SQLiteUserCategoryStore.TEST_DATABASE_PREFIX))
            context.deleteDatabase(name)
        }
    }

    @Test
    fun categoryAndDecisionsSurviveCloseAndExactReplayIsIdempotent() {
        val name = testDatabase("reopen")
        val category = category("Üniversite")
        val positive = decision(category.id, media(1), CategoryDecisionKind.POSITIVE_EXAMPLE)
        SQLiteUserCategoryStore.createForTest(context, name).use { store ->
            assertEquals(
                UserCategoryWriteResult.Applied,
                store.createWithPositiveExample(category, positive),
            )
            assertEquals(
                UserCategoryWriteResult.NoChanges,
                store.createWithPositiveExample(category, positive),
            )
            assertEquals(
                UserCategoryWriteResult.Applied,
                store.recordDecision(
                    decision(category.id, media(2), CategoryDecisionKind.ACCEPTED_LABEL),
                ),
            )
        }

        SQLiteUserCategoryStore.createForTest(context, name).use { reopened ->
            val snapshot = (reopened.readAll() as UserCategoryReadResult.Success).snapshot
            assertEquals(listOf(category), snapshot.categories)
            assertEquals(2, snapshot.decisions.size)
        }
    }

    @Test
    fun conflictingNameRollsBackAndDoesNotCreateOrphanDecision() {
        val name = testDatabase("rollback")
        SQLiteUserCategoryStore.createForTest(context, name).use { store ->
            val first = category("Kediler", "category-1")
            assertEquals(
                UserCategoryWriteResult.Applied,
                store.createWithPositiveExample(
                    first,
                    decision(first.id, media(1), CategoryDecisionKind.POSITIVE_EXAMPLE),
                ),
            )
            val duplicateName = category("KEDİLER", "category-2")
            assertEquals(
                UserCategoryWriteResult.Conflict,
                store.createWithPositiveExample(
                    duplicateName,
                    decision(duplicateName.id, media(2), CategoryDecisionKind.POSITIVE_EXAMPLE),
                ),
            )
            val snapshot = (store.readAll() as UserCategoryReadResult.Success).snapshot
            assertEquals(listOf(first), snapshot.categories)
            assertEquals(listOf(1L), snapshot.decisions.map { it.media.mediaStoreId })
        }
    }

    @Test
    fun changedIdentityAndChangedDecisionCannotSilentlyReplaceHumanChoice() {
        val name = testDatabase("identity")
        SQLiteUserCategoryStore.createForTest(context, name).use { store ->
            val category = category("Belgeler")
            val original = decision(
                category.id,
                media(7),
                CategoryDecisionKind.POSITIVE_EXAMPLE,
            )
            assertEquals(
                UserCategoryWriteResult.Applied,
                store.createWithPositiveExample(category, original),
            )
            assertEquals(
                UserCategoryWriteResult.IdentityConflict,
                store.recordDecision(
                    decision(
                        category.id,
                        media(7, modified = 99),
                        CategoryDecisionKind.ACCEPTED_LABEL,
                    ),
                ),
            )
            assertEquals(
                UserCategoryWriteResult.Conflict,
                store.recordDecision(
                    decision(category.id, media(7), CategoryDecisionKind.REJECTED_SUGGESTION),
                ),
            )
        }
    }

    @Test
    fun batchDecisionWriteIsAtomicPersistentAndIdempotent() {
        val name = testDatabase("batch")
        val category = category("Kediler")
        val positive = decision(category.id, media(1), CategoryDecisionKind.POSITIVE_EXAMPLE)
        val accepted = decision(category.id, media(2), CategoryDecisionKind.ACCEPTED_LABEL)
        val rejected = decision(category.id, media(3), CategoryDecisionKind.REJECTED_SUGGESTION)
        SQLiteUserCategoryStore.createForTest(context, name).use { store ->
            assertEquals(
                UserCategoryWriteResult.Applied,
                store.createWithPositiveExample(category, positive),
            )
            assertEquals(
                UserCategoryWriteResult.Applied,
                store.recordDecisions(listOf(accepted, rejected)),
            )
            assertEquals(
                UserCategoryWriteResult.NoChanges,
                store.recordDecisions(
                    listOf(
                        accepted.copy(createdAtEpochMillis = 99, updatedAtEpochMillis = 99),
                        rejected.copy(
                            evidenceVectorSpaceId = "space-b",
                            createdAtEpochMillis = 99,
                            updatedAtEpochMillis = 99,
                        ),
                    ),
                ),
            )
            assertEquals(
                UserCategoryWriteResult.Conflict,
                store.recordDecisions(
                    listOf(
                        decision(category.id, media(4), CategoryDecisionKind.ACCEPTED_LABEL),
                        rejected.copy(kind = CategoryDecisionKind.ACCEPTED_LABEL),
                    ),
                ),
            )
            val ids = (store.readAll() as UserCategoryReadResult.Success).snapshot.decisions
                .map { it.media.mediaStoreId }
            assertEquals(listOf(1L, 2L, 3L), ids)
        }

        SQLiteUserCategoryStore.createForTest(context, name).use { reopened ->
            val snapshot = (reopened.readAll() as UserCategoryReadResult.Success).snapshot
            assertEquals(listOf(1L, 2L, 3L), snapshot.decisions.map { it.media.mediaStoreId })
        }
    }

    @Test
    fun manualSamePhotoInTwoCategoriesReopensAtomicallyAndPreservesRejection() {
        val name = testDatabase("manual_categories")
        val first = category("Seyahat", "manual-first")
        val second = category("Aile", "manual-second")
        val target = media(2001)
        val firstLabel = decision(first.id, target, CategoryDecisionKind.ACCEPTED_LABEL)
            .copy(evidenceVectorSpaceId = null)
        val secondLabel = firstLabel.copy(categoryId = second.id)
        val rejected = decision(second.id, media(2002), CategoryDecisionKind.REJECTED_SUGGESTION)

        SQLiteUserCategoryStore.createForTest(context, name).use { store ->
            assertEquals(UserCategoryWriteResult.Applied, store.createWithPositiveExample(
                first, decision(first.id, media(1), CategoryDecisionKind.POSITIVE_EXAMPLE),
            ))
            assertEquals(UserCategoryWriteResult.Applied, store.createWithPositiveExample(
                second, decision(second.id, media(2), CategoryDecisionKind.POSITIVE_EXAMPLE),
            ))
            assertEquals(UserCategoryWriteResult.Applied, store.recordDecision(rejected))
            assertEquals(UserCategoryWriteResult.Conflict, store.recordDecisions(listOf(
                firstLabel, rejected.copy(kind = CategoryDecisionKind.ACCEPTED_LABEL),
            )))
            val afterConflict = (store.readAll() as UserCategoryReadResult.Success).snapshot
            assertTrue(afterConflict.decisions.none { it.media == target })
            assertEquals(UserCategoryWriteResult.Applied, store.recordDecisions(listOf(firstLabel, secondLabel)))
            assertEquals(UserCategoryWriteResult.NoChanges, store.recordDecisions(listOf(firstLabel, secondLabel)))
        }
        SQLiteUserCategoryStore.createForTest(context, name).use { store ->
            val snapshot = (store.readAll() as UserCategoryReadResult.Success).snapshot
            assertEquals(setOf(firstLabel, secondLabel), snapshot.decisions.filter { it.media == target }.toSet())
            assertEquals(rejected, snapshot.decisions.single { it.media == rejected.media })
        }
    }

    @Test
    fun versionOneDecisionsSurviveAndRestoredMovesRemainArchived() {
        val name = testDatabase("history")
        val category = category("Yedek")
        val example = decision(category.id, media(1), CategoryDecisionKind.POSITIVE_EXAMPLE)
        SQLiteUserCategoryStore.createForTest(context, name, databaseVersion = 1).use { store ->
            assertEquals(UserCategoryWriteResult.Applied, store.createWithPositiveExample(category, example))
        }
        val request = SafeMoveRequest(
                MoveOperationLink(MoveOperationId("history-only")),
                MoveSourceIdentity(MoveItemId("external_primary:1"),
                    "content://media/external_primary/images/media/1", "external_primary", 1),
                MoveSourceRevision("test.jpg", "Pictures/", 10, 1, 1),
                MoveTarget("external_primary", "DCIM/Silinecekler/", "test.jpg"),
        )
        val volume = MediaStoreVolumeSnapshot("external_primary", "test-version", 3)
        val approval = MoveApprovalEvidence(request, MoveTargetOptionId("ST-01-A"),
            MediaKind.IMAGE, "image/jpeg", volume, expectedOwnerPackageName = "other.owner")
        val before = MoveCheckEvidence(request.scope, MoveEvidenceOutcome.MATCHED_PRE_UPDATE,
            volume, 1, MoveQueryVisibility.COMPLETE, 0, MoveFingerprintVerification.SELECTED_CONTENT_MATCHED,
            "a".repeat(64), "Pictures/", "test.jpg", 4, "other.owner")
        val prior = MoveJournalRecord.initial(request, 1, "other-installation", approval).copy(
            phase = MoveItemPhase.POST_UPDATE_VERIFIED,
            itemOutcome = MoveItemOutcome.SUCCEEDED, operationOutcome = MoveOperationOutcome.SUCCEEDED,
            userApproved = true, userApprovalAtEpochMillis = 2, writeAuthorized = true,
            writeAuthorizationAtEpochMillis = 3, checkedPreconditions = MovePreconditions(true, true, true, true, true, true, true),
            preconditionsCheckedAtEpochMillis = 4, journalPersistedAtEpochMillis = 5,
            updateDispatchedAtEpochMillis = 6, postUpdateResolution = PostUpdateResolution.TARGET_STATE_VERIFIED,
            postUpdateResolvedAtEpochMillis = 7, updatedAtEpochMillis = 7, recordVersion = 6,
            preflightEvidence = before,
            postflightEvidence = before.copy(outcome = MoveEvidenceOutcome.TARGET_VERIFIED,
                itemGenerationModified = 2, targetCandidateCount = 1,
                observedRelativePath = request.target.relativePath, checkedAtEpochMillis = 7),
        )
        val historical = MoveJournalMetadataMapper.toMetadataRecord(prior)
        val codec = EncryptedMetadataSnapshotCodec()
        val password = "synthetic-history-test".toCharArray()
        val incoming = try {
            val encrypted = codec.encrypt(MetadataSnapshot(1, 1, "other-installation", listOf(historical)), password)
            (codec.decrypt(encrypted, password) as MetadataSnapshotReadResult.Success).snapshot
        } finally {
            password.fill('\u0000')
        }
        SQLiteUserCategoryStore.createForTest(context, name).use { store ->
            val planner = UserCategoryRestorePlanner(store)
            val plan = (planner.preview(incoming, emptySet()) as UserCategoryRestorePlanResult.Ready).plan
            assertEquals(emptyList<Any>(), store.readArchivedMoveHistory())
            assertEquals(UserCategoryRestoreApplyResult.Applied(0, 0, 1), store.applyRestorePlan(plan))
            assertEquals(listOf(historical), store.readArchivedMoveHistory())
            val repeat = (planner.preview(incoming, emptySet()) as UserCategoryRestorePlanResult.Ready).plan
            assertEquals(0, repeat.appliedCount)
            assertEquals(1, repeat.unchangedCount)
            assertEquals(listOf(example), (store.readAll() as UserCategoryReadResult.Success).snapshot.decisions)
        }
        val undo = approval.copy(
            request = request.copy(
                operation = MoveOperationLink(MoveOperationId("undo"), request.operation.operationId),
                approvedRevision = request.approvedRevision.copy(relativePath = request.target.relativePath, generationModified = 2),
                target = request.target.copy(relativePath = "Pictures/"),
            ),
            approvedTargetOptionId = MoveTargetOptionId(ProductionMovePolicy.UNDO_OPTION),
        )
        assertTrue(ProductionMovePolicy { prior }.policyFor(undo) != null)
        val activeName = SQLiteMoveJournalStore.TEST_DATABASE_PREFIX + "safety_" + System.nanoTime() + ".db"
        try {
            SQLiteMoveJournalStore.createForTest(context, activeName).use { active ->
                val rows = (active.readAll() as JournalStoreListResult.Found).records
                assertTrue(rows.isEmpty())
                assertEquals(null, ProductionMovePolicy { id ->
                    rows.singleOrNull { it.request.operation.operationId == id }
                }.policyFor(undo))
            }
        } finally {
            context.deleteDatabase(activeName)
        }
    }

    @Test
    fun unknownSchemaVersionIsRejectedWithoutDeletingDatabase() {
        val name = testDatabase("schema")
        SQLiteUserCategoryStore.createForTest(context, name).use { store ->
            val category = category("Seyahat")
            assertEquals(
                UserCategoryWriteResult.Applied,
                store.createWithPositiveExample(
                    category,
                    decision(category.id, media(1), CategoryDecisionKind.POSITIVE_EXAMPLE),
                ),
            )
        }
        val databaseFile = context.getDatabasePath(name)
        SQLiteUserCategoryStore.createForTest(context, name, databaseVersion = 3).use { newer ->
            assertEquals(UserCategoryReadResult.Failure, newer.readAll())
        }

        assertTrue(databaseFile.exists())
        SQLiteUserCategoryStore.createForTest(context, name).use { originalVersion ->
            val snapshot = (originalVersion.readAll() as UserCategoryReadResult.Success).snapshot
            assertEquals(listOf("Seyahat"), snapshot.categories.map(UserCategory::displayName))
        }
    }

    private fun testDatabase(suffix: String): String =
        "${SQLiteUserCategoryStore.TEST_DATABASE_PREFIX}${suffix}_${System.nanoTime()}.db"
            .also(databases::add)

    private fun category(
        name: String,
        id: String = "category-1",
    ) = UserCategory(
        id = UserCategoryId(id),
        displayName = name,
        createdAtEpochMillis = 10,
    )

    private fun media(id: Long, modified: Long = 20) = CategoryMediaIdentity(
        volumeName = "external_primary",
        mediaStoreId = id,
        contentUri = "content://media/external_primary/images/media/$id",
        kind = MediaKind.IMAGE,
        modifiedEpochSeconds = modified,
        sizeBytes = 30,
    )

    private fun decision(
        categoryId: UserCategoryId,
        media: CategoryMediaIdentity,
        kind: CategoryDecisionKind,
    ) = CategoryDecision(
        categoryId = categoryId,
        media = media,
        kind = kind,
        evidenceVectorSpaceId = "space-a",
        createdAtEpochMillis = 40,
    )
}
