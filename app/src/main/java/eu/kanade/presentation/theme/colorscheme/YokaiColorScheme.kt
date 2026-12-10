// Adapted from https://github.com/null2264/yokai
// Copyright Jays2Kings, Ahmad Ansori Palembani, Apache-2.0

package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Tanukiyomi-specific file
 * Colors for Yōkai theme, built from Yōkai's default theme
 */
internal object YokaiColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = Color(0xFF78BCFF),
        onPrimary = Color(0xFF071D39),
        primaryContainer = Color(0xFF2C517F),
        onPrimaryContainer = Color(0xFFCCE5FF),
        secondary = Color(0xFF3399FF),
        onSecondary = /* TNK --> */ Color(0xFF2E2E2E) /* TNK <-- */,
        secondaryContainer = Color(0xFF0D2F68),
        onSecondaryContainer = Color(0xFFCCE5FF),
        tertiary = Color(0xFF99CC99),
        onTertiary = Color(0xFF002202),
        tertiaryContainer = Color(0xFF106010),
        onTertiaryContainer = Color(0xFFCCE8CC),
        background = Color(0xFF1C1C1D),
        onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF1C1C1D),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF202125),
        onSurfaceVariant = Color(0xFFC5C6D0),
        outline = Color(0xFF8E9099),
        outlineVariant = Color(0xFF44464E),
        inverseSurface = Color(0xFFE4E2E6),
        inverseOnSurface = Color(0xFF1B1B1E),
        inversePrimary = Color(0xFF2C517F),
        surfaceDim = Color(0xFF1C1C1D),
        surfaceBright = Color(0xFF3A3B40),
        surfaceContainerLowest = Color(0xFF151516),
        surfaceContainerLow = Color(0xFF1C1C1F),
        surfaceContainer = Color(0xFF202125),
        surfaceContainerHigh = Color(0xFF2A2B30),
        surfaceContainerHighest = Color(0xFF35363B),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFF54759E),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD3E4FF),
        onPrimaryContainer = Color(0xFF0D2F68),
        secondary = /* TNK --> */ Color(0xFF266FEB) /* TNK <-- */,
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD8E2FF),
        onSecondaryContainer = Color(0xFF001947),
        tertiary = Color(0xFF106010),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFF99CC99),
        onTertiaryContainer = Color(0xFF002202),
        background = Color(0xFFFAFAFA),
        onBackground = Color(0xFF1B1B1E),
        surface = Color(0xFFFAFAFA),
        onSurface = Color(0xFF1B1B1E),
        surfaceVariant = Color(0xFFE5ECF4),
        onSurfaceVariant = Color(0xFF44464E),
        outline = Color(0xFF757780),
        outlineVariant = Color(0xFFC5C6D0),
        inverseSurface = Color(0xFF303033),
        inverseOnSurface = Color(0xFFF2F0F4),
        inversePrimary = Color(0xFF78BCFF),
        surfaceDim = Color(0xFFDADADA),
        surfaceBright = Color(0xFFFAFAFA),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF0F3F7),
        surfaceContainer = Color(0xFFE5ECF4),
        surfaceContainerHigh = Color(0xFFDDE5EF),
        surfaceContainerHighest = Color(0xFFD6DFEA),
    )
}
