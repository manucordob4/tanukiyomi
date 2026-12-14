package tachiyomi.presentation.core.components.material

import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tanukiyomi-specific file
 * Room a floating bar takes over the content's bottom edge, so lists can scroll past it and buttons sit above it.
 * A [State], so reading it at layout doesn't recompose the content on every frame of the bar's animation.
 */
val LocalFloatingBarPadding = compositionLocalOf<State<Dp>> { NoFloatingBarPadding }

private val NoFloatingBarPadding = mutableStateOf(0.dp)
