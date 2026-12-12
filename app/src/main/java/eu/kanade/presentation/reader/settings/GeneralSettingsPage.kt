package eu.kanade.presentation.reader.settings

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsViewModel
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.util.system.hasDisplayCutout
import tachiyomi.core.common.util.system.AutomaticBackgroundStyle
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.CollapsibleBox
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

private val themes = listOf(
    MR.strings.black_background to 1,
    MR.strings.gray_background to 2,
    MR.strings.white_background to 0,
    MR.strings.automatic_background to 3,
)

private val flashColors = listOf(
    MR.strings.pref_flash_style_black to ReaderPreferences.FlashColor.BLACK,
    MR.strings.pref_flash_style_white to ReaderPreferences.FlashColor.WHITE,
    MR.strings.pref_flash_style_white_black to ReaderPreferences.FlashColor.WHITE_BLACK,
)

// TNK -->
private val backgroundStyles = listOf(
    TNKMR.strings.background_style_solid to AutomaticBackgroundStyle.SOLID,
    TNKMR.strings.background_style_extended_edges to AutomaticBackgroundStyle.EXTENDED_EDGES,
    TNKMR.strings.background_style_ambient to AutomaticBackgroundStyle.AMBIENT,
)
// TNK <--

@Composable
internal fun ColumnScope.GeneralPage(viewModel: ReaderSettingsViewModel) {
    val readerTheme by viewModel.preferences.readerTheme.collectAsState()

    val flashPageState by viewModel.preferences.flashOnPageChange.collectAsState()

    val flashMillisPref = viewModel.preferences.flashDurationMillis
    val flashMillis by flashMillisPref.collectAsState()

    val flashIntervalPref = viewModel.preferences.flashPageInterval
    val flashInterval by flashIntervalPref.collectAsState()

    val flashColorPref = viewModel.preferences.flashColor
    val flashColor by flashColorPref.collectAsState()

    // TNK -->
    ChoiceItem(
        labelRes = MR.strings.pref_reader_theme,
        options = themes.map { (labelRes, _) -> labelRes },
        selectedIndex = themes.indexOfFirst { (_, value) -> value == readerTheme },
        onSelect = { viewModel.preferences.readerTheme.set(themes[it].second) },
    )
    if (readerTheme == ReaderPreferences.ReaderTheme.AUTOMATIC.value) {
        val backgroundStyle by viewModel.preferences.automaticBackgroundStyle.collectAsState()
        ChoiceItem(
            labelRes = TNKMR.strings.pref_automatic_background_style,
            options = backgroundStyles.map { (labelRes, _) -> labelRes },
            selectedIndex = backgroundStyles.indexOfFirst { (_, style) -> style == backgroundStyle },
            onSelect = { viewModel.preferences.automaticBackgroundStyle.set(backgroundStyles[it].second) },
        )
        CheckboxItem(
            label = stringResource(TNKMR.strings.pref_dim_paper_at_night),
            pref = viewModel.preferences.dimPaperAtNight,
        )
    }
    // TNK <--

    CheckboxItem(
        label = stringResource(MR.strings.pref_show_page_number),
        pref = viewModel.preferences.showPageNumber,
    )

    // TNK -->
    CheckboxItem(
        label = stringResource(TNKMR.strings.pref_reader_show_clock),
        pref = viewModel.preferences.showClock,
    )
    // TNK <--

    CheckboxItem(
        label = stringResource(MR.strings.pref_fullscreen),
        pref = viewModel.preferences.fullscreen,
    )

    val isFullscreen by viewModel.preferences.fullscreen.collectAsState()
    if (LocalActivity.current?.hasDisplayCutout() == true && isFullscreen) {
        CheckboxItem(
            label = stringResource(MR.strings.pref_cutout_short),
            pref = viewModel.preferences.drawUnderCutout,
        )
    }

    CheckboxItem(
        label = stringResource(MR.strings.pref_keep_screen_on),
        pref = viewModel.preferences.keepScreenOn,
    )

    // TNK -->
    CollapsibleBox(heading = stringResource(MR.strings.pref_behavior)) {
        Column {
            // TNK <--
            CheckboxItem(
                label = stringResource(MR.strings.pref_read_with_long_tap),
                pref = viewModel.preferences.readWithLongTap,
            )

            CheckboxItem(
                label = stringResource(MR.strings.pref_always_show_chapter_transition),
                pref = viewModel.preferences.alwaysShowChapterTransition,
            )

            // SY -->
            /*CheckboxItem(
                label = stringResource(MR.strings.pref_page_transitions),
                pref = viewModel.preferences.pageTransitions,
            ) SY <-- */

            // SY -->
            CheckboxItem(
                label = stringResource(SYMR.strings.auto_webtoon_mode),
                pref = viewModel.preferences.useAutoWebtoon,
            )
            // SY <--
            // TNK -->
        }
    }
    // TNK <--

    // TNK -->
    CollapsibleBox(heading = stringResource(TNKMR.strings.pref_category_vertical_navigator)) {
        Column {
            // TNK <--
            val verticalNavigatorModes by viewModel.preferences.verticalNavigator.collectAsState()

            SettingsChipRow(MR.strings.pref_vertical_navigator) {
                ReadingMode.entries.filter { it != ReadingMode.DEFAULT }.forEach { mode ->
                    FilterChip(
                        selected = verticalNavigatorModes.contains(mode),
                        onClick = {
                            val newModes = if (verticalNavigatorModes.contains(mode)) {
                                verticalNavigatorModes - mode
                            } else {
                                verticalNavigatorModes + mode
                            }
                            viewModel.preferences.verticalNavigator.set(newModes)
                        },
                        label = { Text(stringResource(mode.stringRes)) },
                    )
                }
            }

            if (verticalNavigatorModes.isNotEmpty()) {
                val verticalNavigatorHeightPref = viewModel.preferences.verticalNavigatorHeight
                val verticalNavigatorHeight by verticalNavigatorHeightPref.collectAsState()

                CheckboxItem(
                    label = stringResource(MR.strings.pref_webtoon_vertical_navigator_on_left),
                    pref = viewModel.preferences.verticalNavigatorOnLeft,
                )

                SliderItem(
                    label = stringResource(MR.strings.pref_vertical_navigator_height),
                    value = verticalNavigatorHeight,
                    valueRange = 65..100,
                    steps = 6,
                    onChange = { verticalNavigatorHeightPref.set(it) },
                )
            }
            // TNK -->
        }
    }
    // TNK <--

    // TNK -->
    CollapsibleBox(heading = stringResource(TNKMR.strings.pref_category_eink)) {
        Column {
            // TNK <--
            CheckboxItem(
                label = stringResource(MR.strings.pref_flash_page),
                pref = viewModel.preferences.flashOnPageChange,
            )
            if (flashPageState) {
                SliderItem(
                    value = flashMillis / ReaderPreferences.MILLI_CONVERSION,
                    valueRange = 1..15,
                    label = stringResource(MR.strings.pref_flash_duration),
                    valueString = stringResource(MR.strings.pref_flash_duration_summary, flashMillis),
                    onChange = { flashMillisPref.set(it * ReaderPreferences.MILLI_CONVERSION) },
                    pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                SliderItem(
                    value = flashInterval,
                    valueRange = 1..10,
                    label = stringResource(MR.strings.pref_flash_page_interval),
                    valueString = pluralStringResource(MR.plurals.pref_pages, flashInterval, flashInterval),
                    onChange = {
                        flashIntervalPref.set(it)
                    },
                    pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                // TNK -->
                ChoiceItem(
                    labelRes = MR.strings.pref_flash_with,
                    options = flashColors.map { it.first },
                    selectedIndex = flashColors.indexOfFirst { it.second == flashColor },
                    onSelect = { flashColorPref.set(flashColors[it].second) },
                )
                // TNK <--
            }
            // TNK -->
        }
    }
    // TNK <--
}
