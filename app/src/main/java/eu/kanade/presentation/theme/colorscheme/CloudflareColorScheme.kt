// Adapted from https://github.com/komikku-app/komikku
// Copyright Tran M. Cuong, Apache-2.0

package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Tanukiyomi-specific file
 * Colors for Cloudflare theme
 * Original color scheme by LuftVerbot
 */
internal object CloudflareColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = Color(0xFFF38020),
        onPrimary = Color(0xFF1B1B22),
        primaryContainer = Color(0xFFF38020),
        onPrimaryContainer = Color(0xFF1B1B22),
        inversePrimary = Color(0xFF9A4A00),
        secondary = Color(0xFFF38020),
        onSecondary = Color(0xFF1B1B22),
        secondaryContainer = Color(0xFFF38020),
        onSecondaryContainer = Color(0xFF1B1B22),
        tertiary = Color(0xFF1B1B22),
        onTertiary = Color(0xFFF38020),
        tertiaryContainer = Color(0xFF1B1B22),
        onTertiaryContainer = Color(0xFFF38020),
        background = Color(0xFF1B1B22),
        onBackground = Color(0xFFEFF2F5),
        surface = Color(0xFF1B1B22),
        onSurface = Color(0xFFEFF2F5),
        surfaceVariant = Color(0xFF3F3F46),
        onSurfaceVariant = Color(0xFFD8FFFFFF),
        surfaceTint = Color(0xFFF38020),
        inverseSurface = Color(0xFFF3EFF4),
        inverseOnSurface = Color(0xFF313033),
        outline = Color(0xFFF38020),
        outlineVariant = Color(0xFF4D4D53),
        surfaceDim = Color(0xFF1B1B22),
        surfaceBright = Color(0xFF3B3B41),
        surfaceContainerLowest = Color(0xFF1A1A21),
        surfaceContainerLow = Color(0xFF222229),
        surfaceContainer = Color(0xFF29292F),
        surfaceContainerHigh = Color(0xFF303036),
        surfaceContainerHighest = Color(0xFF36363D),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFFF38020),
        onPrimary = Color(0xFF1B1B22),
        primaryContainer = Color(0xFFF38020),
        onPrimaryContainer = Color(0xFF1B1B22),
        inversePrimary = Color(0xFFFFB68A),
        secondary = Color(0xFFF38020),
        onSecondary = Color(0xFF1B1B22),
        secondaryContainer = Color(0xFFF38020),
        onSecondaryContainer = Color(0xFF1B1B22),
        tertiary = Color(0xFFEFF2F5),
        onTertiary = Color(0xFF9A4A00),
        tertiaryContainer = Color(0xFFEFF2F5),
        onTertiaryContainer = Color(0xFF9A4A00),
        background = Color(0xFFEFF2F5),
        onBackground = Color(0xFF1B1B22),
        surface = Color(0xFFEFF2F5),
        onSurface = Color(0xFF1B1B22),
        surfaceVariant = Color(0xFFDADDE2),
        onSurfaceVariant = Color(0xFFD849454E),
        surfaceTint = Color(0xFFF38020),
        inverseSurface = Color(0xFF313033),
        inverseOnSurface = Color(0xFFF3EFF4),
        outline = Color(0xFFF38020),
        outlineVariant = Color(0xFFBFC2C4),
        surfaceDim = Color(0xFFD2D5D8),
        surfaceBright = Color(0xFFEFF2F5),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFEAEDF0),
        surfaceContainer = Color(0xFFE5E8EB),
        surfaceContainerHigh = Color(0xFFE1E3E6),
        surfaceContainerHighest = Color(0xFFDCDFE1),
    )
}
