// Adapted from https://github.com/komikku-app/komikku
// Copyright Tran M. Cuong, Apache-2.0

package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Tanukiyomi-specific file
 * Colors for Matrix theme
 * Original color scheme by LuftVerbot
 */
internal object MatrixColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = Color(0xFF00FF00),
        onPrimary = Color(0xFF000000),
        primaryContainer = Color(0xFF00FF00),
        onPrimaryContainer = Color(0xFF000000),
        secondary = Color(0xFF00FF00),
        onSecondary = Color(0xFF000000),
        secondaryContainer = Color(0xFF00FF00),
        onSecondaryContainer = Color(0xFF000000),
        tertiary = Color(0xFFFFFFFF),
        onTertiary = Color(0xFF007700),
        tertiaryContainer = Color(0xFFFFFFFF),
        onTertiaryContainer = Color(0xFF007700),
        background = Color(0xFF111111),
        onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF111111),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF212121),
        onSurfaceVariant = Color(0xFFD8FFFFFF),
        surfaceTint = Color(0xFF00FF00),
        inverseSurface = Color(0xFFFAFAFA),
        inverseOnSurface = Color(0xFF313131),
        outline = Color(0xFF00FF00),
        inversePrimary = Color(0xFF007700),
        outlineVariant = Color(0xFF454545),
        surfaceDim = Color(0xFF111111),
        surfaceBright = Color(0xFF323232),
        surfaceContainerLowest = Color(0xFF101010),
        surfaceContainerLow = Color(0xFF181818),
        surfaceContainer = Color(0xFF1F1F1F),
        surfaceContainerHigh = Color(0xFF262626),
        surfaceContainerHighest = Color(0xFF2E2E2E),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFF00FF00),
        onPrimary = Color(0xFF000000),
        primaryContainer = Color(0xFF00FF00),
        onPrimaryContainer = Color(0xFF000000),
        secondary = Color(0xFF00FF00),
        onSecondary = Color(0xFF000000),
        secondaryContainer = Color(0xFF00FF00),
        onSecondaryContainer = Color(0xFF000000),
        tertiary = Color(0xFF000000),
        onTertiary = Color(0xFF00FF00),
        tertiaryContainer = Color(0xFF000000),
        onTertiaryContainer = Color(0xFF00FF00),
        background = Color(0xFF000000),
        onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF000000),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF111111),
        onSurfaceVariant = Color(0xFFD8FFFFFF),
        surfaceTint = Color(0xFF00FF00),
        inverseSurface = Color(0xFF424242),
        inverseOnSurface = Color(0xFFFAFAFA),
        outline = Color(0xFF00FF00),
        inversePrimary = Color(0xFF00FF00),
        outlineVariant = Color(0xFF383838),
        surfaceDim = Color(0xFF000000),
        surfaceBright = Color(0xFF242424),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF080808),
        surfaceContainer = Color(0xFF0F0F0F),
        surfaceContainerHigh = Color(0xFF171717),
        surfaceContainerHighest = Color(0xFF1F1F1F),
    )
}
