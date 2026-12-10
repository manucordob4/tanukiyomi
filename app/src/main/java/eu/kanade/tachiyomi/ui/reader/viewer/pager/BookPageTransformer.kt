package eu.kanade.tachiyomi.ui.reader.viewer.pager

import android.view.View
import androidx.annotation.ColorInt
import androidx.viewpager.widget.ViewPager
import kotlin.math.abs

/**
 * Tanukiyomi-specific file
 *
 * Turns pages like a book: the page being turned swings over the spine at the screen's edge while the page beneath
 * stays put. The spine is on the left when reading left to right and on the right otherwise.
 *
 * Pages before the shown one have negative positions, so with the spine on the left those are the ones turning; the
 * pager must draw them on top, which `reverseDrawingOrder` does.
 */
class BookPageTransformer(
    private val spineOnLeft: Boolean,
    @ColorInt private val canvasColor: Int,
) : ViewPager.PageTransformer {

    override fun transformPage(page: View, position: Float) {
        val inMotion = position != 0f && abs(position) < 1f
        // Every page stays where the shown one is, the turning one only rotates
        page.translationX = if (inMotion) -position * page.width else 0f
        val isTurning = inMotion && (position < 0f) == spineOnLeft
        page.pivotX = if (spineOnLeft) 0f else page.width.toFloat()
        page.pivotY = page.height / 2f
        // Far enough that the page swinging towards the reader isn't cut off
        page.cameraDistance = page.width * CAMERA_DISTANCE_FACTOR
        page.rotationY = if (isTurning) MAX_ROTATION * position else 0f
        // A transparent page would show the one under it through its margins
        if (inMotion) page.setBackgroundColor(canvasColor) else page.background = null
    }
}

private const val MAX_ROTATION = 90f
private const val CAMERA_DISTANCE_FACTOR = 20f
