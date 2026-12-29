package com.sonara.shared.ui.components

import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.lang.ref.WeakReference
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

// Weakly references the source so the cache never keeps a full-size artwork bitmap alive;
// identity (plus generation, for in-place edits) is what makes two keys the same artwork.
private class LegacyArtworkBlurKey(
    source: Bitmap,
    private val generation: Int,
    private val radius: Int,
) {
    private val sourceRef = WeakReference(source)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LegacyArtworkBlurKey) return false
        val source = sourceRef.get() ?: return false
        return source === other.sourceRef.get() && generation == other.generation && radius == other.radius
    }

    override fun hashCode(): Int {
        var result = System.identityHashCode(sourceRef.get())
        result = 31 * result + generation
        result = 31 * result + radius
        return result
    }
}

private val legacyArtworkBlurCache = LruCache<LegacyArtworkBlurKey, ImageBitmap>(4)
private val legacyArtworkBlurMutex = Mutex()

internal suspend fun legacyArtworkBlur(
    source: Bitmap,
    radius: Int,
): ImageBitmap =
    withContext(Dispatchers.Default) {
        require(radius > 0)
        legacyArtworkBlurMutex.withLock {
            val key = LegacyArtworkBlurKey(source, source.generationId, radius)
            legacyArtworkBlurCache.get(key)?.let { return@withLock it }
            // Bitmap.Config.HARDWARE only exists from API 26; reading it earlier throws NoSuchFieldError.
            val bitmap =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && source.config == Bitmap.Config.HARDWARE) {
                    source.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    source
                }
            val scale = ARTWORK_TEXTURE_SIZE.toFloat() / max(bitmap.width, bitmap.height)
            val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
            val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
            val scaledBitmap = Bitmap.createScaledBitmap(bitmap, width, height, true)
            val scaled = scaledBitmap.copy(Bitmap.Config.ARGB_8888, true)
            // Recycle only intermediates we created: createScaledBitmap may return its input
            // unchanged, and the caller's source bitmap must never be recycled here.
            if (scaledBitmap !== bitmap && scaledBitmap !== scaled) scaledBitmap.recycle()
            if (bitmap !== source && bitmap !== scaled) bitmap.recycle()
            val pixels = IntArray(width * height)
            scaled.getPixels(pixels, 0, width, 0, 0, width, height)
            blurArtworkPixels(pixels, width, height, radius)
            scaled.setPixels(pixels, 0, width, 0, 0, width, height)
            scaled.asImageBitmap().also { legacyArtworkBlurCache.put(key, it) }
        }
    }
