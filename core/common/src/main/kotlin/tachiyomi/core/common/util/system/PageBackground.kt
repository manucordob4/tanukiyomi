package tachiyomi.core.common.util.system

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import kotlin.math.abs

/**
 * Tanukiyomi-specific file
 */
internal object PageBackground {

    enum class Edge { TOP, BOTTOM, LEFT, RIGHT }

    private const val SAMPLES_PER_EDGE = 24
    private const val MIN_SHARE = 0.8
    private const val MAX_CHANNEL_DISTANCE = 30

    // Averaging a small block hides screentone dots, which make single pixels of a grey area look black or white
    private const val BLOCK_RADIUS = 2

    private const val EDGE_INSET = 0.005

    /**
     * The colour of most of the given [edges], or null when no single colour covers [MIN_SHARE] of them.
     * Panels that bleed off the edge break up the border, so a strict "every sample matches" check misses grey pages.
     */
    fun dominantEdgeColor(width: Int, height: Int, edges: Collection<Edge>, pixelAt: (x: Int, y: Int) -> Int): Int? {
        val samples = edgeSamples(width, height, edges).map { (x, y) -> blockAverage(width, height, x, y, pixelAt) }
        if (samples.isEmpty()) return null
        val median = rgb(
            samples.map { it.red }.sorted()[samples.size / 2],
            samples.map { it.green }.sorted()[samples.size / 2],
            samples.map { it.blue }.sorted()[samples.size / 2],
        )
        val matching = samples.filter { it.isCloseTo(median) }
        if (matching.size < samples.size * MIN_SHARE) return null
        return rgb(
            matching.sumOf { it.red } / matching.size,
            matching.sumOf { it.green } / matching.size,
            matching.sumOf { it.blue } / matching.size,
        )
    }

    private fun edgeSamples(width: Int, height: Int, edges: Collection<Edge>): List<Pair<Int, Int>> {
        // Close to the edge, since a page's white margin can be thinner than the art's distance from it on a spread
        val left = ((width * EDGE_INSET).toInt()).coerceAtLeast(BLOCK_RADIUS)
        val right = width - 1 - left
        val top = 5
        val bottom = height - 6
        return (0..<SAMPLES_PER_EDGE).flatMap { i ->
            val x = left + (right - left) * i / (SAMPLES_PER_EDGE - 1)
            val y = top + (bottom - top) * i / (SAMPLES_PER_EDGE - 1)
            edges.map { edge ->
                when (edge) {
                    Edge.TOP -> x to top
                    Edge.BOTTOM -> x to bottom
                    Edge.LEFT -> left to y
                    Edge.RIGHT -> right to y
                }
            }
        }
    }

    private fun blockAverage(width: Int, height: Int, x: Int, y: Int, pixelAt: (x: Int, y: Int) -> Int): Int {
        val pixels = (y - BLOCK_RADIUS..y + BLOCK_RADIUS).flatMap { blockY ->
            (x - BLOCK_RADIUS..x + BLOCK_RADIUS).map { blockX ->
                pixelAt(blockX.coerceIn(0, width - 1), blockY.coerceIn(0, height - 1))
            }
        }
        return rgb(
            pixels.sumOf { it.red } / pixels.size,
            pixels.sumOf { it.green } / pixels.size,
            pixels.sumOf { it.blue } / pixels.size,
        )
    }

    private val Int.red get() = (this shr 16) and 0xFF
    private val Int.green get() = (this shr 8) and 0xFF
    private val Int.blue get() = this and 0xFF

    private fun Int.isCloseTo(other: Int) =
        abs(red - other.red) < MAX_CHANNEL_DISTANCE &&
            abs(green - other.green) < MAX_CHANNEL_DISTANCE &&
            abs(blue - other.blue) < MAX_CHANNEL_DISTANCE

    private fun rgb(red: Int, green: Int, blue: Int) = (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
}

/**
 * Draws [left] behind the left half and [right] behind the right half, for two pages shown side by side.
 */
internal class SplitDrawable(private val left: Drawable, private val right: Drawable) : Drawable() {

    override fun onBoundsChange(bounds: Rect) {
        val middle = bounds.centerX()
        left.setBounds(bounds.left, bounds.top, middle, bounds.bottom)
        right.setBounds(middle, bounds.top, bounds.right, bounds.bottom)
    }

    override fun draw(canvas: Canvas) {
        left.draw(canvas)
        right.draw(canvas)
    }

    override fun setAlpha(alpha: Int) {
        left.alpha = alpha
        right.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        left.colorFilter = colorFilter
        right.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
