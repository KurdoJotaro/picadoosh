package io.github.kurdojotaro.picadoosh

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.util.Size
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

class MediaThumbnailLoader(
    private val contentResolver: ContentResolver,
    private val executor: ExecutorService = Executors.newFixedThreadPool(2),
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
) : AutoCloseable {
    private val generation = ThumbnailGenerationGate()
    private val requests = ConcurrentHashMap.newKeySet<ThumbnailRequest>()
    private val cacheLock = Any()
    private val cache = object : LruCache<String, Bitmap>(cacheSizeKilobytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    @SuppressLint("UseKtx") // Avoid adding a new runtime dependency for one validated URI parse.
    internal fun load(
        contentUri: String,
        width: Int,
        height: Int,
        onResult: (ThumbnailLoadResult) -> Unit,
    ): ThumbnailRequest {
        val uri = Uri.parse(contentUri)
        if (
            uri.scheme != ContentResolver.SCHEME_CONTENT ||
            width !in 1..MAX_THUMBNAIL_EDGE ||
            height !in 1..MAX_THUMBNAIL_EDGE
        ) {
            mainHandler.post {
                onResult(ThumbnailLoadResult.Failure(ThumbnailFailure.INVALID_REQUEST))
            }
            return ThumbnailRequest.completed()
        }
        val key = "$contentUri|${width}x$height"
        val requestGeneration = generation.capture()
        val cached = synchronized(cacheLock) {
            cache.get(key).takeIf { generation.isCurrent(requestGeneration) }
        }
        cached?.let { bitmap ->
            mainHandler.post {
                if (generation.isCurrent(requestGeneration)) {
                    onResult(ThumbnailLoadResult.Success(bitmap, ThumbnailSource.MEMORY_CACHE))
                }
            }
            return ThumbnailRequest.completed()
        }

        val cancellationSignal = CancellationSignal()
        val request = ThumbnailRequest(cancellationSignal)
        requests += request
        request.future = executor.submit {
            val result = ThumbnailDecodeEngine(
                providerThumbnail = {
                    contentResolver.loadThumbnail(uri, Size(width, height), cancellationSignal)
                },
                directContent = { decodeBoundedContent(uri, width, height) },
                isCancelled = { request.isCancelled },
            ).decode()
            val bitmap = (result as? ThumbnailDecodeResult.Success)?.value
            if (bitmap != null && !request.isCancelled) {
                synchronized(cacheLock) {
                    if (generation.isCurrent(requestGeneration)) cache.put(key, bitmap)
                }
            }
            mainHandler.post {
                requests -= request
                if (!request.isCancelled && generation.isCurrent(requestGeneration)) {
                    onResult(result.toLoadResult())
                }
            }
        }
        return request
    }

    private fun decodeBoundedContent(uri: Uri, width: Int, height: Int): Bitmap {
        val source = ImageDecoder.createSource(contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val sourceWidth = info.size.width
            val sourceHeight = info.size.height
            if (sourceWidth <= 0 || sourceHeight <= 0) {
                throw IOException("Image dimensions are unavailable")
            }
            val scale = minOf(
                width.toFloat() / sourceWidth,
                height.toFloat() / sourceHeight,
                1f,
            )
            decoder.setTargetSize(
                (sourceWidth * scale).toInt().coerceAtLeast(1),
                (sourceHeight * scale).toInt().coerceAtLeast(1),
            )
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }

    fun invalidate() {
        generation.invalidate()
        requests.toList().forEach(ThumbnailRequest::cancel)
        requests.clear()
        synchronized(cacheLock) { cache.evictAll() }
    }

    override fun close() {
        invalidate()
        executor.shutdownNow()
    }

    class ThumbnailRequest internal constructor(
        private val cancellationSignal: CancellationSignal?,
    ) {
        @Volatile
        internal var future: Future<*>? = null

        @Volatile
        internal var isCancelled: Boolean = false
            private set

        fun cancel() {
            isCancelled = true
            cancellationSignal?.cancel()
            future?.cancel(true)
        }

        companion object {
            internal fun completed() = ThumbnailRequest(null)
        }
    }

    private companion object {
        const val MAX_CACHE_KIB = 32 * 1024
        const val MIN_CACHE_KIB = 4 * 1024
        const val MAX_THUMBNAIL_EDGE = 2_048

        fun cacheSizeKilobytes(): Int {
            val runtimeBudget = (Runtime.getRuntime().maxMemory() / 16 / 1024)
                .coerceIn(MIN_CACHE_KIB.toLong(), MAX_CACHE_KIB.toLong())
            return runtimeBudget.toInt()
        }
    }
}

internal sealed interface ThumbnailLoadResult {
    data class Success(
        val bitmap: Bitmap,
        val source: ThumbnailSource,
    ) : ThumbnailLoadResult

    data class Failure(val reason: ThumbnailFailure) : ThumbnailLoadResult
}

internal enum class ThumbnailSource {
    PROVIDER_THUMBNAIL,
    DIRECT_CONTENT,
    MEMORY_CACHE,
}

internal enum class ThumbnailFailure {
    INVALID_REQUEST,
    ACCESS_DENIED,
    IO_ERROR,
    DECODE_ERROR,
    CANCELLED,
}

internal sealed interface ThumbnailDecodeResult<out T> {
    data class Success<T>(
        val value: T,
        val source: ThumbnailSource,
    ) : ThumbnailDecodeResult<T>

    data class Failure(val reason: ThumbnailFailure) : ThumbnailDecodeResult<Nothing>
}

/**
 * Keeps provider-thumbnail failure handling deterministic and independently testable.
 * A direct, bounded read is attempted only for thumbnail I/O/decode failures. Access denial
 * fails closed, and cancellation is never presented as a missing media item.
 */
internal class ThumbnailDecodeEngine<T>(
    private val providerThumbnail: () -> T,
    private val directContent: () -> T,
    private val isCancelled: () -> Boolean,
) {
    fun decode(): ThumbnailDecodeResult<T> {
        if (isCancelled()) return ThumbnailDecodeResult.Failure(ThumbnailFailure.CANCELLED)
        return try {
            ThumbnailDecodeResult.Success(
                providerThumbnail(),
                ThumbnailSource.PROVIDER_THUMBNAIL,
            )
        } catch (_: SecurityException) {
            failureUnlessCancelled(ThumbnailFailure.ACCESS_DENIED)
        } catch (_: IOException) {
            decodeDirectContent()
        } catch (_: RuntimeException) {
            decodeDirectContent()
        }
    }

    private fun decodeDirectContent(): ThumbnailDecodeResult<T> {
        if (isCancelled()) return ThumbnailDecodeResult.Failure(ThumbnailFailure.CANCELLED)
        return try {
            ThumbnailDecodeResult.Success(directContent(), ThumbnailSource.DIRECT_CONTENT)
        } catch (_: SecurityException) {
            failureUnlessCancelled(ThumbnailFailure.ACCESS_DENIED)
        } catch (_: IOException) {
            failureUnlessCancelled(ThumbnailFailure.IO_ERROR)
        } catch (_: RuntimeException) {
            failureUnlessCancelled(ThumbnailFailure.DECODE_ERROR)
        }
    }

    private fun failureUnlessCancelled(reason: ThumbnailFailure): ThumbnailDecodeResult.Failure =
        ThumbnailDecodeResult.Failure(
            if (isCancelled()) ThumbnailFailure.CANCELLED else reason,
        )
}

private fun ThumbnailDecodeResult<Bitmap>.toLoadResult(): ThumbnailLoadResult = when (this) {
    is ThumbnailDecodeResult.Success -> ThumbnailLoadResult.Success(value, source)
    is ThumbnailDecodeResult.Failure -> ThumbnailLoadResult.Failure(reason)
}

internal class ThumbnailGenerationGate {
    private var generation = 0L

    @Synchronized
    fun capture(): Long = generation

    @Synchronized
    fun isCurrent(candidate: Long): Boolean = candidate == generation

    @Synchronized
    fun invalidate() {
        generation++
    }
}
