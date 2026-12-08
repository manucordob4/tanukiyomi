// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, Jays2Kings, Apache-2.0

package eu.kanade.tachiyomi.data.coil

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
 * once. It's only kept in memory.
 */
object CoverColors {

    private val colors = ConcurrentHashMap<Long, Int>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    operator fun get(mangaId: Long): Color? = colors[mangaId]?.let(::Color)

    fun preload(mangaId: Long, file: File) {
        if (colors.containsKey(mangaId)) return
        scope.launch {
            try {
                val options = BitmapFactory.Options().apply { inSampleSize = PRELOAD_SUB_SAMPLE }
                val bitmap = BitmapFactory.decodeFile(file.path, options) ?: return@launch
                bitmap.seedColor()?.let { colors[mangaId] = it }
            } catch (e: Exception) {
                // Colors are optional, and a disk cache entry can be evicted while it's read
                logcat(LogPriority.WARN, e) { "Failed to pick a color from cover of $mangaId" }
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
        colors[manga.id] = color
        return Color(color)
    }

    private fun Bitmap.seedColor(): Int? = asImageBitmap().themeColorOrNull()?.toArgb()

    private const val PRELOAD_SUB_SAMPLE = 4
    private const val LOAD_SIZE = 256
}
