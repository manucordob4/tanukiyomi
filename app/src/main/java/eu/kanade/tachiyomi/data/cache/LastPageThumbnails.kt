package eu.kanade.tachiyomi.data.cache

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import androidx.core.graphics.scale
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Tanukiyomi-specific file
 * A small picture of the page each entry was left on, for "Continue reading". It stays on this device: it's
 * private, kept out of backups and keyed by the local entry id.
 */
object LastPageThumbnails {

    const val MAX_SIDE = 480

    // Built from the data dir path, not noBackupFilesDir, which creates the folder on the calling thread
    fun file(context: Context, mangaId: Long): File = File(dir(context), thumbnailFileName(mangaId))

    /** Reads the page through [stream] and writes its thumbnail. Disk and decoding work: call it off the main thread. */
    fun save(context: Context, mangaId: Long, stream: () -> InputStream) {
        try {
            val thumbnail = decodeThumbnail(stream) ?: return
            val target = file(context, mangaId)
            target.parentFile?.mkdirs()
            // Written aside then renamed, so a reader never sees half a file
            val temp = File(target.parentFile, "${target.name}.tmp")
            temp.outputStream().use { thumbnail.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            thumbnail.recycle()
            temp.renameTo(target)
        } catch (e: Exception) {
            // A page in a format the platform can't decode just has no thumbnail
            logcat(LogPriority.WARN, e) { "Failed to save the last page thumbnail of $mangaId" }
        }
    }

    /** Disk work: call it off the main thread. */
    fun delete(context: Context, mangaId: Long) {
        file(context, mangaId).delete()
    }

    /** Disk work: call it off the main thread. */
    fun deleteAll(context: Context) {
        dir(context).deleteRecursively()
    }

    private fun dir(context: Context) = File(context.applicationInfo.dataDir, "no_backup/last_page")

    private fun decodeThumbnail(stream: () -> InputStream): Bitmap? {
        @Suppress("DEPRECATION")
        val decoder = stream().use { BitmapRegionDecoder.newInstance(it, false) } ?: return null
        try {
            val region = Rect(0, 0, decoder.width, thumbnailRegionHeight(decoder.width, decoder.height))
            val options = BitmapFactory.Options().apply {
                inSampleSize = thumbnailSampleSize(region.width(), region.height(), MAX_SIDE)
            }
            val decoded = decoder.decodeRegion(region, options) ?: return null
            val scale = MAX_SIDE.toFloat() / max(decoded.width, decoded.height)
            if (scale >= 1f) return decoded
            return decoded.scale((decoded.width * scale).roundToInt(), (decoded.height * scale).roundToInt())
                .also { decoded.recycle() }
        } finally {
            decoder.recycle()
        }
    }
}

internal fun thumbnailFileName(mangaId: Long) = "$mangaId.jpg"

/** The largest power of two that keeps the decoded long side at or above [maxSide]. */
internal fun thumbnailSampleSize(width: Int, height: Int, maxSide: Int): Int {
    var sampleSize = 1
    while (max(width, height) / (sampleSize * 2) >= maxSide) sampleSize *= 2
    return sampleSize
}

/** The top of a long strip page, whole otherwise: a strip scaled whole would be a sliver. */
internal fun thumbnailRegionHeight(width: Int, height: Int): Int = minOf(height, width * 2)
