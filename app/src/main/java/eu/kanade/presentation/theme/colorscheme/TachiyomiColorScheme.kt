package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Colors for Default theme: the Tanukiyomi palette, moss green and tanuki brown on warm neutrals
 *
 * Key colors:
 * Primary #386A20 (moss green)
 * Secondary #7A4B2A (tanuki brown, the launcher head), with a muted sand container: a peach one clashed with the
 * green
 * Tertiary #7C5800 (amber)
 * Neutral #91938A
 */
internal object TachiyomiColorScheme : BaseColorScheme() {

    // TNK -->
    override val darkScheme = darkColorScheme(
        primary = Color(0xFF9DD67D),
        onPrimary = Color(0xFF0C3900),
        primaryContainer = Color(0xFF205107),
        onPrimaryContainer = Color(0xFFB8F397),
        inversePrimary = Color(0xFF386A20),
        secondary = Color(0xFFF0BB93), // Unread badge
        onSecondary = Color(0xFF4A2810), // Unread badge text
        secondaryContainer = Color(0xFF4C4231), // Navigation bar selector pill & progress indicator (remaining)
        onSecondaryContainer = Color(0xFFF1E1C6), // Navigation bar selector icon
        tertiary = Color(0xFFF4BE48), // Downloaded badge
        onTertiary = Color(0xFF412D00), // Downloaded badge text
        tertiaryContainer = Color(0xFF5E4200),
        onTertiaryContainer = Color(0xFFFFDEA6),
        background = Color(0xFF1A1C18),
        onBackground = Color(0xFFE2E3DC),
        surface = Color(0xFF1A1C18),
        onSurface = Color(0xFFE2E3DC),
        surfaceVariant = Color(0xFF1E201B), // Navigation bar background (ThemePrefWidget)
        onSurfaceVariant = Color(0xFFC3C8BB),
        surfaceTint = Color(0xFF9DD67D),
        inverseSurface = Color(0xFFE2E3DC),
        inverseOnSurface = Color(0xFF2F312D),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF8D9286),
        outlineVariant = Color(0xFF43483F),
        surfaceContainerLowest = Color(0xFF0F110D),
        surfaceContainerLow = Color(0xFF1A1C18),
        surfaceContainer = Color(0xFF1E201B), // Navigation bar background
        surfaceContainerHigh = Color(0xFF282B25),
        surfaceContainerHighest = Color(0xFF33362F),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFF386A20),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFB8F397),
        onPrimaryContainer = Color(0xFF042100),
        inversePrimary = Color(0xFF9DD67D),
        secondary = Color(0xFF7A4B2A), // Unread badge
        onSecondary = Color(0xFFFFFFFF), // Unread badge text
        secondaryContainer = Color(0xFFE8DAC0), // Navigation bar selector pill & progress indicator (remaining)
        onSecondaryContainer = Color(0xFF261A06), // Navigation bar selector icon
        tertiary = Color(0xFF7C5800), // Downloaded badge
        onTertiary = Color(0xFFFFFFFF), // Downloaded badge text
        tertiaryContainer = Color(0xFFFFDEA6),
        onTertiaryContainer = Color(0xFF271900),
        background = Color(0xFFFCFCF4),
        onBackground = Color(0xFF1A1C18),
        surface = Color(0xFFFCFCF4),
        onSurface = Color(0xFF1A1C18),
        surfaceVariant = Color(0xFFF0EEE2), // Navigation bar background (ThemePrefWidget)
        onSurfaceVariant = Color(0xFF43483F),
        surfaceTint = Color(0xFF386A20),
        inverseSurface = Color(0xFF2F312D),
        inverseOnSurface = Color(0xFFF1F1EA),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF73796E),
        outlineVariant = Color(0xFFC3C8BB),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF6F4EA),
        surfaceContainer = Color(0xFFF0EEE2), // Navigation bar background
        surfaceContainerHigh = Color(0xFFEAE8DC),
        surfaceContainerHighest = Color(0xFFE4E2D6),
    )
    // TNK <--
}
