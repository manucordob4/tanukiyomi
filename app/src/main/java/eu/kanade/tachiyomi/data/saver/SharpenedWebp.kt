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
    val bitmap = try {
        ImageDecoder.open(source.peek().inputStream()).use { it.decodeToBitmap() }
    } catch (e: Exception) {
        logcat("SharpenedWebp", LogPriority.ERROR) { "Couldn't decode the page to sharpen it: ${e.asLog()}" }
        return null
    }
    val sharpened = bitmap.sharpened()
    bitmap.recycle()
    val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Bitmap.CompressFormat.WEBP_LOSSY
    } else {
        @Suppress("DEPRECATION")
        Bitmap.CompressFormat.WEBP
    }
    return ByteArrayOutputStream().use { output ->
        sharpened.compress(format, WEBP_QUALITY, output)
        sharpened.recycle()
        output.toByteArray()
    }
}

/** A 3×3 unsharp mask: each pixel moves away from the average of its four neighbours. */
private fun Bitmap.sharpened(): Bitmap {
    val w = width
    val h = height
    val pixels = IntArray(w * h)
    getPixels(pixels, 0, w, 0, 0, w, h)
    val out = pixels.copyOf()
    for (y in 1 until h - 1) {
        for (x in 1 until w - 1) {
            val index = y * w + x
            val center = pixels[index]
            val up = pixels[index - w]
            val down = pixels[index + w]
            val left = pixels[index - 1]
            val right = pixels[index + 1]
            out[index] = (center and ALPHA_MASK) or
                (sharpenChannel(center, up, down, left, right, 16) shl 16) or
                (sharpenChannel(center, up, down, left, right, 8) shl 8) or
                sharpenChannel(center, up, down, left, right, 0)
        }
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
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
