package io.github.kurdojotaro.picadoosh

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.graphics.Bitmap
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
    fun load(
        contentUri: String,
        width: Int,
        height: Int,
        onResult: (Bitmap?) -> Unit,
    ): ThumbnailRequest {
        val uri = Uri.parse(contentUri)
        if (
            uri.scheme != ContentResolver.SCHEME_CONTENT ||
            width !in 1..MAX_THUMBNAIL_EDGE ||
            height !in 1..MAX_THUMBNAIL_EDGE
        ) {
            mainHandler.post { onResult(null) }
            return ThumbnailRequest.completed()
        }
        val key = "$contentUri|${width}x$height"
        val requestGeneration = generation.capture()
        val cached = synchronized(cacheLock) {
            cache.get(key).takeIf { generation.isCurrent(requestGeneration) }
        }
        cached?.let { bitmap ->
            mainHandler.post {
                if (generation.isCurrent(requestGeneration)) onResult(bitmap)
            }
            return ThumbnailRequest.completed()
        }

        val cancellationSignal = CancellationSignal()
        val request = ThumbnailRequest(cancellationSignal)
        requests += request
        request.future = executor.submit {
            val bitmap = try {
                contentResolver.loadThumbnail(uri, Size(width, height), cancellationSignal)
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            } catch (_: RuntimeException) {
                null
            }
            if (bitmap != null && !request.isCancelled) {
                synchronized(cacheLock) {
                    if (generation.isCurrent(requestGeneration)) cache.put(key, bitmap)
                }
            }
            mainHandler.post {
                requests -= request
                if (!request.isCancelled && generation.isCurrent(requestGeneration)) {
                    onResult(bitmap)
                }
            }
        }
        return request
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
