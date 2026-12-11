// Adapted from https://github.com/shreyagarwal72/Spectra
// Copyright Spectra contributors, GPL-3.0-or-later

package eu.kanade.presentation.components

import android.media.AudioManager
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Tanukiyomi-specific file
 *
 * Plays a click for every tap something inside handled, without consuming it. It listens in the last pass, after
 * the children, so it only hears taps one of them took. Dialogs and sheets are separate windows and stay silent.
 */
fun Modifier.tapSounds(audioManager: AudioManager): Modifier = pointerInput(audioManager) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
        var isTap = true
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Final)
            if (event.changes.size > 1) isTap = false
            val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) isTap = false
            if (!change.pressed) {
                val isQuick = change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                // With a volume, unlike without one, it plays even when the system's touch sounds are off
                if (isTap && isQuick && change.isConsumed) audioManager.playSoundEffect(AudioManager.FX_KEY_CLICK, -1f)
                return@awaitEachGesture
            }
        }
    }
}
