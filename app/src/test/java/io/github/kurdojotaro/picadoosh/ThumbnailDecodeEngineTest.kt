package io.github.kurdojotaro.picadoosh

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ThumbnailDecodeEngineTest {
    @Test
    fun `provider thumbnail success does not read direct content`() {
        var directRead = false
        val result = engine(
            provider = { "provider-bitmap" },
            direct = {
                directRead = true
                "must-not-run"
            },
        ).decode()

        assertEquals(
            ThumbnailDecodeResult.Success("provider-bitmap", ThumbnailSource.PROVIDER_THUMBNAIL),
            result,
        )
        assertFalse(directRead)
    }

    @Test
    fun `provider thumbnail decode failure falls back to bounded direct content`() {
        val result = engine(
            provider = { throw IllegalStateException("synthetic decode failure") },
            direct = { "direct-bitmap" },
        ).decode()

        assertEquals(
            ThumbnailDecodeResult.Success("direct-bitmap", ThumbnailSource.DIRECT_CONTENT),
            result,
        )
    }

    @Test
    fun `provider thumbnail io failure falls back to bounded direct content`() {
        val result = engine(
            provider = { throw IOException("synthetic provider failure") },
            direct = { "direct-bitmap" },
        ).decode()

        assertEquals(
            ThumbnailDecodeResult.Success("direct-bitmap", ThumbnailSource.DIRECT_CONTENT),
            result,
        )
    }

    @Test
    fun `access denial fails closed without reading direct content`() {
        var directRead = false
        val result = engine(
            provider = { throw SecurityException("synthetic access denial") },
            direct = {
                directRead = true
                "must-not-run"
            },
        ).decode()

        assertEquals(
            ThumbnailDecodeResult.Failure(ThumbnailFailure.ACCESS_DENIED),
            result,
        )
        assertFalse(directRead)
    }

    @Test
    fun `direct content failures keep io and decode errors distinct`() {
        val ioResult = engine(
            provider = { throw IOException("synthetic provider failure") },
            direct = { throw IOException("synthetic direct read failure") },
        ).decode()
        val decodeResult = engine(
            provider = { throw IllegalArgumentException("synthetic provider decode failure") },
            direct = { throw IllegalStateException("synthetic direct decode failure") },
        ).decode()

        assertEquals(
            ThumbnailDecodeResult.Failure(ThumbnailFailure.IO_ERROR),
            ioResult,
        )
        assertEquals(
            ThumbnailDecodeResult.Failure(ThumbnailFailure.DECODE_ERROR),
            decodeResult,
        )
    }

    @Test
    fun `cancelled request neither decodes nor reports missing media`() {
        var attemptedRead = false
        val result = engine(
            provider = {
                attemptedRead = true
                "must-not-run"
            },
            direct = { "must-not-run" },
            cancelled = true,
        ).decode()

        assertEquals(
            ThumbnailDecodeResult.Failure(ThumbnailFailure.CANCELLED),
            result,
        )
        assertFalse(attemptedRead)
    }

    private fun engine(
        provider: () -> String,
        direct: () -> String,
        cancelled: Boolean = false,
    ) = ThumbnailDecodeEngine(
        providerThumbnail = provider,
        directContent = direct,
        isCancelled = { cancelled },
    )
}
