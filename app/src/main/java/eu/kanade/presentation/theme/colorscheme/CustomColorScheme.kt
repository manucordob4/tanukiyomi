// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, AntsyLich, kana-shii, Apache-2.0

package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.ktx.DynamicScheme
import com.materialkolor.toColorScheme

/**
 * Tanukiyomi-specific file
 * Colors generated from the seed color the user picked for the custom theme.
 */
internal class CustomColorScheme(
    seed: Color,
    style: PaletteStyle,
) : BaseColorScheme() {
    override val lightScheme by lazy { generateColorScheme(seed = seed, style = style, dark = false) }
    override val darkScheme by lazy { generateColorScheme(seed = seed, style = style, dark = true) }

    private fun generateColorScheme(seed: Color, style: PaletteStyle, dark: Boolean): ColorScheme {
        return DynamicScheme(
            seedColor = seed,
            isDark = dark,
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
            style = style,
        )
            .toColorScheme(isAmoled = false)
    }
}
