package eu.kanade.tachiyomi.ui.reader.viewer.pager

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewOutlineProvider
import androidx.viewpager.widget.ViewPager
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPageImageView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Tanukiyomi-specific file
 *
 * Turns pages like a book: the page being turned swings over the spine at the screen's edge while the page beneath
 * stays put. The spine is on the left when reading left to right and on the right otherwise.
 *
 * Light makes it read as paper rather than a flat card: the turning page lifts and casts a shadow, darkens as it
 * faces away and has rounded corners, while the page beneath comes out of its shade as it's uncovered.
 *
 * Pages before the shown one have negative positions, so with the spine on the left those are the ones turning; the
 * pager must draw them on top, which `reverseDrawingOrder` does.
 *
 * With a [curl], the turning page bends like paper instead of swinging as a card; the card turn covers the first
 * frames of each turn until the curl is drawn, and every turn if the curl can't run.
 */
class BookPageTransformer(
    private val spineOnLeft: Boolean,
    /** The reader's background, read on each frame so a theme change applies at once. */
    private val canvasColor: () -> Int,
    private val curl: PageCurlView?,
) : ViewPager.PageTransformer {

    override fun transformPage(page: View, position: Float) {
        val inMotion = position != 0f && abs(position) < 1f
        if (!inMotion) {
            curl?.stop(page)
            page.resetBookTurn()
            return
        }
        val progress = abs(position)
        val isTurning = (position < 0f) == spineOnLeft
        // Every page stays where the shown one is, the turning one only rotates
        page.translationX = -position * page.width
        page.pivotX = if (spineOnLeft) 0f else page.width.toFloat()
        page.pivotY = page.height / 2f
        // Far enough that the page swinging towards the reader isn't cut off
        page.cameraDistance = page.width * CAMERA_DISTANCE_FACTOR
        // A transparent page would show the one under it through its margins
        val automaticBackground = page.automaticBackground()
        if (automaticBackground != null) page.background = automaticBackground else page.setBackgroundColor(canvasColor())

        val shade = page.shade()
        if (isTurning && curl?.curl(page, progress, spineOnLeft) == true) {
            page.hideForCurl()
        } else if (isTurning) {
            page.alpha = 1f
            val lift = sin(progress * PI).toFloat()
            page.rotationY = MAX_ROTATION * position
            page.scaleX = 1f + MAX_LIFT_SCALE * lift
            page.scaleY = page.scaleX
            page.translationZ = MAX_LIFT_ELEVATION_DP * page.resources.displayMetrics.density * lift
            page.outlineProvider = RoundedPageOutline
            page.clipToOutline = true
            // Squared, so the page stays lit while it still faces the reader and darkens as it turns edge-on
            shade.alpha = (TURNING_SHADE * progress * progress * 255).toInt()
        } else {
            // A fast scroll can carry the curled page straight past the shown position
            curl?.stop(page)
            page.rotationY = 0f
            page.scaleX = 1f
            page.scaleY = 1f
            page.translationZ = 0f
            page.clipToOutline = false
            shade.alpha = (BENEATH_SHADE * progress * 255).toInt()
        }
    }
}

internal fun View.resetBookTurn() {
    alpha = 1f
    translationX = 0f
    rotationY = 0f
    scaleX = 1f
    scaleY = 1f
    translationZ = 0f
    clipToOutline = false
    background = automaticBackground()
    foreground = null
}

/** The background picked from the page's colours, which a turn must not replace. */
private fun View.automaticBackground() = (this as? ReaderPageImageView)?.pageBackground

/** Leaves the page flat and out of sight while [PageCurlView] draws it. */
internal fun View.hideForCurl() {
    alpha = 0f
    rotationY = 0f
    scaleX = 1f
    scaleY = 1f
    translationZ = 0f
    clipToOutline = false
}

private fun View.shade(): PaperShade {
    return foreground as? PaperShade ?: PaperShade(this).also { foreground = it }
}

/** Shades only the page's image, so the background around it stays as it is rather than turning grey. */
private class PaperShade(private val page: View) : Drawable() {
    private val paint = Paint().apply { color = Color.BLACK }

    override fun draw(canvas: Canvas) {
        val paper = page.paperBounds()
        if (paper != null) canvas.drawRect(paper, paint) else canvas.drawRect(bounds, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun getAlpha() = paint.alpha

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Where the paper is within the page: its image, which the background around isn't part of. */
internal fun View.paperBounds(): RectF? = (this as? ReaderPageImageView)?.imageBounds()

private object RoundedPageOutline : ViewOutlineProvider() {
    override fun getOutline(view: View, outline: Outline) {
        val radius = CORNER_RADIUS_DP * view.resources.displayMetrics.density
        outline.setRoundRect(0, 0, view.width, view.height, radius)
    }
}

private const val MAX_ROTATION = 90f
private const val CAMERA_DISTANCE_FACTOR = 20f

// The page rises off the one beneath halfway through the turn, as paper does
private const val MAX_LIFT_SCALE = 0.03f
private const val MAX_LIFT_ELEVATION_DP = 16f
private const val CORNER_RADIUS_DP = 14f

// Fractions of black over a page: the turning page faces away from the light, the one beneath sits in its shadow
private const val TURNING_SHADE = 0.5f
private const val BENEATH_SHADE = 0.3f
