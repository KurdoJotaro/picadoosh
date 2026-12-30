package io.github.kurdojotaro.picadoosh.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductionMoveSessionTest {
    private val permission = MediaPermissionSnapshot(fullImageAccess = true)
    private val item = MediaCatalogItem(
        7, "external_primary", "content://media/external_primary/images/media/7",
        MediaKind.IMAGE, "photo.jpg", "image/jpeg", 120, 12, "Pictures/Source/",
    )

    @Test
    fun declineAndSystemDenialNeverCallUpdater() {
        val declined = Harness()
        assertTrue(declined.session.prepareForward(item, permission, MoveOperationId("declined")) is ProductionMovePreparationResult.Ready)
        assertTrue(declined.session.decline() is MoveCoordinatorResult.UserDeclined)
        assertEquals(0, declined.updates)
        assertTrue(declined.session.confirm() is MoveCoordinatorResult.Blocked)

        val denied = Harness()
        val approval = denied.prepare("denied")
        assertTrue(denied.session.confirm() is MoveCoordinatorResult.AwaitingSystemAuthorization)
        assertTrue(denied.session.systemAuthorizationResult(approval.request.scope, false) is MoveCoordinatorResult.SystemAuthorizationDenied)
        assertEquals(0, denied.updates)
        assertTrue(denied.session.systemAuthorizationResult(approval.request.scope, true) is MoveCoordinatorResult.Blocked)
    }

    @Test
    fun systemGrantDoesNotDispatchOnCallbackAndStaleScopeStaysClosed() {
        val harness = Harness()
        val approval = harness.prepare("granted")
        assertTrue(harness.session.confirm() is MoveCoordinatorResult.AwaitingSystemAuthorization)
        val wrongScope = approval.request.scope.copy(operationId = MoveOperationId("other"))
        assertTrue(harness.session.systemAuthorizationResult(wrongScope, true) is MoveCoordinatorResult.Blocked)
        assertEquals(0, harness.updates)
        assertTrue(harness.session.systemAuthorizationResult(approval.request.scope, true) is MoveCoordinatorResult.ReadyToExecute)
        assertEquals(0, harness.updates)
        assertTrue(harness.session.systemAuthorizationResult(approval.request.scope, true) is MoveCoordinatorResult.Blocked)
    }

    @Test
    fun recreatedSessionCannotReuseEarlierAuthorization() {
        val harness = Harness()
        val approval = harness.prepare("recreated")
        assertTrue(harness.session.confirm() is MoveCoordinatorResult.AwaitingSystemAuthorization)
        val recreated = harness.newSession("different-process")
        assertTrue(recreated.systemAuthorizationResult(approval.request.scope, true) is MoveCoordinatorResult.Blocked)
        assertTrue(recreated.executeAuthorized(approval.request.scope, permission) is MoveCoordinatorResult.Blocked)
        assertEquals(0, harness.updates)
    }

    private inner class Harness {
        private val store = Store()
        private val journal = MoveJournalService(store)
        private val metadata = object : ReadOnlyMoveMetadataSource {
            override fun readVolume(volumeName: String) = MoveVolumeReadResult.Available(
                MediaStoreVolumeSnapshot(volumeName, "v1", 10),
            )

            override fun readItem(contentUri: String) = MoveMediaReadResult.Found(
                ObservedMoveMedia(
                    item.contentUri, item.mediaStoreId, item.volumeName, item.kind,
                    "image/jpeg", "photo.jpg", "Pictures/Source/", 120, 12, 5,
                    ownerPackageName = "owner.app",
                ),
            )

            override fun readTarget(query: MoveTargetQuery) = MoveTargetReadResult.Available(
                emptyList(), MoveQueryVisibility.COMPLETE,
            )
        }
        var updates = 0
        val session = newSession("process-1")

        fun prepare(id: String): MoveApprovalEvidence {
            val result = session.prepareForward(item, permission, MoveOperationId(id))
            assertTrue(result is ProductionMovePreparationResult.Ready)
            return (result as ProductionMovePreparationResult.Ready).approval
        }

        fun newSession(process: String): ProductionMoveSession {
            val coordinator = SingleItemMoveCoordinator(
                journal, metadata, MoveWriteAccessChecker { true },
                ExactRelativePathUpdater {
                    updates++
                    ExactUpdateResult.Returned(0)
                },
                nowEpochMillis = { 100 }, processSessionId = process,
                targetPolicyFor = ProductionMovePolicy { id ->
                    store.records.values.singleOrNull { it.request.operation.operationId == id }
                }::policyFor,
            )
            return ProductionMoveSession(ProductionMovePreparation(metadata, journal, store), coordinator)
        }
    }

    private class Store : MoveJournalStore {
        val records = linkedMapOf<MoveScope, MoveJournalRecord>()

        override fun insert(record: MoveJournalRecord): JournalStoreWriteResult {
            if (records.containsKey(record.scope)) return JournalStoreWriteResult.Conflict
            records[record.scope] = record
            return JournalStoreWriteResult.Applied
        }

        override fun read(scope: MoveScope) = records[scope]?.let(JournalStoreReadResult::Found)
            ?: JournalStoreReadResult.Missing

        override fun replace(record: MoveJournalRecord, expectedVersion: Long): JournalStoreWriteResult {
            val existing = records[record.scope] ?: return JournalStoreWriteResult.Conflict
            if (existing.recordVersion != expectedVersion) return JournalStoreWriteResult.Conflict
            records[record.scope] = record
            return JournalStoreWriteResult.Applied
        }

        override fun readAll() = JournalStoreListResult.Found(records.values.toList())
    }
}
