package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreListResult
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.JournalStoreWriteResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaStoreVolumeSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataRestoreCoordinator
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataRestoreDisposition
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataRestoreResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveCheckEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveEvent
import io.github.kurdojotaro.picadoosh.core.contracts.MoveEvidenceOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveFingerprintVerification
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalAtomicRestoreResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalAtomicRestoreTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalMutationResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalService
import io.github.kurdojotaro.picadoosh.core.contracts.MoveJournalStore
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationLink
import io.github.kurdojotaro.picadoosh.core.contracts.MovePreconditions
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MoveScope
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetOptionId
import io.github.kurdojotaro.picadoosh.core.contracts.PostUpdateResolution
import io.github.kurdojotaro.picadoosh.core.contracts.SafeMoveRequest
import io.github.kurdojotaro.picadoosh.core.contracts.UpdateInvocationObservation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveJournalMetadataBackupTest {
    @Test
    fun `portable journal codec preserves a terminal record exactly`() {
        val record = succeededRecord()

        val restored = MoveJournalPortableCodec.decode(MoveJournalPortableCodec.encode(record))

        assertEquals(record, restored)
    }

    @Test
    fun `password-only snapshot restores verified journal into empty installation`() {
        val source = FakeJournalStore(mutableListOf(succeededRecord()))
        val snapshot = (
            MoveJournalSnapshotService(source).createSnapshot(100, "installation-old")
                as MoveJournalSnapshotResult.Success
            ).snapshot
        val destination = FakeJournalStore()
        val restoreStore = MoveJournalMetadataRestoreStore(destination, destination)
        val coordinator = MetadataRestoreCoordinator(restoreStore)

        assertEquals(MetadataRestoreDisposition.READY, coordinator.preview(snapshot).disposition)
        assertEquals(MetadataRestoreResult.Applied, coordinator.restore(snapshot, true))
        assertEquals(source.records, destination.records)
    }

    @Test
    fun `journal without verified identity proof is review-needed`() {
        val incomplete = MoveJournalRecord.initial(request(), 1, "session")
        val source = FakeJournalStore(mutableListOf(incomplete))
        val snapshot = (
            MoveJournalSnapshotService(source).createSnapshot(100, "installation-old")
                as MoveJournalSnapshotResult.Success
            ).snapshot
        val destination = FakeJournalStore()

        assertEquals(
            MetadataRestoreDisposition.REVIEW_NEEDED,
            MetadataRestoreCoordinator(
                MoveJournalMetadataRestoreStore(destination, destination),
            ).preview(snapshot).disposition,
        )
        assertTrue(destination.records.isEmpty())
    }

    private fun succeededRecord(): MoveJournalRecord {
        val store = FakeJournalStore()
        val service = MoveJournalService(store)
        var record = (
            service.create(request(), 1, "session-old", approval())
                as MoveJournalMutationResult.Applied
            ).record
        fun apply(event: MoveEvent, now: Long) {
            record = (
                service.transition(record.scope, record.recordVersion, event, now, "session-old")
                    as MoveJournalMutationResult.Applied
                ).record
        }
        apply(MoveEvent.UserApprovalRecorded(record.scope, true), 2)
        apply(MoveEvent.WriteAuthorizationRecorded(record.scope, true), 3)
        apply(MoveEvent.PreconditionsChecked(record.scope, preconditions(), preEvidence()), 4)
        apply(MoveEvent.JournalPersisted(record.scope), 5)
        apply(MoveEvent.UpdateDispatched(record.scope), 6)
        apply(
            MoveEvent.UpdateInvocationObserved(
                record.scope,
                UpdateInvocationObservation.RETURNED,
                affectedRows = 1,
            ),
            7,
        )
        apply(
            MoveEvent.PostUpdateResolved(
                record.scope,
                PostUpdateResolution.TARGET_STATE_VERIFIED,
                postEvidence(),
            ),
            8,
        )
        return record
    }

    private class FakeJournalStore(
        val records: MutableList<MoveJournalRecord> = mutableListOf(),
    ) : MoveJournalStore, MoveJournalAtomicRestoreTarget {
        override fun insert(record: MoveJournalRecord): JournalStoreWriteResult {
            if (records.any { it.scope.operationId == record.scope.operationId }) {
                return JournalStoreWriteResult.Conflict
            }
            records += record
            return JournalStoreWriteResult.Applied
        }

        override fun read(scope: MoveScope): JournalStoreReadResult = records.find {
            it.scope == scope
        }?.let(JournalStoreReadResult::Found) ?: JournalStoreReadResult.Missing

        override fun replace(
            record: MoveJournalRecord,
            expectedVersion: Long,
        ): JournalStoreWriteResult {
            val index = records.indexOfFirst { it.scope == record.scope }
            if (index < 0 || records[index].recordVersion != expectedVersion) {
                return JournalStoreWriteResult.Conflict
            }
            records[index] = record
            return JournalStoreWriteResult.Applied
        }

        override fun readAll(): JournalStoreListResult = JournalStoreListResult.Found(records.toList())

        override fun restoreAllAtomically(
            expectedCurrent: List<MoveJournalRecord>,
            replacement: List<MoveJournalRecord>,
        ): MoveJournalAtomicRestoreResult {
            if (records != expectedCurrent) return MoveJournalAtomicRestoreResult.Conflict
            if (records == replacement) return MoveJournalAtomicRestoreResult.NoChanges
            if (records.isNotEmpty()) return MoveJournalAtomicRestoreResult.Conflict
            records += replacement
            return MoveJournalAtomicRestoreResult.Applied
        }
    }

    companion object {
        private const val SHA = "0893A95C6D8FF3ABCAB02C54E6334D556112C79EECCA27A38086E32CA8D3F837"

        private fun request() = SafeMoveRequest(
            operation = MoveOperationLink(MoveOperationId("operation-1")),
            source = MoveSourceIdentity(
                itemId = MoveItemId("item-1"),
                contentUri = "content://synthetic/item-1",
                volumeName = "external_primary",
                mediaStoreId = 24,
            ),
            approvedRevision = MoveSourceRevision(
                displayName = "synthetic.jpg",
                relativePath = "Pictures/Source/",
                sizeBytes = 230,
                modifiedEpochSeconds = 10,
                generationModified = 2,
            ),
            target = MoveTarget(
                volumeName = "external_primary",
                relativePath = "Pictures/Silinecekler/",
                displayName = "synthetic.jpg",
            ),
        )

        private fun approval() = MoveApprovalEvidence(
            request = request(),
            approvedTargetOptionId = MoveTargetOptionId("ST-01-B"),
            mediaKind = MediaKind.IMAGE,
            mimeType = "image/jpeg",
            approvedVolume = MediaStoreVolumeSnapshot("external_primary", "v1", 4),
            syntheticContentSha256 = SHA,
            syntheticFingerprintVerified = true,
            expectedOwnerPackageName = "fixture.owner",
        )

        private fun preconditions() = MovePreconditions(
            writeAccessStillValid = true,
            sourceIsReadable = true,
            sourceIdentityMatches = true,
            sourceRevisionMatches = true,
            sourceAndTargetShareVolume = true,
            targetPathIsCompatible = true,
            targetNameIsAvailable = true,
        )

        private fun preEvidence() = MoveCheckEvidence(
            scope = request().scope,
            outcome = MoveEvidenceOutcome.MATCHED_PRE_UPDATE,
            volume = MediaStoreVolumeSnapshot("external_primary", "v1", 5),
            itemGenerationModified = 2,
            targetVisibility = MoveQueryVisibility.COMPLETE,
            targetCandidateCount = 0,
            fingerprintVerification = MoveFingerprintVerification.MATCHED,
            syntheticContentSha256 = SHA,
            observedRelativePath = "Pictures/Source/",
            observedDisplayName = "synthetic.jpg",
            checkedAtEpochMillis = 4,
            observedOwnerPackageName = "fixture.owner",
        )

        private fun postEvidence() = preEvidence().copy(
            outcome = MoveEvidenceOutcome.TARGET_VERIFIED,
            itemGenerationModified = 3,
            targetCandidateCount = 1,
            observedRelativePath = "Pictures/Silinecekler/",
            checkedAtEpochMillis = 8,
        )
    }
}
