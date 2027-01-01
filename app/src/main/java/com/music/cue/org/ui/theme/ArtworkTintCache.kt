package com.music.cue.org.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight, bounded LRU cache that extracts a subtle dynamic accent tint
 * from album art URIs at low resolution (<= 64x64) with zero per-frame
 * bitmap allocations during recomposition or draw.
 */
object ArtworkTintCache {
    private const val MAX_CACHE_ENTRIES = 64
    private const val TARGET_SIZE = 48
    private val cache = LruCache<String, Color>(MAX_CACHE_ENTRIES)

    fun getCached(uri: String?): Color? {
        if (uri.isNullOrBlank()) return null
        return synchronized(cache) { cache.get(uri) }
    }

    suspend fun extractOrGet(context: Context, uriString: String?): Color? {
        if (uriString.isNullOrBlank()) return null
        getCached(uriString)?.let { return it }

        return withContext(Dispatchers.IO) {
            runCatching {
                val uri = uriString.toUri()
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

                var sampleSize = 1
                while ((bounds.outWidth / sampleSize) > TARGET_SIZE * 2 ||
                    (bounds.outHeight / sampleSize) > TARGET_SIZE * 2
                ) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val bitmap = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: return@runCatching null

                try {
                    val color = computeAccentColor(bitmap)
                    if (color != null) {
                        synchronized(cache) { cache.put(uriString, color) }
                    }
                    color
                } finally {
                    bitmap.recycle()
                }
            }.getOrNull()
        }
    }

    private fun computeAccentColor(bitmap: Bitmap): Color? {
        val w = bitmap.width
        val h = bitmap.height
        val stepX = (w / 12).coerceAtLeast(1)
        val stepY = (h / 12).coerceAtLeast(1)

        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var totalWeight = 0.0
        val hsv = FloatArray(3)

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = bitmap.getPixel(x, y)
                android.graphics.Color.colorToHSV(px, hsv)
                val sat = hsv[1]
                val value = hsv[2]
                // Skip near-black, near-white, and desaturated pixels for a pleasing accent
                if (value in 0.16f..0.95f && sat >= 0.14f) {
                    val weight = (sat * sat * (0.5f + value * 0.5f)).toDouble()
                    sumR += android.graphics.Color.red(px) * weight
                    sumG += android.graphics.Color.green(px) * weight
                    sumB += android.graphics.Color.blue(px) * weight
                    totalWeight += weight
                }
                x += stepX
            }
            y += stepY
        }

        if (totalWeight <= 0.01) return null
        val r = (sumR / totalWeight / 255.0).toFloat().coerceIn(0f, 1f)
        val g = (sumG / totalWeight / 255.0).toFloat().coerceIn(0f, 1f)
        val b = (sumB / totalWeight / 255.0).toFloat().coerceIn(0f, 1f)
        val candidate = Color(r, g, b, 1f)
        // Gently clamp brightness so contrast stays legible on dark OLED Now Playing surfaces
        val lum = candidate.luminance()
        return when {
            lum > 0.65f -> Color(r * 0.78f, g * 0.78f, b * 0.78f, 1f)
            lum < 0.14f -> Color(
                (r + 0.16f).coerceAtMost(1f),
                (g + 0.16f).coerceAtMost(1f),
                (b + 0.16f).coerceAtMost(1f),
                1f
            )
            else -> candidate
        }
    }
}

@Composable
fun rememberArtworkAccentTint(
    artworkUri: String?,
    fallback: Color
): Color {
    val context = LocalContext.current
    var tint by remember(artworkUri) {
        mutableStateOf(ArtworkTintCache.getCached(artworkUri) ?: fallback)
    }
    LaunchedEffect(artworkUri) {
        val extracted = ArtworkTintCache.extractOrGet(context, artworkUri)
        tint = extracted ?: fallback
    }
    return tint
}
