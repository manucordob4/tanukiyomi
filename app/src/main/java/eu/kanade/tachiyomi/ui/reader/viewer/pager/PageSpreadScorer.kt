package eu.kanade.tachiyomi.ui.reader.viewer.pager

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Tanukiyomi-specific file
 * Scores whether two page images are the halves of one image cut in two, from the columns that would touch.
 *
 * Halves of one image share their seam: its two columns rise and fall together down the page, and stepping
 * across it changes the colour no more than stepping between two columns inside either page. Unrelated pages
 * fail one or the other. Plain edges, like white margins, say nothing either way and never count as a spread.
 *
 * Works on pixels rather than Android bitmaps so JVM tests can cover it.
 */
internal object PageSpreadScorer {

    data class Image(
        val width: Int,
        val height: Int,
        val pixels: IntArray,
    ) {
        init {
            require(width > 0 && height > 0)
            require(pixels.size == width * height)
        }

        fun pixel(x: Int, y: Int): Int = pixels[y * width + x]
    }

    data class Result(
        /** How closely the two edge columns rise and fall together, from -1 to 1. */
        val correlation: Float,
        /** The colour change across the seam over the change between two columns inside a page. */
        val seamJump: Float,
        /** The less varied edge's spread of brightness. */
        val edgeSpread: Float,
        val verticalOffset: Int,
        val isSpread: Boolean,
    )

    fun score(first: Image, second: Image, isR2L: Boolean): Result {
        // The first page read sits on the right in R2L, so its left edge meets the second's right edge
        val firstX = if (isR2L) 0 else first.width - 1
        val firstInnerX = if (isR2L) min(1, first.width - 1) else max(0, first.width - 2)
        val secondX = if (isR2L) second.width - 1 else 0
        val secondInnerX = if (isR2L) max(0, second.width - 2) else min(1, second.width - 1)

        // Scans skip the top and bottom, where page numbers and trims differ between halves
        val margin = first.height * VERTICAL_MARGIN_PERCENT / 100
        val maxOffset = max(1, min(first.height, second.height) * MAX_VERTICAL_OFFSET_PERCENT / 100)

        var best = Result(-1f, Float.MAX_VALUE, 0f, 0, false)
        for (offset in -maxOffset..maxOffset) {
            val rows = (margin until first.height - margin).filter { y ->
                val secondY = mapY(y, first.height, second.height) + offset
                secondY in 0 until second.height
            }
            if (rows.size < MIN_ROWS) continue
            val firstEdge = FloatArray(rows.size) { brightness(first.pixel(firstX, rows[it])) }
            val secondEdge = FloatArray(rows.size) {
                brightness(second.pixel(secondX, mapY(rows[it], first.height, second.height) + offset))
            }

            // A scan's halves can differ in overall brightness, which says nothing about the seam
            val brightnessShift = secondEdge.average().toFloat() - firstEdge.average().toFloat()
            var across = 0f
            var inside = 0f
            rows.forEachIndexed { i, y ->
                val secondY = mapY(y, first.height, second.height) + offset
                across += abs(firstEdge[i] + brightnessShift - secondEdge[i])
                inside += (
                    abs(firstEdge[i] - brightness(first.pixel(firstInnerX, y))) +
                        abs(secondEdge[i] - brightness(second.pixel(secondInnerX, secondY)))
                    ) / 2
            }
            // The extra level per row keeps two near-identical edges from dividing by almost nothing
            val seamJump = across / (inside + rows.size)
            val correlation = correlation(firstEdge, secondEdge)
            val edgeSpread = min(standardDeviation(firstEdge), standardDeviation(secondEdge))
            if (correlation > best.correlation) {
                best = Result(
                    correlation = correlation,
                    seamJump = seamJump,
                    edgeSpread = edgeSpread,
                    verticalOffset = offset,
                    isSpread = edgeSpread >= MIN_EDGE_SPREAD &&
                        correlation >= MIN_CORRELATION &&
                        seamJump <= if (correlation >= STRONG_CORRELATION) MAX_STRONG_SEAM_JUMP else MAX_SEAM_JUMP,
                )
            }
        }
        return best
    }

    private fun mapY(y: Int, fromHeight: Int, toHeight: Int): Int = y * toHeight / fromHeight

    private fun brightness(color: Int): Float =
        ((color shr 16 and 0xff) * 3 + (color shr 8 and 0xff) * 6 + (color and 0xff)) / 10f

    private fun correlation(a: FloatArray, b: FloatArray): Float {
        val meanA = a.average().toFloat()
        val meanB = b.average().toFloat()
        var covariance = 0f
        var varianceA = 0f
        var varianceB = 0f
        for (i in a.indices) {
            val da = a[i] - meanA
            val db = b[i] - meanB
            covariance += da * db
            varianceA += da * da
            varianceB += db * db
        }
        val scale = sqrt(varianceA * varianceB)
        return if (scale > 0f) covariance / scale else 0f
    }

    private fun standardDeviation(values: FloatArray): Float {
        val mean = values.average().toFloat()
        return sqrt(values.fold(0f) { sum, value -> sum + (value - mean) * (value - mean) } / values.size)
    }

    // Measured on real manga at the detector's 384-row scale: halves of one image correlate 0.87-0.99 with a
    // seam jump of 0.9-1.7, the high jumps coming from slanted line art, while consecutive unrelated pages
    // stayed under 0.5. The lower pair of limits keeps weaker matches to a clean seam
    private const val VERTICAL_MARGIN_PERCENT = 8
    private const val MAX_VERTICAL_OFFSET_PERCENT = 3
    private const val MIN_ROWS = 24
    private const val MIN_EDGE_SPREAD = 15f
    private const val MIN_CORRELATION = 0.7f
    private const val MAX_SEAM_JUMP = 1.2f
    private const val STRONG_CORRELATION = 0.85f
    private const val MAX_STRONG_SEAM_JUMP = 2f
}
