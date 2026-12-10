package tachiyomi.presentation.core.components.material

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tanukiyomi-specific file
 * Room a floating bar takes over the content's bottom edge, so lists can scroll past it and buttons sit above it.
 */
val LocalFloatingBarPadding = compositionLocalOf<Dp> { 0.dp }
