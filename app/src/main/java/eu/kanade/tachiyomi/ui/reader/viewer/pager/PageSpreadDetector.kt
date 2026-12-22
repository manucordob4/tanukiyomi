// Adapted from https://github.com/HaoweiLi97/mihon_img_upscale
// Copyright HaoweiLi97, Apache-2.0
package eu.kanade.tachiyomi.ui.reader.viewer.pager

import android.graphics.Bitmap
import ca.mpreg.imagedecoder.ImageDecoder
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import tachiyomi.core.common.util.system.ImageUtil.toBitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Tanukiyomi-specific file
 * Tells whether two loaded pages are the halves of one spread, from how well their touching edges continue.
 */
internal object PageSpreadDetector {

    /** [first] comes before [second] in reading order. */
    fun isSpread(first: ReaderPage, second: ReaderPage, isR2L: Boolean): Boolean {
        val firstImage = decode(first) ?: return false
        val secondImage = decode(second) ?: run {
            firstImage.recycle()
            return false
        }
        try {
            if (!hasCompatibleDimensions(firstImage, secondImage)) return false
            return PageSpreadScorer.score(toImage(firstImage), toImage(secondImage), isR2L).isSpread
        } finally {
            firstImage.recycle()
            secondImage.recycle()
        }
    }

    private fun decode(page: ReaderPage): Bitmap? {
        val stream = page.stream ?: return null
        return try {
            // The reader's own decoder, so JPEG XL and AVIF spreads are found too
            ImageDecoder.open(stream()).use { decoder ->
                // Its frames are 16-bit per channel, which the 8-bit copy below can't take
                if (decoder.isHdr || decoder.width <= 0 || decoder.height <= 0) return null
                // The decoder averages as it samples down. Scaling a full page in one step instead aliases
                // screentone into edge noise that hides the seam
                val sampleSize = max(1, max(decoder.height / SCORING_HEIGHT, decoder.width / MAX_DECODE_WIDTH))
                decoder.decode(null, sampleSize).use { it.toBitmap() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun hasCompatibleDimensions(first: Bitmap, second: Bitmap): Boolean {
        val firstRatio = first.width.toFloat() / first.height
        val secondRatio = second.width.toFloat() / second.height
        val heightRatio = first.height.toFloat() / second.height
        if (firstRatio > MAX_HALF_ASPECT_RATIO || secondRatio > MAX_HALF_ASPECT_RATIO) return false
        if (heightRatio !in MIN_SIZE_RATIO..MAX_SIZE_RATIO) return false
        return abs(firstRatio - secondRatio) <= MAX_ASPECT_RATIO_DELTA
    }

    private fun toImage(bitmap: Bitmap): PageSpreadScorer.Image {
        val height = minOf(SCORING_HEIGHT, bitmap.height).coerceAtLeast(MIN_SCORING_HEIGHT)
        val width = (bitmap.width * height.toFloat() / bitmap.height).roundToInt().coerceAtLeast(MIN_SCORING_WIDTH)
        val scaled = Bitmap.createScaledBitmap(bitmap, width, height, true)
        val pixels = IntArray(width * height)
        scaled.getPixels(pixels, 0, width, 0, 0, width, height)
        if (scaled !== bitmap) scaled.recycle()
        return PageSpreadScorer.Image(width, height, pixels)
    }

    private const val SCORING_HEIGHT = 384
    private const val MAX_DECODE_WIDTH = 1024
    private const val MIN_SCORING_HEIGHT = 96
    private const val MIN_SCORING_WIDTH = 48
    private const val MAX_HALF_ASPECT_RATIO = 1.7f
    private const val MIN_SIZE_RATIO = 0.75f
    private const val MAX_SIZE_RATIO = 1.33f
    private const val MAX_ASPECT_RATIO_DELTA = 0.35f
}
