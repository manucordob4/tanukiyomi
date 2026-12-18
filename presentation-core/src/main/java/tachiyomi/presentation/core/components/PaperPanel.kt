package tachiyomi.presentation.core.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

/**
 * Tanukiyomi-specific file
 * The colours of a [PaperPanel]: an ink sheet on light themes and a warm dark sheet on dark ones, so the panel
 * reads as the same paper under every app theme.
 */
@Immutable
data class PaperColors(
    val container: Color,
    val content: Color,
    val accent: Color,
) {
    /** The filled button on the panel takes the content colour, and its label the container's. */
    val button: Color get() = content
    val onButton: Color get() = container
}

private val Cream = Color(0xFFF2EEE3)
private val Ink = Color(0xFF16130F)

private val PaperAccent = Color(0xFF9DD67D)

// On a light theme cream has no contrast against the background, so the sheet turns to ink
private val PaperOnLight = PaperColors(container = Ink, content = Cream, accent = PaperAccent)

val LocalPaperColors = staticCompositionLocalOf { PaperOnLight }

@Composable
fun paperColors(): PaperColors {
    val colorScheme = MaterialTheme.colorScheme
    val isLightTheme = colorScheme.background.luminance() > 0.5f
    if (isLightTheme) return PaperOnLight
    // A cream sheet glares against a dark screen, so on dark themes the paper is a warm tint of the theme's surface
    val warmSurface = Cream.copy(alpha = 0.12f).compositeOver(colorScheme.surfaceContainerHighest)
    return PaperColors(container = warmSurface, content = Cream, accent = PaperAccent)
}

/** The corners of Tanukiyomi's cards and panels, between the theme's medium and large shapes. */
val CardShape = RoundedCornerShape(24.dp)

/**
 * The one highlighted block of a screen: a sheet of paper with a halftone corner, holding the screen's main
 * figure or action. Use at most one per screen.
 */
@Composable
fun PaperPanel(
    modifier: Modifier = Modifier,
    shape: Shape = CardShape,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = paperColors()
    CompositionLocalProvider(
        LocalPaperColors provides colors,
        LocalContentColor provides colors.content,
    ) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(colors.container)
                .drawBehind { drawHalftone(colors.content) }
                .padding(contentPadding),
            content = content,
        )
    }
}

/** Dots that shrink away from the top end corner, like a printed halftone screen. */
private fun DrawScope.drawHalftone(color: Color) {
    val step = 9.dp.toPx()
    val maxRadius = 1.6.dp.toPx()
    val reach = minOf(size.width * 0.6f, 260.dp.toPx())
    val columns = (reach / step).toInt()
    val rows = (minOf(size.height, reach) / step).toInt()
    for (column in 0..columns) {
        for (row in 0..rows) {
            val distance = (column + row) * step
            val strength = 1f - distance / reach
            if (strength <= 0f) continue
            drawCircle(
                color = color.copy(alpha = 0.38f),
                radius = maxRadius * strength,
                center = Offset(size.width - column * step - step / 2, row * step + step / 2),
            )
        }
    }
}

/** The heavy, tight style of Tanukiyomi's screen titles and big figures. */
fun TextStyle.heavy(): TextStyle = copy(
    fontWeight = FontWeight.Black,
    letterSpacing = (-0.03).em,
    lineHeight = 1.em,
)
