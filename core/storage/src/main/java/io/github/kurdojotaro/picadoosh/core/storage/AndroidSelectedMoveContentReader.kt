package io.github.kurdojotaro.picadoosh.core.storage

import android.content.ContentResolver
import android.net.Uri
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.SelectedMoveContentReader
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.HexFormat

class AndroidSelectedMoveContentReader(private val resolver: ContentResolver) : SelectedMoveContentReader {
    override fun sha256(source: MoveSourceIdentity, expectedBytes: Long): String? = try {
        resolver.openInputStream(Uri.parse(source.contentUri))?.use { hashExactLength(it, expectedBytes) }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }
}

internal fun hashExactLength(input: InputStream, expectedBytes: Long): String? {
    if (expectedBytes <= 0) return null
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    var remaining = expectedBytes
    while (remaining > 0) {
        if (Thread.currentThread().isInterrupted) return null
        val n = input.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
        if (n <= 0) return null
        digest.update(buffer, 0, n)
        remaining -= n
    }
    if (input.read() != -1) return null
    return HexFormat.of().formatHex(digest.digest())
}
