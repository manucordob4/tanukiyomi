package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR

enum class AppTheme(val titleRes: StringResource?) {
    DEFAULT(MR.strings.label_default),
    MONET(MR.strings.theme_monet),

    // TNK -->
    CUSTOM(TNKMR.strings.theme_custom),
    // TNK <--

    CATPPUCCIN(MR.strings.theme_catppuccin),
    GREEN_APPLE(MR.strings.theme_greenapple),
    LAVENDER(MR.strings.theme_lavender),
    MIDNIGHT_DUSK(MR.strings.theme_midnightdusk),
    NORD(MR.strings.theme_nord),
    STRAWBERRY_DAIQUIRI(MR.strings.theme_strawberrydaiquiri),
    TAKO(MR.strings.theme_tako),
    TEALTURQUOISE(MR.strings.theme_tealturquoise),
    TIDAL_WAVE(MR.strings.theme_tidalwave),
    YINYANG(MR.strings.theme_yinyang),
    YOTSUBA(MR.strings.theme_yotsuba),
    TOKYONIGHT(MR.strings.theme_tokyonight),
    MONOCHROME(MR.strings.theme_monochrome),

    // TNK -->
    CLOUDFLARE(TNKMR.strings.theme_cloudflare),
    COTTONCANDY(TNKMR.strings.theme_cottoncandy),
    DOOM(TNKMR.strings.theme_doom),
    MATRIX(TNKMR.strings.theme_matrix),
    MOCHA(TNKMR.strings.theme_mocha),
    SAPPHIRE(TNKMR.strings.theme_sapphire),
    YOKAI(TNKMR.strings.theme_yokai),
    DOKI(TNKMR.strings.theme_doki),
    // TNK <--

    // Deprecated
    DARK_BLUE(null),
    HOT_PINK(null),
    BLUE(null),

    // SY -->
    PURE_RED(null),
    // SY <--
}
