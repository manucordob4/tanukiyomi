// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, AntsyLich, kana-shii, Apache-2.0

package eu.kanade.presentation.more.settings.screen.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AppBar
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.math.roundToInt

/**
 * Tanukiyomi-specific file
 */
@Serializable
data object CustomThemeColorRoute : NavKey

@Composable
fun CustomThemeColorScreen() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val colorThemePref = remember { context.appGraph.uiPreferences.colorTheme }
    val currentColor = Color(colorThemePref.collectAsState().value)

    val initialHsv = remember { colorToHsv(currentColor) }
    var hue by rememberSaveable { mutableIntStateOf(initialHsv[0].roundToInt()) }
    var saturation by rememberSaveable { mutableIntStateOf((initialHsv[1] * 100).roundToInt()) }
    var brightness by rememberSaveable { mutableIntStateOf((initialHsv[2] * 100).roundToInt()) }
    val selectedColor = Color.hsv(hue.toFloat(), saturation / 100f, brightness / 100f)

    fun select(color: Color) {
        val hsv = colorToHsv(color)
        hue = hsv[0].roundToInt()
        saturation = (hsv[1] * 100).roundToInt()
        brightness = (hsv[2] * 100).roundToInt()
    }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(TNKMR.strings.pref_custom_color),
                navigateUp = navigator::pop,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(MaterialTheme.padding.medium),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
            ) {
                ColorSample(currentColor)
                Icon(
                    imageVector = MaterialSymbols.AutoMirroredRounded.ArrowForward,
                    contentDescription = null,
                )
                ColorSample(selectedColor)
            }

            SliderItem(
                value = hue,
                valueRange = 0..360,
                steps = 0,
                label = stringResource(TNKMR.strings.custom_color_hue),
                onChange = { hue = it },
            )
            SliderItem(
                value = saturation,
                valueRange = 0..100,
                steps = 0,
                label = stringResource(TNKMR.strings.custom_color_saturation),
                onChange = { saturation = it },
            )
            SliderItem(
                value = brightness,
                valueRange = 0..100,
                steps = 0,
                label = stringResource(TNKMR.strings.custom_color_brightness),
                onChange = { brightness = it },
            )

            Button(
                onClick = { colorThemePref.set(selectedColor.toArgb()) },
                enabled = selectedColor.toArgb() != currentColor.toArgb(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = MaterialTheme.padding.medium),
            ) {
                Text(text = stringResource(TNKMR.strings.action_confirm_color))
            }

            colorPalettes.forEach { (title, colors) ->
                Text(
                    text = stringResource(title),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = MaterialTheme.padding.medium),
                )
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = MaterialTheme.padding.small),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                ) {
                    colors.forEach { color ->
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(color = color, shape = MaterialTheme.shapes.small)
                                .clickable(
                                    onClickLabel = color.hexString(),
                                    role = Role.Button,
                                    onClick = { select(color) },
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSample(color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = color.hexString(),
            style = MaterialTheme.typography.labelMedium,
        )
        Box(
            modifier = Modifier
                .padding(top = MaterialTheme.padding.extraSmall)
                .size(64.dp)
                .background(color = color, shape = MaterialTheme.shapes.small),
        )
    }
}

private fun colorToHsv(color: Color): FloatArray {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv
}

private fun Color.hexString(): String = "#%06X".format(toArgb() and 0xFFFFFF)

private val colorPalettes: List<Pair<StringResource, List<Color>>> = listOf(
    TNKMR.strings.custom_theme_palette_sunset to listOf(
        Color(0xFF3E9CBF),
        Color(0xFFA7ECF2),
        Color(0xFFF2C43D),
        Color(0xFFF17C37),
        Color(0xFFF26D50),
    ),
    TNKMR.strings.custom_theme_palette_outrun to listOf(
        Color(0xFFFFFC40),
        Color(0xFFFABA61),
        Color(0xFFFF8172),
        Color(0xFFFF2FA9),
        Color(0xFF3A579A),
    ),
    TNKMR.strings.custom_theme_palette_raspberry to listOf(
        Color(0xFF730517),
        Color(0xFFF44560),
        Color(0xFF44D1DF),
        Color(0xFF32A4A7),
        Color(0xFF1E7069),
    ),
    TNKMR.strings.custom_theme_palette_cathode to listOf(
        Color(0xFFA8216B),
        Color(0xFFF1184C),
        Color(0xFFF36943),
        Color(0xFFF7DC66),
        Color(0xFF2E9599),
    ),
    TNKMR.strings.custom_theme_palette_bubblegum to listOf(
        Color(0xFFF8CD82),
        Color(0xFFF65B74),
        Color(0xFFF72078),
        Color(0xFF23B0BD),
        Color(0xFF0DF7DB),
    ),
    TNKMR.strings.custom_theme_palette_springfield to listOf(
        Color(0xFF89D1DC),
        Color(0xFFF89CFA),
        Color(0xFFC386F1),
        Color(0xFFF0D689),
        Color(0xFFAFF28B),
    ),
    TNKMR.strings.custom_theme_palette_spectral to listOf(
        Color(0xFF471337),
        Color(0xFFB13254),
        Color(0xFFFF5349),
        Color(0xFFFF7249),
        Color(0xFFFF9248),
    ),
    TNKMR.strings.custom_theme_palette_night_at_the_beach to listOf(
        Color(0xFF262335),
        Color(0xFF503C52),
        Color(0xFF9F6C66),
        Color(0xFFD4896A),
        Color(0xFFFFBB6C),
    ),
    TNKMR.strings.custom_theme_palette_casual to listOf(
        Color(0xFF4F6A8F),
        Color(0xFF88A2BC),
        Color(0xFFF0DBB0),
        Color(0xFFEFB680),
        Color(0xFFD99477),
    ),
    TNKMR.strings.custom_theme_palette_patagonia to listOf(
        Color(0xFF202E32),
        Color(0xFF85937A),
        Color(0xFF586C5C),
        Color(0xFFA9AF90),
        Color(0xFFDFDCB9),
    ),
    TNKMR.strings.custom_theme_palette_lcd to listOf(
        Color(0xFF0F370E),
        Color(0xFF30622F),
        Color(0xFF8BAD0D),
        Color(0xFF9BBC0E),
    ),
    TNKMR.strings.custom_theme_palette_pop to listOf(
        Color(0xFF00FF3F),
        Color(0xFF35B5FF),
        Color(0xFFFF479C),
        Color(0xFFFFFB38),
    ),
    TNKMR.strings.custom_theme_palette_pico to listOf(
        Color(0xFF1D2B53),
        Color(0xFF7E2453),
        Color(0xFF008751),
        Color(0xFFAB5236),
        Color(0xFF5F574E),
        Color(0xFFC2C3C7),
        Color(0xFFFF004D),
        Color(0xFFFFA300),
        Color(0xFFFFEC27),
        Color(0xFF00E536),
        Color(0xFF29AEFF),
        Color(0xFF83769C),
        Color(0xFFFF77A8),
        Color(0xFFFFCDAA),
    ),
)
