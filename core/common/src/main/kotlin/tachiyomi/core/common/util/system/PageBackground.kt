package tachiyomi.core.common.util.system

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LightingColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.core.graphics.scale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Tanukiyomi-specific file
 *
 * How the automatic background fills the space around a page.
 */
enum class AutomaticBackgroundStyle {
    /** The colour of the page's edges, split per side and graded top to bottom when they differ. */
    SOLID,

    /** The page's outermost pixels stretched outwards, so art that bleeds off the page carries on past it. */
    EXTENDED_EDGES,

    /** A blurred, darkened copy of the page behind it. */
    AMBIENT,
}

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

/** One colour standing for this background, for what surrounds the page, or null when it has none. */
fun Drawable.representativeColor(): Int? = when (this) {
    is ColorDrawable -> color
    is GradientDrawable -> colors?.firstOrNull()
    is SplitDrawable -> left.representativeColor()
    is ExtendedEdgesDrawable -> averageColor
    is AmbientDrawable -> averageColor
    else -> null
}

/** Each channel of this colour scaled by the same channel of [filter], as a [LightingColorFilter] multiplies them. */
private fun Int.multipliedBy(filter: Int): Int {
    fun channel(shift: Int) = ((this shr shift) and 0xFF) * ((filter shr shift) and 0xFF) / 255
    return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

private fun averageOf(vararg bitmaps: Bitmap, scale: Float = 1f): Int {
    var red = 0L
    var green = 0L
    var blue = 0L
    var count = 0
    bitmaps.forEach { bitmap ->
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        pixels.forEach {
            red += (it shr 16) and 0xFF
            green += (it shr 8) and 0xFF
            blue += it and 0xFF
        }
        count += pixels.size
    }
    if (count == 0) return BLACK
    fun channel(sum: Long) = ((sum / count) * scale).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (channel(red) shl 16) or (channel(green) shl 8) or channel(blue)
}

/** Builds the background of [style] other than [AutomaticBackgroundStyle.SOLID] from [image]. */
internal fun imageBackground(context: Context, image: Bitmap, style: AutomaticBackgroundStyle, dimPaper: Boolean): Drawable =
    when (style) {
        AutomaticBackgroundStyle.EXTENDED_EDGES -> ExtendedEdgesDrawable(image, dimPaper && context.isNight())
        else -> AmbientDrawable(image)
    }

private fun Context.isNight() =
    resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

/**
 * Cleans up the colours of a solid background: the near white and near black of scanned paper become white and
 * black, and with [dimPaper] at night white turns to a softer paper tone so the margins don't glare.
 */
internal fun Drawable.finished(context: Context, dimPaper: Boolean): Drawable {
    val dim = dimPaper && context.isNight()
    fun finish(color: Int): Int {
        val cleaned = color.cleaned()
        return if (dim && cleaned == WHITE) DIMMED_PAPER else cleaned
    }
    return when (this) {
        is ColorDrawable -> ColorDrawable(finish(color))
        is GradientDrawable -> colors?.let { GradientDrawable(orientation, it.map(::finish).toIntArray()) } ?: this
        is SplitDrawable -> SplitDrawable(left.finished(context, dimPaper), right.finished(context, dimPaper))
        else -> this
    }
}

/** Grey with hardly any colour that is nearly white or black, as scanned paper and ink often are, made pure. */
internal fun Int.cleaned(): Int {
    val red = (this shr 16) and 0xFF
    val green = (this shr 8) and 0xFF
    val blue = this and 0xFF
    val high = max(red, max(green, blue))
    val low = min(red, min(green, blue))
    val saturation = if (high == 0) 0f else (high - low) / high.toFloat()
    if (saturation > MAX_PAPER_SATURATION) return this
    val luminance = (0.299f * red + 0.587f * green + 0.114f * blue) / 255f
    return when {
        luminance >= MIN_PAPER_WHITE -> WHITE
        luminance <= MAX_INK_BLACK -> BLACK
        else -> this
    }
}

private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()
private const val DIMMED_PAPER = 0xFFD9D5CC.toInt()
private const val MAX_PAPER_SATURATION = 0.1f
private const val MIN_PAPER_WHITE = 0.86f
private const val MAX_INK_BLACK = 0.1f

/**
 * The outermost column on each side, or row at the top and bottom, stretched over the space beside the page. Which
 * pair shows depends on whether the page leaves room at its sides or above and below.
 */
internal class ExtendedEdgesDrawable(image: Bitmap, dimmed: Boolean) : Drawable() {
    private val imageRatio = image.width / image.height.toFloat()
    private val insetX = (image.width * EDGE_INSET).toInt().coerceIn(0, image.width - 1)
    private val insetY = (image.height * EDGE_INSET).toInt().coerceIn(0, image.height - 1)
    private val left = image.edgeStrip(insetX, 0, 1, image.height)
    private val right = image.edgeStrip(image.width - 1 - insetX, 0, 1, image.height)
    private val top = image.edgeStrip(0, insetY, image.width, 1)
    private val bottom = image.edgeStrip(0, image.height - 1 - insetY, image.width, 1)

    // Dimmed, white turns into the same paper tone as a dimmed solid background
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        if (dimmed) colorFilter = LightingColorFilter(DIMMED_PAPER, 0)
    }

    // The strips that show: a portrait page leaves room at its sides on most screens, a wide one above and below
    val averageColor = (if (imageRatio < 1f) averageOf(left, right) else averageOf(top, bottom))
        .let { if (dimmed) it.multipliedBy(DIMMED_PAPER) else it }

    // Worked out once per size, as draw runs every frame
    private var firstStrip = left
    private var secondStrip = right
    private val firstArea = RectF()
    private val secondArea = RectF()
    private val firstFade = Paint()
    private val secondFade = Paint()

    override fun onBoundsChange(bounds: Rect) {
        if (bounds.isEmpty) return
        val roomAtSides = bounds.width() / bounds.height().toFloat() > imageRatio
        val areaLeft = bounds.left.toFloat()
        val areaTop = bounds.top.toFloat()
        val areaRight = bounds.right.toFloat()
        val areaBottom = bounds.bottom.toFloat()
        val centerX = bounds.exactCenterX()
        val centerY = bounds.exactCenterY()
        if (roomAtSides) {
            firstStrip = left
            secondStrip = right
            firstArea.set(areaLeft, areaTop, centerX, areaBottom)
            secondArea.set(centerX, areaTop, areaRight, areaBottom)
            firstFade.shader = fade(areaLeft, centerY, centerX, centerY)
            secondFade.shader = fade(areaRight, centerY, centerX, centerY)
        } else {
            firstStrip = top
            secondStrip = bottom
            firstArea.set(areaLeft, areaTop, areaRight, centerY)
            secondArea.set(areaLeft, centerY, areaRight, areaBottom)
            firstFade.shader = fade(centerX, areaTop, centerX, centerY)
            secondFade.shader = fade(centerX, areaBottom, centerX, centerY)
        }
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        // The art is drawn over each area, fading into the average colour towards the screen's edge, so it carries on
        // next to the page and calms down away from it
        canvas.drawBitmap(firstStrip, null, firstArea, paint)
        canvas.drawRect(firstArea, firstFade)
        canvas.drawBitmap(secondStrip, null, secondArea, paint)
        canvas.drawRect(secondArea, secondFade)
    }

    /** From the average colour at the screen's edge ([edgeX], [edgeY]) to clear at the page ([pageX], [pageY]). */
    private fun fade(edgeX: Float, edgeY: Float, pageX: Float, pageY: Float) = LinearGradient(
        edgeX,
        edgeY,
        pageX,
        pageY,
        averageColor,
        averageColor and 0x00FFFFFF,
        Shader.TileMode.CLAMP,
    )

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        firstFade.alpha = alpha
        secondFade.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE

    private companion object {
        // Clear of the thin border scans and crops can leave
        const val EDGE_INSET = 0.01f

        // Short, so stretching it smooths the art's fine lines into soft bands
        const val STRIP_LENGTH = 48
    }

    private fun Bitmap.edgeStrip(x: Int, y: Int, width: Int, height: Int): Bitmap {
        val strip = Bitmap.createBitmap(this, x, y, width, height)
        val scaled = if (width == 1) strip.scale(1, STRIP_LENGTH) else strip.scale(STRIP_LENGTH, 1)
        if (scaled !== strip) strip.recycle()
        return scaled.copy(Bitmap.Config.ARGB_8888, false).also { if (it !== scaled) scaled.recycle() }
    }
}

