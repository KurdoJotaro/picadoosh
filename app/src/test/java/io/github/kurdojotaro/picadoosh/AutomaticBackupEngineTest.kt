package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupRunState
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupStatusSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupTrigger
import io.github.kurdojotaro.picadoosh.core.contracts.BackupCheckpointKind
import io.github.kurdojotaro.picadoosh.core.contracts.CURRENT_METADATA_SCHEMA_VERSION
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.OwnedVerifiedBackup
import io.github.kurdojotaro.picadoosh.core.storage.AutomaticBackupProfileState
import io.github.kurdojotaro.picadoosh.core.storage.EncryptedMetadataSnapshotCodec
import io.github.kurdojotaro.picadoosh.core.storage.SealedLocalBackupKey
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomaticBackupEngineTest {
    @Test
    fun `verified hybrid backup is committed only after local and password recovery checks`() {
        val codec = EncryptedMetadataSnapshotCodec()
        val password = "synthetic recovery phrase".toCharArray()
        val setup = codec.createHybridSetup(password)
        val stateStore = FakeStateStore(state(setup))
        val tree = FakeTreeStore()
        val engine = engine(stateStore, tree, setup.masterKey, codec)

        val result = engine.run(AutomaticBackupTrigger.IMPORTANT_OPERATION, password)

        assertTrue(result is AutomaticBackupRunResult.Success)
        val saved = stateStore.state!!
        assertEquals(AutomaticBackupRunState.SUCCEEDED, saved.status.runState)
        assertEquals(1, saved.verifiedBackups.size)
        assertEquals(saved.verifiedBackups.single().backupId, saved.lastKnownGoodBackupId)
        assertTrue(saved.verifiedBackups.single().documentUri.endsWith(".picadoosh"))
        assertNotNull(tree.documents[saved.verifiedBackups.single().documentUri])
    }

    @Test
    fun `failed external write removes only current partial and never registers it`() {
        val codec = EncryptedMetadataSnapshotCodec()
        val setup = codec.createHybridSetup("synthetic recovery phrase".toCharArray())
        val initial = state(setup)
        val stateStore = FakeStateStore(initial)
        val tree = FakeTreeStore(writeSucceeds = false)
        val engine = engine(stateStore, tree, setup.masterKey, codec)

        val result = engine.run(AutomaticBackupTrigger.DAILY)

        assertEquals(
            AutomaticBackupFailureCode.DOCUMENT_IO,
            (result as AutomaticBackupRunResult.Failure).code,
        )
        assertTrue(stateStore.state!!.verifiedBackups.isEmpty())
        assertEquals(null, stateStore.state!!.lastKnownGoodBackupId)
        assertEquals(
            setOf("content://synthetic/document/picadoosh-auto-fixedid.partial"),
            tree.deleted,
        )
        assertTrue(tree.documents.isEmpty())
    }

    @Test
    fun `lost target permission is fail closed before key or document access`() {
        val codec = EncryptedMetadataSnapshotCodec()
        val setup = codec.createHybridSetup("synthetic recovery phrase".toCharArray())
        val stateStore = FakeStateStore(state(setup))
        val tree = FakeTreeStore(permission = false)
        val vault = FakeVault(setup.masterKey)
        val engine = AutomaticBackupEngine(
            stateStore,
            vault,
            tree,
            { BackupSnapshotAssemblyResult.Success(snapshot(), summary()) },
            codec,
        )

        val result = engine.run(AutomaticBackupTrigger.DAILY)

        assertEquals(
            AutomaticBackupFailureCode.TARGET_PERMISSION_LOST,
            (result as AutomaticBackupRunResult.Failure).code,
        )
        assertEquals(0, vault.openCount)
        assertTrue(tree.documents.isEmpty())
    }

    @Test
    fun `retention deletes only reread authenticated owned candidates`() {
        val codec = EncryptedMetadataSnapshotCodec()
        val setup = codec.createHybridSetup("synthetic recovery phrase".toCharArray())
        val validBytes = codec.encryptHybrid(snapshot(), setup.masterKey, setup.recoveryMaterial)
        val corruptBytes = validBytes.copyOf().also { it[it.lastIndex] = (it.last() + 1).toByte() }
        val profile = setup.recoveryMaterial.profileId
        val records = listOf(
            record("oldvalid", profile, 1_000L, validBytes.sha256()),
            record("oldcorrupt", profile, 2_000L, corruptBytes.sha256()),
            record("oldmissing", profile, 3_000L, validBytes.sha256()),
            record("keepone", profile, 4_000L, validBytes.sha256()),
            record("keeptwo", profile, 5_000L, validBytes.sha256()),
        )
        val initial = state(setup).copy(
            verifiedBackups = records,
            lastKnownGoodBackupId = "keeptwo",
        )
        val stateStore = FakeStateStore(initial)
        val tree = FakeTreeStore().apply {
            documents[records[0].documentUri] = validBytes
            documents[records[1].documentUri] = corruptBytes
        }
        val engine = AutomaticBackupEngine(
            stateStore,
            FakeVault(setup.masterKey),
            tree,
            { BackupSnapshotAssemblyResult.Success(snapshot(), summary()) },
            codec,
            now = { 10_000L },
            newId = { "fixedid" },
        )

        val result = engine.run(AutomaticBackupTrigger.IMPORTANT_OPERATION)

        assertTrue(result is AutomaticBackupRunResult.Success)
        assertTrue("oldvalid" !in stateStore.state!!.verifiedBackups.map { it.backupId })
        assertTrue("oldcorrupt" in stateStore.state!!.verifiedBackups.map { it.backupId })
        assertTrue("oldmissing" in stateStore.state!!.verifiedBackups.map { it.backupId })
        assertEquals(setOf(records[0].documentUri), tree.deleted)
    }

    private fun engine(
        stateStore: FakeStateStore,
        tree: FakeTreeStore,
        masterKey: ByteArray,
        codec: EncryptedMetadataSnapshotCodec,
    ) = AutomaticBackupEngine(
        stateStore,
        FakeVault(masterKey),
        tree,
        { BackupSnapshotAssemblyResult.Success(snapshot(), summary()) },
        codec,
        now = { 5_000L },
        newId = { "fixedid" },
    )

    private fun state(setup: io.github.kurdojotaro.picadoosh.core.storage.HybridBackupSetup) =
        AutomaticBackupProfileState(
            treeUri = "content://synthetic/tree/root",
            recoveryMaterial = setup.recoveryMaterial,
            sealedLocalMasterKey = SealedLocalBackupKey(
                ByteArray(12) { 1 },
                ByteArray(48) { 2 },
            ),
            status = AutomaticBackupStatusSnapshot(
                enabled = true,
                runState = AutomaticBackupRunState.READY,
            ),
        )

    private fun snapshot() = MetadataSnapshot(
        schemaVersion = CURRENT_METADATA_SCHEMA_VERSION,
        createdAtEpochMillis = 1_000L,
        sourceInstallationId = "synthetic-installation",
        records = emptyList(),
    )

    private fun summary() = BackupExportSummary(0, 0, 0, 0)

    private fun record(id: String, profile: String, completed: Long, sha256: String) =
        OwnedVerifiedBackup(
            backupId = id,
            documentUri = "content://synthetic/document/$id.picadoosh",
            profileId = profile,
            sha256 = sha256,
            completedAtEpochMillis = completed,
            kinds = setOf(BackupCheckpointKind.IMPORTANT_OPERATION),
        )

    private fun ByteArray.sha256(): String = MessageDigest.getInstance("SHA-256")
        .digest(this)
        .joinToString("") { "%02X".format(it) }

    private class FakeStateStore(
        var state: AutomaticBackupProfileState?,
    ) : AutomaticBackupStateStore {
        override fun load() = state
        override fun save(state: AutomaticBackupProfileState): Boolean {
            this.state = state
            return true
        }
        override fun clear(): Boolean {
            state = null
            return true
        }
    }

    private class FakeVault(private val key: ByteArray) : LocalBackupKeyVault {
        var openCount = 0
        override fun seal(masterKey: ByteArray) = SealedLocalBackupKey(
            ByteArray(12) { 1 },
            ByteArray(48) { 2 },
        )
        override fun open(sealed: SealedLocalBackupKey): ByteArray {
            openCount++
            return key.copyOf()
        }
        override fun delete() = true
    }

    private class FakeTreeStore(
        private val permission: Boolean = true,
        private val writeSucceeds: Boolean = true,
    ) : AutomaticBackupTreeStore {
        val documents = linkedMapOf<String, ByteArray>()
        val deleted = linkedSetOf<String>()

        override fun hasPersistedWritePermission(treeUri: String) = permission
        override fun isWithinTree(treeUri: String, documentUri: String) =
            documentUri.startsWith("content://synthetic/document/")
        override fun createPartial(treeUri: String, displayName: String): String =
            "content://synthetic/document/$displayName".also { documents[it] = byteArrayOf() }
        override fun write(documentUri: String, bytes: ByteArray): Boolean {
            if (!writeSucceeds) return false
            documents[documentUri] = bytes.copyOf()
            return true
        }
        override fun read(documentUri: String): BackupDocumentReadResult =
            documents[documentUri]?.let { BackupDocumentReadResult.Success(it.copyOf()) }
                ?: BackupDocumentReadResult.MissingOrUnreadable
        override fun rename(documentUri: String, displayName: String): String? {
            val bytes = documents.remove(documentUri) ?: return null
            val renamed = "content://synthetic/document/$displayName"
            documents[renamed] = bytes
            return renamed
        }
        override fun delete(documentUri: String): Boolean {
            deleted += documentUri
            return documents.remove(documentUri) != null
        }
    }
}
