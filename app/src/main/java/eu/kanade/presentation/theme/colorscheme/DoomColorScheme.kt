// Adapted from https://github.com/komikku-app/komikku
// Copyright Tran M. Cuong, Apache-2.0

package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Tanukiyomi-specific file
 * Colors for Doom theme
 * Original color scheme by LuftVerbot
 */
internal object DoomColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = Color(0xFFFF0000),
        onPrimary = Color(0xFFFAFAFA),
        primaryContainer = Color(0xFFFF0000),
        onPrimaryContainer = Color(0xFFFAFAFA),
        secondary = Color(0xFFFF0000),
        onSecondary = Color(0xFFFAFAFA),
        secondaryContainer = Color(0xFFFF0000),
        onSecondaryContainer = Color(0xFFFAFAFA),
        tertiary = Color(0xFFBFBFBF),
        onTertiary = Color(0xFF8B0000),
        tertiaryContainer = Color(0xFFBFBFBF),
        onTertiaryContainer = Color(0xFF8B0000),
        background = Color(0xFF1B1B1B),
        onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF1B1B1B),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF303030),
        onSurfaceVariant = Color(0xFFD8FFFFFF),
        surfaceTint = Color(0xFFFF0000),
        inverseSurface = Color(0xFFFAFAFA),
        inverseOnSurface = Color(0xFF313131),
        outline = Color(0xFFFF0000),
        inversePrimary = Color(0xFF6D0D0B),
        outlineVariant = Color(0xFF4D4D4D),
        surfaceDim = Color(0xFF1B1B1B),
        surfaceBright = Color(0xFF3B3B3B),
        surfaceContainerLowest = Color(0xFF1A1A1A),
        surfaceContainerLow = Color(0xFF222222),
        surfaceContainer = Color(0xFF292929),
        surfaceContainerHigh = Color(0xFF303030),
        surfaceContainerHighest = Color(0xFF363636),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFFFF0000),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFF0000),
        onPrimaryContainer = Color(0xFFFFFFFF),
        inversePrimary = Color(0xFFFFA19A),
        secondary = Color(0xFFFF0000),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFF0000),
        onSecondaryContainer = Color(0xFFFFFFFF),
        tertiary = Color(0xFFBFBFBF),
        onTertiary = Color(0xFF8B0000),
        tertiaryContainer = Color(0xFFBFBFBF),
        onTertiaryContainer = Color(0xFF8B0000),
        background = Color(0xFF212121),
        onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF212121),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF4D4D4D),
        onSurfaceVariant = Color(0xFFD8FFFFFF),
        surfaceTint = Color(0xFFFF0000),
        inverseSurface = Color(0xFF424242),
        inverseOnSurface = Color(0xFFFAFAFA),
        outline = Color(0xFFFF0000),
        outlineVariant = Color(0xFF525252),
        surfaceDim = Color(0xFF212121),
        surfaceBright = Color(0xFF404040),
        surfaceContainerLowest = Color(0xFF202020),
        surfaceContainerLow = Color(0xFF282828),
        surfaceContainer = Color(0xFF2E2E2E),
        surfaceContainerHigh = Color(0xFF353535),
        surfaceContainerHighest = Color(0xFF3C3C3C),
    )
}