/** A tiny copy of the page, drawn large with filtering so it comes out blurred, and darkened behind the page. */
internal class AmbientDrawable(image: Bitmap) : Drawable() {
    private val small = image.scale(BLUR_WIDTH, max(1, BLUR_WIDTH * image.height / image.width))
        .let { scaled -> scaled.copy(Bitmap.Config.ARGB_8888, false).also { if (it !== scaled) scaled.recycle() } }
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = LightingColorFilter(DARKEN, 0) }
    val averageColor = averageOf(small, scale = (DARKEN and 0xFF) / 255f)
    private val destination = RectF()

    override fun onBoundsChange(bounds: Rect) {
        // Centre-cropped, so it fills the screen whichever way the page leaves room
        val scale = max(bounds.width() / small.width.toFloat(), bounds.height() / small.height.toFloat())
        val width = small.width * scale
        val height = small.height * scale
        val left = bounds.exactCenterX() - width / 2
        val top = bounds.exactCenterY() - height / 2
        destination.set(left, top, left + width, top + height)
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        // The crop overflows the bounds, and webtoon items lie next to each other
        val saved = canvas.save()
        canvas.clipRect(bounds)
        canvas.drawBitmap(small, null, destination, paint)
        canvas.restoreToCount(saved)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter ?: LightingColorFilter(DARKEN, 0)
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE

    private companion object {
        const val BLUR_WIDTH = 12

        // About half brightness, so the page stands out from its own blur
        const val DARKEN = 0xFF7A7A7A.toInt()
    }
}

/**
 * Draws [left] behind the left half and [right] behind the right half, for two pages shown side by side.
 */
internal class SplitDrawable(val left: Drawable, val right: Drawable) : Drawable() {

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
