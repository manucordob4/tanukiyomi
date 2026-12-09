package eu.kanade.tachiyomi.data.download

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import ca.mpreg.imagedecoder.ImageDecoder
import com.awxkee.jxlcoder.JxlChannelsConfiguration
import com.awxkee.jxlcoder.JxlCoder
import com.awxkee.jxlcoder.JxlCompressionOption
import com.hippo.unifile.UniFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
        val jxl = withContext(Dispatchers.Default) {
            smallerOrNull(original.size) { encode(original) }
        } ?: return page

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
            ImageUtil.ImageType.PNG -> {
                val flags = readPngFlags(bytes)
                if (!flags.valid || flags.hasAcTL || flags.hasExif) null else encodePixels(bytes)
            }
            // Lossy WebP images (most webtoons) expand dramatically under lossless JXL, so skip WebP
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

    internal data class PngFlags(
        val valid: Boolean,
        val hasAcTL: Boolean = false,
        val hasExif: Boolean = false,
    )

    /**
     * Walks PNG chunk headers up to `IDAT` / `IEND` so animation (`acTL`) and EXIF (`eXIf`) detection
     * inspects chunk types rather than arbitrary payload or text bytes.
     */
    internal fun readPngFlags(bytes: ByteArray): PngFlags {
        if (bytes.size < PNG_SIGNATURE.size || !PNG_SIGNATURE.indices.all { bytes[it] == PNG_SIGNATURE[it] }) {
            return PngFlags(valid = false)
        }
        var offset = PNG_SIGNATURE.size
        var hasAcTL = false
        var hasExif = false
        while (offset + 8 <= bytes.size) {
            val length =
                ((bytes[offset].toLong() and 0xFF) shl 24) or
                    ((bytes[offset + 1].toLong() and 0xFF) shl 16) or
                    ((bytes[offset + 2].toLong() and 0xFF) shl 8) or
                    (bytes[offset + 3].toLong() and 0xFF)
            val nextOffset = offset.toLong() + 12L + length
            if (length < 0 || nextOffset > bytes.size) {
                return PngFlags(valid = false)
            }
            val type =
                ((bytes[offset + 4].toInt() and 0xFF) shl 24) or
                    ((bytes[offset + 5].toInt() and 0xFF) shl 16) or
                    ((bytes[offset + 6].toInt() and 0xFF) shl 8) or
                    (bytes[offset + 7].toInt() and 0xFF)
            when (type) {
                CHUNK_ACTL -> hasAcTL = true
                CHUNK_EXIF -> hasExif = true
                CHUNK_IDAT, CHUNK_IEND -> return PngFlags(valid = true, hasAcTL = hasAcTL, hasExif = hasExif)
            }
            offset = nextOffset.toInt()
        }
        return PngFlags(valid = false)
    }

    private fun fourCc(a: Char, b: Char, c: Char, d: Char): Int =
        ((a.code and 0xFF) shl 24) or
            ((b.code and 0xFF) shl 16) or
            ((c.code and 0xFF) shl 8) or
            (d.code and 0xFF)

    private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private val CHUNK_ACTL = fourCc('a', 'c', 'T', 'L')
    private val CHUNK_EXIF = fourCc('e', 'X', 'I', 'f')
    private val CHUNK_IDAT = fourCc('I', 'D', 'A', 'T')
    private val CHUNK_IEND = fourCc('I', 'E', 'N', 'D')
}
