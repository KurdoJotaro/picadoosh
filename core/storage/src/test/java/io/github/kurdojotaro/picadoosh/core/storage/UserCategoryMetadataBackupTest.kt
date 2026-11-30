package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.AtomicMetadataRestoreStore
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataEntityType
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataRestoreCoordinator
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataRestoreDisposition
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataStoreReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataStoreReplaceResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryStore
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryWriteResult
import org.junit.Assert.assertEquals
import org.junit.Test

class UserCategoryMetadataBackupTest {
    @Test
    fun snapshotEncryptsManualLabelWithoutVectorSpaceAndRequiresReviewForUnhashedMedia() {
        val category = UserCategory(UserCategoryId("category-1"), "Kediler", createdAtEpochMillis = 10)
        val decision = CategoryDecision(
            category.id,
            CategoryMediaIdentity(
                "external_primary",
                7,
                "content://media/external_primary/images/media/7",
                MediaKind.IMAGE,
                20,
                30,
            ),
            CategoryDecisionKind.ACCEPTED_LABEL,
            null,
            40,
        )
        val result = UserCategorySnapshotService(
            SnapshotOnlyStore(UserCategorySnapshot(listOf(category), listOf(decision))),
        ).createSnapshot(50, "installation-1") as UserCategorySnapshotResult.Success

        assertEquals(
            listOf(MetadataEntityType.CATEGORY, MetadataEntityType.USER_LABEL),
            result.snapshot.canonicalRecords().map { it.entityType },
        )
        assertEquals(
            MetadataRestoreDisposition.REVIEW_NEEDED,
            MetadataRestoreCoordinator(EmptyMetadataStore).preview(result.snapshot).disposition,
        )

        val password = "synthetic category backup password".toCharArray()
        var entropyCursor = 1
        val codec = EncryptedMetadataSnapshotCodec(
            policy = MetadataCryptoPolicy(
                pbkdf2Iterations = 10_000,
                minimumAcceptedIterations = 10_000,
            ),
            entropy = SnapshotEntropySource { size ->
                ByteArray(size) { index -> (entropyCursor + index).toByte() }
                    .also { entropyCursor += size + 1 }
            },
        )
        val encrypted = codec.encrypt(result.snapshot, password)
        assertEquals(
            MetadataSnapshotReadResult.Success(result.snapshot.canonicalized()),
            codec.decrypt(encrypted, password),
        )
    }
}

private fun io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot.canonicalized() =
    copy(records = canonicalRecords())

private class SnapshotOnlyStore(private val snapshot: UserCategorySnapshot) : UserCategoryStore {
    override fun readAll() = UserCategoryReadResult.Success(snapshot)
    override fun createWithPositiveExample(
        category: UserCategory,
        positiveExample: CategoryDecision,
    ) = UserCategoryWriteResult.Failure
    override fun recordDecision(decision: CategoryDecision) = UserCategoryWriteResult.Failure
    override fun recordDecisions(decisions: List<CategoryDecision>) = UserCategoryWriteResult.Failure
    override fun close() = Unit
}

private object EmptyMetadataStore : AtomicMetadataRestoreStore {
    override fun readAll() = MetadataStoreReadResult.Success(emptyList())
    override fun replaceAllAtomically(
        expectedCurrent: List<io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord>,
        replacement: List<io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord>,
    ) = MetadataStoreReplaceResult.Failure
}
