package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MetadataBackupContractTest {
    @Test
    fun `restore requires explicit user confirmation and applies atomically`() {
        val store = FakeStore()
        val coordinator = MetadataRestoreCoordinator(store)
        val snapshot = snapshot(verifiedRecord("label-1"))

        assertEquals(
            MetadataRestoreResult.UserConfirmationRequired,
            coordinator.restore(snapshot, userConfirmed = false),
        )
        assertTrue(store.records.isEmpty())

        assertEquals(MetadataRestoreResult.Applied, coordinator.restore(snapshot, true))
        assertEquals(snapshot.canonicalRecords(), store.records)
    }

    @Test
    fun `non-empty different target is a fail-closed conflict`() {
        val store = FakeStore(mutableListOf(verifiedRecord("current")))
        val coordinator = MetadataRestoreCoordinator(store)
        val snapshot = snapshot(verifiedRecord("incoming"))

        val preview = coordinator.preview(snapshot)

        assertEquals(MetadataRestoreDisposition.CONFLICT, preview.disposition)
        assertEquals(
            MetadataRestoreResult.Rejected(MetadataRestoreDisposition.CONFLICT),
            coordinator.restore(snapshot, true),
        )
        assertEquals(listOf("current"), store.records.map { it.entityId })
    }

    @Test
    fun `incomplete media identity requires review and is never auto-applied`() {
        val incomplete = verifiedRecord("journal-1").copy(
            mediaIdentity = BackupMediaIdentity(
                mediaUuid = "media-1",
                volumeName = "external_primary",
                mediaStoreIdAtBackup = 10,
                contentSha256 = null,
                status = BackupIdentityStatus.INCOMPLETE_IDENTITY,
            ),
        )
        val store = FakeStore()
        val coordinator = MetadataRestoreCoordinator(store)

        assertEquals(
            MetadataRestoreDisposition.REVIEW_NEEDED,
            coordinator.preview(snapshot(incomplete)).disposition,
        )
        assertTrue(store.records.isEmpty())
    }

    @Test
    fun `same records in different order are no changes`() {
        val first = verifiedRecord("a")
        val second = verifiedRecord("b")
        val store = FakeStore(mutableListOf(second, first))

        val result = MetadataRestoreCoordinator(store).preview(snapshot(first, second))

        assertEquals(MetadataRestoreDisposition.NO_CHANGES, result.disposition)
    }

    @Test
    fun `storage race after preview cannot overwrite newer state`() {
        val store = FakeStore().apply { conflictOnReplace = true }
        val coordinator = MetadataRestoreCoordinator(store)

        assertEquals(
            MetadataRestoreResult.Rejected(MetadataRestoreDisposition.CONFLICT),
            coordinator.restore(snapshot(verifiedRecord("incoming")), true),
        )
        assertTrue(store.records.isEmpty())
    }

    private class FakeStore(
        val records: MutableList<MetadataBackupRecord> = mutableListOf(),
    ) : AtomicMetadataRestoreStore {
        var conflictOnReplace = false

        override fun readAll(): MetadataStoreReadResult = MetadataStoreReadResult.Success(
            records.toList(),
        )

        override fun replaceAllAtomically(
            expectedCurrent: List<MetadataBackupRecord>,
            replacement: List<MetadataBackupRecord>,
        ): MetadataStoreReplaceResult {
            if (conflictOnReplace || records != expectedCurrent) {
                return MetadataStoreReplaceResult.Conflict
            }
            records.clear()
            records.addAll(replacement)
            return MetadataStoreReplaceResult.Applied
        }
    }

    companion object {
        private fun snapshot(vararg records: MetadataBackupRecord) = MetadataSnapshot(
            schemaVersion = CURRENT_METADATA_SCHEMA_VERSION,
            createdAtEpochMillis = 1_000,
            sourceInstallationId = "synthetic-installation",
            records = records.toList(),
        )

        private fun verifiedRecord(id: String) = MetadataBackupRecord(
            entityType = MetadataEntityType.USER_LABEL,
            entityId = id,
            revision = 1,
            payload = "synthetic-label",
            mediaIdentity = BackupMediaIdentity(
                mediaUuid = "media-$id",
                volumeName = "external_primary",
                mediaStoreIdAtBackup = 7,
                contentSha256 = "ab".repeat(32),
                status = BackupIdentityStatus.VERIFIED,
            ),
        )
    }
}
