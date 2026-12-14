// Adapted from https://github.com/shreyagarwal72/Spectra
// Copyright Spectra (shreyagarwal72), GPL-3.0-or-later
package eu.kanade.tachiyomi.data.saver

import android.graphics.Bitmap
import android.os.Build
import ca.mpreg.imagedecoder.ImageDecoder
import logcat.LogPriority
import logcat.asLog
import logcat.logcat
import okio.Buffer
import tachiyomi.core.common.util.system.ImageUtil
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Tanukiyomi-specific file
 *
 * Wraps [data] so it gives the image sharpened and encoded as WebP, or the image as it is when it's animated or can't
 * be decoded. The work runs once, the first time the result is read.
 */
fun sharpenedWebp(data: () -> InputStream): () -> InputStream {
    val bytes by lazy {
        val source = data().use { Buffer().readFrom(it) }
        encodeSharpenedWebp(source) ?: source.readByteArray()
    }
    return { ByteArrayInputStream(bytes) }
}

private fun encodeSharpenedWebp(source: Buffer): ByteArray? {
    if (ImageUtil.isAnimatedAndSupported(source)) return null
    val pixels: IntArray
    val width: Int
    val height: Int
    try {
        ImageDecoder.open(source.peek().inputStream()).use { decoder ->
            if (maxOf(decoder.width, decoder.height) > MAX_WEBP_SIDE) return null
            val bitmap = decoder.decodeToBitmap()
            width = bitmap.width
            height = bitmap.height
            pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            bitmap.recycle()
        }
    } catch (e: Exception) {
        logcat("SharpenedWebp", LogPriority.ERROR) { "Couldn't decode the page to sharpen it: ${e.asLog()}" }
        return null
    }
    sharpen(pixels, width, height)
    val sharpened = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Bitmap.CompressFormat.WEBP_LOSSY
    } else {
        @Suppress("DEPRECATION")
        Bitmap.CompressFormat.WEBP
    }
    return try {
        ByteArrayOutputStream().use { output ->
            // The original is saved instead of an empty file when encoding fails
            if (sharpened.compress(format, WEBP_QUALITY, output)) output.toByteArray() else null
        }
    } finally {
        sharpened.recycle()
    }
}

/**
 * A 3×3 unsharp mask in place: each pixel moves away from the average of its four neighbours. Only the rows above and
 * at the pixel are copied, so the page is held once rather than twice.
 */
internal fun sharpen(pixels: IntArray, w: Int, h: Int) {
    if (w < 3 || h < 3) return
    var above = pixels.copyOfRange(0, w)
    var row = IntArray(w)
    for (y in 1 until h - 1) {
        val start = y * w
        pixels.copyInto(row, 0, start, start + w)
        for (x in 1 until w - 1) {
            val center = row[x]
            val up = above[x]
            val down = pixels[start + w + x]
            val left = row[x - 1]
            val right = row[x + 1]
            pixels[start + x] = (center and ALPHA_MASK) or
                (sharpenChannel(center, up, down, left, right, 16) shl 16) or
                (sharpenChannel(center, up, down, left, right, 8) shl 8) or
                sharpenChannel(center, up, down, left, right, 0)
        }
        val swap = above
        above = row
        row = swap
    }
}

@Suppress("NOTHING_TO_INLINE")
private inline fun sharpenChannel(center: Int, up: Int, down: Int, left: Int, right: Int, shift: Int): Int {
    val value = (center shr shift) and 0xFF
    val average = (
        ((up shr shift) and 0xFF) +
            ((down shr shift) and 0xFF) +
            ((left shr shift) and 0xFF) +
            ((right shr shift) and 0xFF)
        ) shr 2
    return (value + ((value - average) * SHARPEN_AMOUNT).toInt()).coerceIn(0, 255)
}

private const val ALPHA_MASK = 0xFF000000.toInt()
private const val SHARPEN_AMOUNT = 0.3f
private const val WEBP_QUALITY = 90

// WebP stores each side in 14 bits
private const val MAX_WEBP_SIDE = 16383
