package io.github.kurdojotaro.picadoosh

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupRunState
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupStatusSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.CURRENT_METADATA_SCHEMA_VERSION
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotReadResult
import io.github.kurdojotaro.picadoosh.core.storage.AutomaticBackupProfileState
import io.github.kurdojotaro.picadoosh.core.storage.EncryptedMetadataSnapshotCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class AutomaticBackupSecurityInstrumentedTest {
    @Test
    fun androidKeystoreLossStillAllowsPasswordOnlyHybridRecovery() {
        val codec = EncryptedMetadataSnapshotCodec()
        val password = "disposable recovery phrase".toCharArray()
        val setup = codec.createHybridSetup(password)
        val alias = "picadoosh.test.automatic_backup.${System.nanoTime()}"
        val vault = AndroidLocalBackupKeyVault(alias)
        try {
            val sealed = requireNotNull(vault.seal(setup.masterKey))
            val localMasterKey = requireNotNull(vault.open(sealed))
            val source = MetadataSnapshot(
                schemaVersion = CURRENT_METADATA_SCHEMA_VERSION,
                createdAtEpochMillis = 1234,
                sourceInstallationId = "android-test-installation",
                records = emptyList(),
            )
            val encrypted = codec.encryptHybrid(source, localMasterKey, setup.recoveryMaterial)
            assertTrue(codec.decryptHybridWithMasterKey(encrypted, localMasterKey) is
                MetadataSnapshotReadResult.Success)

            assertTrue(vault.delete())
            assertNull(vault.open(sealed))
            assertEquals(
                source,
                (codec.decrypt(encrypted, password) as MetadataSnapshotReadResult.Success).snapshot,
            )
            localMasterKey.fill(0)
        } finally {
            vault.delete()
            setup.masterKey.fill(0)
            password.fill('\u0000')
        }
    }

    @Test
    fun automaticStateUsesNoBackupAtomicStorageAndRejectsTruncation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val path = "backup-test/${System.nanoTime()}/state.bin"
        val store = AndroidAutomaticBackupStateStore(context, path)
        val codec = EncryptedMetadataSnapshotCodec()
        val setup = codec.createHybridSetup("disposable recovery phrase".toCharArray())
        val vault = AndroidLocalBackupKeyVault("picadoosh.test.state.${System.nanoTime()}")
        try {
            val state = AutomaticBackupProfileState(
                treeUri = "content://com.android.externalstorage.documents/tree/primary%3ATest",
                recoveryMaterial = setup.recoveryMaterial,
                sealedLocalMasterKey = requireNotNull(vault.seal(setup.masterKey)),
                status = AutomaticBackupStatusSnapshot(
                    enabled = true,
                    runState = AutomaticBackupRunState.READY,
                ),
            )

            assertTrue(store.save(state))
            assertEquals(state, store.load())
            val stateFile = File(context.noBackupFilesDir, path)
            stateFile.writeBytes(byteArrayOf(0x00, 0x01, 0x02))
            assertNull(store.load())
            assertTrue(store.clear())
            assertNull(store.load())
        } finally {
            store.clear()
            vault.delete()
            setup.masterKey.fill(0)
        }
    }
}
