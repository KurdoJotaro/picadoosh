package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataEntityType
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryStore
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryWriteResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserCategoryBackupRestoreTest {
    @Test
    fun `unicode categories and verified decisions round trip through portable records`() {
        val source = snapshot(categoryName = "İstanbul'daki Kediler 🐈")
        val service = UserCategorySnapshotService(FakeCategoryStore(source))

        val result = service.createSnapshot(
            createdAtEpochMillis = 99,
            sourceInstallationId = "install-a",
            contentHashesByStableKey = mapOf("external_primary:42" to HASH),
        ) as UserCategorySnapshotResult.Success
        val decoded = UserCategoryBackupDecoder.decode(result.snapshot)
            as UserCategoryBackupDecodeResult.Success

        assertEquals(source, decoded.snapshot)
        assertEquals(mapOf("category/external_primary/42" to HASH), decoded.decisionProofs)
    }

    @Test
    fun `restore plan adds safe records and keeps unresolved decisions for review`() {
        val incoming = snapshot(twoDecisions = true)
        val backup = UserCategorySnapshotService(FakeCategoryStore(incoming)).createSnapshot(
            createdAtEpochMillis = 99,
            sourceInstallationId = "install-a",
            contentHashesByStableKey = mapOf("external_primary:42" to HASH),
        ) as UserCategorySnapshotResult.Success

        val result = UserCategoryRestorePlanner(FakeCategoryStore(emptySnapshot())).preview(
            backup.snapshot,
            verifiedDecisionEntityIds = setOf("category/external_primary/42"),
        ) as UserCategoryRestorePlanResult.Ready

        assertEquals(1, result.plan.categoriesToAdd.size)
        assertEquals(listOf(42L), result.plan.decisionsToAdd.map { it.media.mediaStoreId })
        assertEquals(listOf("category/external_primary/43"), result.plan.reviewEntityIds)
        assertEquals(2, result.plan.appliedCount)
        assertEquals(1, result.plan.skippedCount)
    }

    @Test
    fun `replaying same decisions is idempotent even without media rebind`() {
        val current = snapshot()
        val backup = UserCategorySnapshotService(FakeCategoryStore(current)).createSnapshot(
            createdAtEpochMillis = 99,
            sourceInstallationId = "install-a",
        ) as UserCategorySnapshotResult.Success

        val result = UserCategoryRestorePlanner(FakeCategoryStore(current)).preview(
            backup.snapshot,
            verifiedDecisionEntityIds = emptySet(),
        ) as UserCategoryRestorePlanResult.Ready

        assertTrue(result.plan.categoriesToAdd.isEmpty())
        assertTrue(result.plan.decisionsToAdd.isEmpty())
        assertEquals(2, result.plan.unchangedCount)
        assertTrue(result.plan.reviewEntityIds.isEmpty())
    }

    @Test
    fun `category name conflict never overwrites current data`() {
        val incoming = snapshot(categoryName = "Kediler")
        val current = UserCategorySnapshot(
            categories = listOf(category("other", "Kediler")),
            decisions = emptyList(),
        )
        val backup = UserCategorySnapshotService(FakeCategoryStore(incoming)).createSnapshot(
            createdAtEpochMillis = 99,
            sourceInstallationId = "install-a",
            contentHashesByStableKey = mapOf("external_primary:42" to HASH),
        ) as UserCategorySnapshotResult.Success

        val result = UserCategoryRestorePlanner(FakeCategoryStore(current)).preview(
            backup.snapshot,
            verifiedDecisionEntityIds = setOf("category/external_primary/42"),
        ) as UserCategoryRestorePlanResult.Ready

        assertTrue(result.plan.categoriesToAdd.isEmpty())
        assertTrue(result.plan.decisionsToAdd.isEmpty())
        assertEquals(
            listOf("category:category", "category/external_primary/42"),
            result.plan.conflictEntityIds,
        )
    }

    @Test
    fun `unexpected metadata entity is rejected instead of partially restored`() {
        val categoryBackup = UserCategorySnapshotService(FakeCategoryStore(snapshot())).createSnapshot(
            createdAtEpochMillis = 99,
            sourceInstallationId = "install-a",
        ) as UserCategorySnapshotResult.Success
        val unsupported = categoryBackup.snapshot.copy(
            records = categoryBackup.snapshot.records + MetadataBackupRecord(
                entityType = MetadataEntityType.SETTING,
                entityId = "unexpected",
                revision = 0,
                payload = "value",
            ),
        )

        assertEquals(
            UserCategoryBackupDecodeResult.UnsupportedContent,
            UserCategoryBackupDecoder.decode(unsupported),
        )
    }

    @Test
    fun `ten thousand decisions produce one bounded deterministic restore plan`() {
        val category = category("large", "Büyük Kategori")
        val decisions = (1L..10_000L).map { mediaId ->
            decision(category.id, mediaId, CategoryDecisionKind.ACCEPTED_LABEL)
        }
        val incoming = UserCategorySnapshot(listOf(category), decisions)
        val hashes = decisions.associate { it.media.stableKey to HASH }
        val backup = UserCategorySnapshotService(FakeCategoryStore(incoming)).createSnapshot(
            createdAtEpochMillis = 99,
            sourceInstallationId = "install-a",
            contentHashesByStableKey = hashes,
        ) as UserCategorySnapshotResult.Success
        val verified = decisions.mapTo(hashSetOf()) {
            "large/${it.media.volumeName}/${it.media.mediaStoreId}"
        }

        val result = UserCategoryRestorePlanner(FakeCategoryStore(emptySnapshot())).preview(
            backup.snapshot,
            verifiedDecisionEntityIds = verified,
        ) as UserCategoryRestorePlanResult.Ready

        assertEquals(1, result.plan.categoriesToAdd.size)
        assertEquals(10_000, result.plan.decisionsToAdd.size)
        assertEquals(10_001, result.plan.appliedCount)
        assertEquals(0, result.plan.skippedCount)
    }

    private fun snapshot(
        categoryName: String = "Kediler",
        twoDecisions: Boolean = false,
    ): UserCategorySnapshot {
        val category = category("category", categoryName)
        val decisions = buildList {
            add(decision(category.id, 42, CategoryDecisionKind.POSITIVE_EXAMPLE))
            if (twoDecisions) add(decision(category.id, 43, CategoryDecisionKind.REJECTED_SUGGESTION))
        }
        return UserCategorySnapshot(listOf(category), decisions)
    }

    private fun emptySnapshot() = UserCategorySnapshot(emptyList(), emptyList())

    private fun category(id: String, name: String) = UserCategory(
        id = UserCategoryId(id),
        displayName = name,
        createdAtEpochMillis = 10,
        updatedAtEpochMillis = 11,
        revision = 2,
    )

    private fun decision(
        categoryId: UserCategoryId,
        mediaStoreId: Long,
        kind: CategoryDecisionKind,
    ) = CategoryDecision(
        categoryId = categoryId,
        media = CategoryMediaIdentity(
            volumeName = "external_primary",
            mediaStoreId = mediaStoreId,
            contentUri = "content://media/external_primary/images/media/$mediaStoreId",
            kind = MediaKind.IMAGE,
            modifiedEpochSeconds = 123,
            sizeBytes = 456,
        ),
        kind = kind,
        evidenceVectorSpaceId = "space-v1",
        createdAtEpochMillis = 20,
        updatedAtEpochMillis = 21,
        revision = 3,
    )

    private companion object {
        const val HASH = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"
    }
}

private class FakeCategoryStore(private val value: UserCategorySnapshot) : UserCategoryStore {
    override fun readAll() = UserCategoryReadResult.Success(value)

    override fun createWithPositiveExample(
        category: UserCategory,
        positiveExample: CategoryDecision,
    ) = UserCategoryWriteResult.Failure

    override fun recordDecision(decision: CategoryDecision) = UserCategoryWriteResult.Failure

    override fun recordDecisions(decisions: List<CategoryDecision>) =
        UserCategoryWriteResult.Failure

    override fun close() = Unit
}
