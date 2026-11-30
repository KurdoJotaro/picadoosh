package io.github.kurdojotaro.picadoosh

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidBackupDocumentStoreInstrumentedTest {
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
