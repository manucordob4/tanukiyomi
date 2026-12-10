// Adapted from https://github.com/komikku-app/komikku
// Copyright Tran M. Cuong, Apache-2.0

package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Tanukiyomi-specific file
 * Colors for Sapphire theme
 * Original color scheme by LuftVerbot
 */
internal object SapphireColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = /* TNK --> */ Color(0xFF1A76C7) /* TNK <-- */,
        onPrimary = Color(0xFFFAFAFA),
        primaryContainer = /* TNK --> */ Color(0xFF1A76C7) /* TNK <-- */,
        onPrimaryContainer = Color(0xFFFAFAFA),
        inversePrimary = Color(0xFF1565C0),
        secondary = /* TNK --> */ Color(0xFF1A76C7) /* TNK <-- */,
        onSecondary = Color(0xFFFAFAFA),
        secondaryContainer = /* TNK --> */ Color(0xFF1A76C7) /* TNK <-- */,
        onSecondaryContainer = Color(0xFFFAFAFA),
        tertiary = Color(0xFF212121),
        onTertiary = Color(0xFF42A5F5),
        tertiaryContainer = Color(0xFF212121),
        onTertiaryContainer = Color(0xFF42A5F5),
        background = Color(0xFF212121),
        onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF212121),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF424242),
        onSurfaceVariant = Color(0xFFD8FFFFFF),
        surfaceTint = /* TNK --> */ Color(0xFF1A76C7) /* TNK <-- */,
        inverseSurface = Color(0xFFFAFAFA),
        inverseOnSurface = Color(0xFF313131),
        outline = Color(0xFF1E88E5),
        outlineVariant = Color(0xFF525252),
        surfaceDim = Color(0xFF212121),
        surfaceBright = Color(0xFF404040),
        surfaceContainerLowest = Color(0xFF202020),
        surfaceContainerLow = Color(0xFF282828),
        surfaceContainer = Color(0xFF2E2E2E),
        surfaceContainerHigh = Color(0xFF353535),
        surfaceContainerHighest = Color(0xFF3C3C3C),
    )

    override val lightScheme = lightColorScheme(
        primary = /* TNK --> */ Color(0xFF1B79CC) /* TNK <-- */,
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = /* TNK --> */ Color(0xFF1B79CC) /* TNK <-- */,
        onPrimaryContainer = Color(0xFFFFFFFF),
        inversePrimary = Color(0xFF90CAF9),
        secondary = /* TNK --> */ Color(0xFF1B79CC) /* TNK <-- */,
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = /* TNK --> */ Color(0xFF1B79CC) /* TNK <-- */,
        onSecondaryContainer = Color(0xFFFFFFFF),
        tertiary = Color(0xFFE1F5FE),
        onTertiary = Color(0xFF1565C0),
        tertiaryContainer = Color(0xFFE1F5FE),
        onTertiaryContainer = Color(0xFF1565C0),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF212121),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF212121),
        surfaceVariant = Color(0xFFB3E5FC),
        onSurfaceVariant = Color(0xFFD849454E),
        surfaceTint = /* TNK --> */ Color(0xFF1B79CC) /* TNK <-- */,
        inverseSurface = Color(0xFF424242),
        inverseOnSurface = Color(0xFFFAFAFA),
        outline = Color(0xFF1E88E5),
        outlineVariant = Color(0xFFCCCCCC),
        surfaceDim = Color(0xFFE0E0E0),
        surfaceBright = Color(0xFFFFFFFF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFAFAFA),
        surfaceContainer = Color(0xFFF5F5F5),
        surfaceContainerHigh = Color(0xFFF0F0F0),
        surfaceContainerHighest = Color(0xFFEBEBEB),
    )
}
