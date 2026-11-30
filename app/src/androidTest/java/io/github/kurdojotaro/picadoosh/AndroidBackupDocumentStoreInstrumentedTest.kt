package io.github.kurdojotaro.picadoosh

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataEntityType
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotReadResult
import io.github.kurdojotaro.picadoosh.core.storage.EncryptedMetadataSnapshotCodec
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidBackupDocumentStoreInstrumentedTest {
    @Test
    fun encryptedMultiRecordDocumentVerifiesCanonicalContent() {
        val context = InstrumentationRegistry.getInstrumentation().context
        val store = AndroidBackupDocumentStore(context.contentResolver, setOf(TEST_AUTHORITY))
        val snapshot = MetadataSnapshot(1, 123, "synthetic-install", listOf(
            MetadataBackupRecord(MetadataEntityType.CATEGORY, "z", 1, "synthetic-z"),
            MetadataBackupRecord(MetadataEntityType.CATEGORY, "a", 1, "synthetic-a"),
        ))
        val codec = EncryptedMetadataSnapshotCodec()
        val password = "synthetic-test-password".toCharArray()
        try {
            val document = testDocument("encrypted-multiple").toString()
            assertTrue(store.write(document, codec.encrypt(snapshot, password)))
            val bytes = (store.read(document) as BackupDocumentReadResult.Success).bytes
            val restored = codec.decrypt(bytes, password) as MetadataSnapshotReadResult.Success
            assertEquals(snapshot.copy(records = snapshot.canonicalRecords()), restored.snapshot)
        } finally {
            password.fill('\u0000')
        }
    }

    @Test
    fun localSafDocumentIsWrittenAndReadBackThroughOneOwnedDescriptor() {
        val context = InstrumentationRegistry.getInstrumentation().context
        val store = AndroidBackupDocumentStore(
            contentResolver = context.contentResolver,
            approvedAuthorities = setOf(TEST_AUTHORITY),
        )
        val document = testDocument("store")
        val payload = ByteArray(2_850) { index -> (index % 251).toByte() }

        assertTrue(store.write(document.toString(), payload))
        val read = store.read(document.toString()) as BackupDocumentReadResult.Success
        assertArrayEquals(payload, read.bytes)
    }

    @Test
    fun writeOnlySafProviderIsSupported() {
        val context = InstrumentationRegistry.getInstrumentation().context
        val store = AndroidBackupDocumentStore(
            contentResolver = context.contentResolver,
            approvedAuthorities = setOf(TEST_AUTHORITY),
        )
        val document = testDocument("write-only")
        val payload = ByteArray(2_850) { index -> (index % 239).toByte() }

        assertTrue(store.write(document.toString(), payload))
        val read = store.read(document.toString()) as BackupDocumentReadResult.Success
        assertArrayEquals(payload, read.bytes)
    }

    private fun testDocument(name: String): Uri = Uri.Builder()
        .scheme("content")
        .authority(TEST_AUTHORITY)
        .appendPath("document")
        .appendPath(name)
        .build()

    private companion object {
        const val TEST_AUTHORITY = "io.github.kurdojotaro.picadoosh.test.backupdocuments"
    }
}
