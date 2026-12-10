// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, Jays2Kings, Apache-2.0

package eu.kanade.tachiyomi.data.coil

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.materialkolor.ktx.themeColorOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.model.Manga
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Tanukiyomi-specific file
 * Seed colors picked from entry covers, to theme the entry screen after its cover.
 *
 * Covers shown in the library or while browsing fill it in [preload], so an entry opened from there is themed at
 * once. Only the most recent ones are kept, in memory.
 */
object CoverColors {

    private val colors = LruCache<Long, Int>(MAX_COLORS)

    private val inFlight = ConcurrentHashMap.newKeySet<Long>()

    // Decoding is CPU-bound and runs for every cover shown, so it mustn't crowd out scrolling
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))

    operator fun get(mangaId: Long): Color? = colors[mangaId]?.let(::Color)

    fun invalidate(mangaId: Long) {
        colors.remove(mangaId)
    }

    fun preload(mangaId: Long, file: File) {
        if (colors[mangaId] != null || !inFlight.add(mangaId)) return
        scope.launch {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                var sampleSize = 1
                while (minOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= QUANTIZE_SIZE) sampleSize *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val bitmap = BitmapFactory.decodeFile(file.path, options) ?: return@launch
                bitmap.seedColor()?.let { colors.put(mangaId, it) }
            } catch (e: Exception) {
                // Colors are optional, and a disk cache entry can be evicted while it's read
                logcat(LogPriority.WARN, e) { "Failed to pick a color from cover of $mangaId" }
            } finally {
                inFlight.remove(mangaId)
            }
        }
    }

    /**
     * Picks the seed color from the cover [manga] has now, which may be newer than the preloaded one.
     */
    suspend fun load(context: Context, manga: Manga): Color? {
        val request = ImageRequest.Builder(context)
            .data(manga)
            .size(LOAD_SIZE)
            // Hardware bitmaps can't be read pixel by pixel
            .allowHardware(false)
            .build()
        val image = (context.imageLoader.execute(request) as? SuccessResult)?.image ?: return null
        val color = withContext(Dispatchers.Default) { image.toBitmap().seedColor() } ?: return null
        colors.put(manga.id, color)
        return Color(color)
    }

    private fun Bitmap.seedColor(): Int? {
        // The quantizer's cost grows with the pixels, and a thumbnail gives the same dominant color
        val scale = QUANTIZE_SIZE.toFloat() / maxOf(width, height)
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(this, (width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1), true)
        } else {
            this
        }
        return small.asImageBitmap().themeColorOrNull(maxColors = QUANTIZE_COLORS)?.toArgb()
    }

    private const val MAX_COLORS = 500
    private const val QUANTIZE_SIZE = 64

    // Enough clusters to find the dominant color; the default 128 costs four times as much
    private const val QUANTIZE_COLORS = 32
    private const val LOAD_SIZE = 256
}
