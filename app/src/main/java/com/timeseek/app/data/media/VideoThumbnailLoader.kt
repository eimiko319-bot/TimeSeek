package com.timeseek.app.data.media

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import android.os.CancellationSignal
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Memory-bounded on-demand video thumbnail loader backed by Android 10+ ContentResolver.loadThumbnail.
 * Supports coroutine cancellation so fast scrolling does not accumulate IO work.
 */
class VideoThumbnailLoader(
    private val contentResolver: ContentResolver
) {
    private val maxCacheKb: Int = run {
        val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        minOf(24 * 1024, maxMemoryKb / 12).coerceAtLeast(4 * 1024)
    }

    private val cache = object : LruCache<Long, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: Long, value: Bitmap): Int {
            return (value.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    fun getCached(videoId: Long): Bitmap? = cache.get(videoId)

    suspend fun loadThumbnail(
        videoId: Long,
        contentUriString: String,
        widthPx: Int = 320,
        heightPx: Int = 200
    ): Bitmap? {
        cache.get(videoId)?.let { return it }

        return withContext(Dispatchers.IO) {
            val cancellationSignal = CancellationSignal()
            val bitmap = suspendCancellableCoroutine<Bitmap?> { continuation ->
                continuation.invokeOnCancellation {
                    cancellationSignal.cancel()
                }
                val loaded = runCatching {
                    contentResolver.loadThumbnail(
                        Uri.parse(contentUriString),
                        Size(widthPx, heightPx),
                        cancellationSignal
                    )
                }.getOrNull()
                if (continuation.isActive) {
                    continuation.resume(loaded)
                }
            }
            if (bitmap != null) {
                cache.put(videoId, bitmap)
            }
            bitmap
        }
    }

    fun clear() {
        cache.evictAll()
    }
}
