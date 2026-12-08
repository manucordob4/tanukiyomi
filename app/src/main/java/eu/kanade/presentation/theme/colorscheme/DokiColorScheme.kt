// Adapted from https://github.com/null2264/yokai
// Copyright Ahmad Ansori Palembani, Apache-2.0

package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Tanukiyomi-specific file
 * Colors for Doki theme, built from Yōkai's Doki theme, which is dark only
 */
internal object DokiColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = Color(0xFFFDE289),
        onPrimary = Color(0xFF070F2C),
        primaryContainer = Color(0xFF574500),
        onPrimaryContainer = Color(0xFFFDE289),
        secondary = Color(0xFFEABD62),
        onSecondary = Color(0xFF221B00),
        secondaryContainer = Color(0xFF5A4300),
        onSecondaryContainer = Color(0xFFF4CC8A),
        tertiary = Color(0xFF99CC99),
        onTertiary = Color(0xFF002202),
        tertiaryContainer = Color(0xFF106010),
        onTertiaryContainer = Color(0xFFCCE8CC),
        background = Color(0xFF040716),
        onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF040716),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF070F2C),
        onSurfaceVariant = Color(0xFFC5C6D0),
        outline = Color(0xFF8E9099),
        outlineVariant = Color(0xFF2A3352),
        inverseSurface = Color(0xFFE4E2E6),
        inverseOnSurface = Color(0xFF1B1B1E),
        inversePrimary = Color(0xFFEBBA6C),
        surfaceDim = Color(0xFF040716),
        surfaceBright = Color(0xFF1C2550),
        surfaceContainerLowest = Color(0xFF02040E),
        surfaceContainerLow = Color(0xFF060B20),
        surfaceContainer = Color(0xFF070F2C),
        surfaceContainerHigh = Color(0xFF0C1638),
        surfaceContainerHighest = Color(0xFF121D44),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFFFDE289),
        onPrimary = Color(0xFF070F2C),
        primaryContainer = Color(0xFF574500),
        onPrimaryContainer = Color(0xFFFDE289),
        secondary = Color(0xFFEABD62),
        onSecondary = Color(0xFF221B00),
        secondaryContainer = Color(0xFF5A4300),
        onSecondaryContainer = Color(0xFFF4CC8A),
        tertiary = Color(0xFF99CC99),
        onTertiary = Color(0xFF002202),
        tertiaryContainer = Color(0xFF106010),
        onTertiaryContainer = Color(0xFFCCE8CC),
        background = Color(0xFF040716),
        onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF040716),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF070F2C),
        onSurfaceVariant = Color(0xFFC5C6D0),
        outline = Color(0xFF8E9099),
        outlineVariant = Color(0xFF2A3352),
        inverseSurface = Color(0xFFE4E2E6),
        inverseOnSurface = Color(0xFF1B1B1E),
        inversePrimary = Color(0xFFEBBA6C),
        surfaceDim = Color(0xFF040716),
        surfaceBright = Color(0xFF1C2550),
        surfaceContainerLowest = Color(0xFF02040E),
        surfaceContainerLow = Color(0xFF060B20),
        surfaceContainer = Color(0xFF070F2C),
        surfaceContainerHigh = Color(0xFF0C1638),
        surfaceContainerHighest = Color(0xFF121D44),
    )
}
