package eu.kanade.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import eu.kanade.tachiyomi.R

/**
 * Tanukiyomi-specific file
 * Google Sans Flex, a variable font, so each weight is drawn from its weight axis rather than a separate file.
 */
private val googleSansFlex = FontFamily(
    listOf(300, 400, 500, 600, 700, 800).map { weight ->
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
        )
    } +
        // Black is the weight of screen titles and big figures only, drawn fully rounded to echo the tanuki's badge
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.Black,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(FontWeight.Black.weight),
                FontVariation.Setting("ROND", 100f),
            ),
        ),
)

val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = googleSansFlex),
        displayMedium = displayMedium.copy(fontFamily = googleSansFlex),
        displaySmall = displaySmall.copy(fontFamily = googleSansFlex),
        headlineLarge = headlineLarge.copy(fontFamily = googleSansFlex),
        headlineMedium = headlineMedium.copy(fontFamily = googleSansFlex),
        headlineSmall = headlineSmall.copy(fontFamily = googleSansFlex),
        titleLarge = titleLarge.copy(fontFamily = googleSansFlex),
        titleMedium = titleMedium.copy(fontFamily = googleSansFlex),
        titleSmall = titleSmall.copy(fontFamily = googleSansFlex),
        bodyLarge = bodyLarge.copy(fontFamily = googleSansFlex),
        bodyMedium = bodyMedium.copy(fontFamily = googleSansFlex),
        bodySmall = bodySmall.copy(fontFamily = googleSansFlex),
        labelLarge = labelLarge.copy(fontFamily = googleSansFlex),
        labelMedium = labelMedium.copy(fontFamily = googleSansFlex),
        labelSmall = labelSmall.copy(fontFamily = googleSansFlex),
    )
}
