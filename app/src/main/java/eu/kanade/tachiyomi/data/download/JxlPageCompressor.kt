package eu.kanade.tachiyomi.data.download

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import ca.mpreg.imagedecoder.ImageDecoder
import com.awxkee.jxlcoder.JxlChannelsConfiguration
import com.awxkee.jxlcoder.JxlCoder
import com.awxkee.jxlcoder.JxlCompressionOption
import com.hippo.unifile.UniFile
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import logcat.LogPriority
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import java.io.IOException

/**
 * Tanukiyomi-specific file
 * Re-encodes downloaded pages to JPEG XL without losing any pixel, keeping the original when that doesn't shrink it.
 */
object JxlPageCompressor {

    // Pages download in parallel, but a decoded webtoon strip can take tens of MB, so pages are encoded one by one
    private val mutex = Mutex()

    /**
     * Replaces [page] with a smaller JPEG XL copy and returns the file that now holds the page.
     */
    suspend fun compress(page: UniFile): UniFile = mutex.withLock {
        val original = try {
            page.openInputStream().use { it.readBytes() }
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Couldn't read ${page.name} to compress it" }
            return page
        }
        val jxl = smallerOrNull(original.size) { encode(original) } ?: return page

        val dir = page.parentFile ?: return page
        val pageName = page.name?.substringBeforeLast('.') ?: return page
        val tmpName = "$pageName.jxl.tmp"
        dir.findFile(tmpName)?.delete()
        val jxlFile = dir.createFile(tmpName) ?: return page
        try {
            jxlFile.openOutputStream().use { it.write(jxl) }
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Couldn't write the JPEG XL copy of ${page.name}" }
            jxlFile.delete()
            return page
        }
        if (!page.delete()) {
            jxlFile.delete()
            return page
        }
        // The original is gone, so failing here makes the page download again
        if (!jxlFile.renameTo("$pageName.jxl")) {
            jxlFile.delete()
            throw IOException("Could not rename $tmpName")
        }
        jxlFile
    }

    /**
     * Returns what [encode] produced only when it's smaller than the [originalSize]-byte page, or null to keep the
     * original, also when encoding failed.
     */
    internal fun smallerOrNull(originalSize: Int, encode: () -> ByteArray?): ByteArray? {
        val encoded = try {
            encode()
        } catch (e: Throwable) {
            // Native encoding can also fail with errors such as OutOfMemoryError, and the download must go on
            logcat(LogPriority.WARN, e) { "Couldn't encode the page to JPEG XL" }
            return null
        }
        return encoded?.takeIf { it.isNotEmpty() && it.size < originalSize }
    }

    private fun encode(bytes: ByteArray): ByteArray? {
        return when (ImageUtil.findImageType(bytes.inputStream())) {
            // Lossless transcoding: the JPEG can be rebuilt bit for bit from the JPEG XL file
            ImageUtil.ImageType.JPEG -> JxlCoder.Convenience.construct(bytes)
            ImageUtil.ImageType.PNG -> if (isApng(bytes)) null else encodePixels(bytes)
            ImageUtil.ImageType.WEBP -> encodePixels(bytes)
            else -> null
        }
    }

    private fun encodePixels(bytes: ByteArray): ByteArray? {
        if (ImageDecoder.open(bytes.inputStream()).use { it.pages > 1 }) return null
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        try {
            // The encoder unpremultiplies alpha and converts 16-bit pixels, which would change them
            if (bitmap.config != Bitmap.Config.ARGB_8888 || bitmap.hasAlpha()) return null
            return JxlCoder.encode(
                bitmap,
                channelsConfiguration = JxlChannelsConfiguration.RGB,
                compressionOption = JxlCompressionOption.LOSSLESS,
            )
        } finally {
            bitmap.recycle()
        }
    }

    // An APNG declares its animation in an acTL chunk before the image data
    private fun isApng(bytes: ByteArray): Boolean = bytes.indexOf("acTL") in 0..<bytes.indexOf("IDAT")

    private fun ByteArray.indexOf(chunkType: String): Int {
        val target = chunkType.toByteArray()
        return (0..size - target.size).firstOrNull { start ->
            target.indices.all { this[start + it] == target[it] }
        } ?: -1
    }
}
