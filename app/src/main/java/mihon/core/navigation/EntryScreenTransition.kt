package mihon.core.navigation

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.navigation3.ui.NavDisplay

/**
 * Tanukiyomi-specific file
 * The entry screen grows out of the middle of the screen on an expressive spring while the screen behind it shrinks
 * back a little, and the reverse on return.
 */
private val growSpring = spring<Float>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)

val entryScreenTransition: Map<String, Any> =
    NavDisplay.transitionSpec {
        (scaleIn(growSpring, initialScale = 0.88f) + fadeIn(tween(220))) togetherWith
            (scaleOut(growSpring, targetScale = 0.95f) + fadeOut(tween(260)))
    } + NavDisplay.popTransitionSpec {
        (scaleIn(growSpring, initialScale = 0.95f) + fadeIn(tween(260))) togetherWith
            (scaleOut(growSpring, targetScale = 0.88f) + fadeOut(tween(200)))
    }
