package io.github.kurdojotaro.picadoosh.core.storage

import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SelectedMoveContentReaderTest {
    @Test
    fun readsExactlyTheApprovedLengthAndProducesTheExpectedDigest() {
        val content = ByteArray(100_003) { (it % 239).toByte() }
        val expected = MessageDigest.getInstance("SHA-256").digest(content)
            .joinToString("") { "%02x".format(it) }
        assertEquals(expected, hashExactLength(content.inputStream(), content.size.toLong()))
        assertNull(hashExactLength(content.inputStream(), content.size.toLong() + 1))
        assertNull(hashExactLength(content.inputStream(), content.size.toLong() - 1))
        assertNull(hashExactLength(content.inputStream(), 0))
    }
}
