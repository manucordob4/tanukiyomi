package mihon.core.navigation

import android.view.MotionEvent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.util.lerp
import androidx.navigation3.ui.NavDisplay

/**
 * Tanukiyomi-specific file
 * The entry screen zooms out of the spot that was tapped to open it, usually its cover, on an expressive spring, and
 * shrinks back into it on return.
 *
 * The zoom starts once the entry has loaded, through [zoomFromTap]: the screen it replaces stays in view meanwhile,
 * since zooming an empty loading screen looks like a delay. The entry screen is opaque, so it hides that screen.
 */
object EntryScreenTransition {

    private var lastTouch = TransformOrigin.Center

    // shortcut: one origin for the whole back stack, so an entry opened from another entry returns to the latest tap
    private var openedFrom = TransformOrigin.Center

    /** Called with every touch the activity gets, so the transition knows where the tap that opened an entry was. */
    fun onTouch(event: MotionEvent, width: Int, height: Int) {
        if (event.actionMasked != MotionEvent.ACTION_DOWN || width == 0 || height == 0) return
        lastTouch = TransformOrigin(event.x / width, event.y / height)
    }

    private val growSpring = spring<Float>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)

    val metadata: Map<String, Any> =
        NavDisplay.transitionSpec {
            openedFrom = lastTouch
            // The screen behind stays until the opaque entry covers it, so there's no blank screen while it loads.
            // The delay outlasts a first, uncached open.
            EnterTransition.None togetherWith
                fadeOut(tween(durationMillis = 150, delayMillis = 2000))
        } + NavDisplay.popTransitionSpec {
            (scaleIn(growSpring, initialScale = 0.94f) + fadeIn(tween(200))) togetherWith
                (scaleOut(growSpring, targetScale = 0.3f, transformOrigin = openedFrom) + fadeOut(tween(220)))
        }

    /**
     * The progress of the zoom, played once per visit. It's kept above the entry screen's layouts, so switching
     * between them on a resize doesn't replay it.
     */
    @Composable
    fun rememberEntryZoom(): Animatable<Float, AnimationVector1D> {
        var played by rememberSaveable { mutableStateOf(false) }
        val progress = remember { Animatable(if (played) 1f else 0f) }
        LaunchedEffect(Unit) {
            if (played) return@LaunchedEffect
            played = true
            // The first frames lay out the whole screen and can take long, so the zoom would end before it's seen
            repeat(2) { withFrameNanos {} }
            progress.animateTo(1f, growSpring)
        }
        return progress
    }

    /** Zooms the loaded entry screen out of the tap that opened it, as far as [progress] has gone. */
    fun Modifier.zoomFromTap(progress: Animatable<Float, AnimationVector1D>): Modifier {
        // The screen behind stays a while and the zoom starts small, so touches must not fall through to it
        return pointerInput(Unit) {}.graphicsLayer {
            val value = progress.value
            transformOrigin = openedFrom
            scaleX = lerp(INITIAL_SCALE, 1f, value)
            scaleY = scaleX
            alpha = (value * 3f).coerceAtMost(1f)
        }
    }

    private const val INITIAL_SCALE = 0.3f
}
