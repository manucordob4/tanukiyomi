package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.manga.model.readerOrientation
import eu.kanade.domain.manga.model.readingMode
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsViewModel
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.webgpu.WebGpuViewerSettings
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.CollapsibleBox
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.SettingsButtonGroup
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import java.text.NumberFormat

@Composable
internal fun ColumnScope.ReadingModePage(viewModel: ReaderSettingsViewModel) {
    val isWebGpu by viewModel.isWebGpu.collectAsState()
    if (isWebGpu) {
        WebGpuViewerSettings(viewModel)
        return
    }

    HeadingItem(MR.strings.pref_category_for_this_series)
    val manga by viewModel.mangaFlow.collectAsState()
    val readingMode = remember(manga) { ReadingMode.fromPreference(manga?.readingMode?.toInt()) }
    // TNK -->
    ChoiceItem(
        labelRes = MR.strings.pref_category_reading_mode,
        options = ReadingMode.entries.map { it.stringRes },
        selectedIndex = ReadingMode.entries.indexOf(readingMode),
        onSelect = { viewModel.setReadingMode(ReadingMode.entries[it]) },
    )
    // TNK <--

    val orientation = remember(manga) { ReaderOrientation.fromPreference(manga?.readerOrientation?.toInt()) }
    // TNK -->
    ChoiceItem(
        labelRes = MR.strings.rotation_type,
        options = ReaderOrientation.entries.map { it.stringRes },
        selectedIndex = ReaderOrientation.entries.indexOf(orientation),
        onSelect = { viewModel.setOrientation(ReaderOrientation.entries[it]) },
    )
    // TNK <--

    val resolvedReadingMode by viewModel.readingMode.collectAsState()
    if (resolvedReadingMode.type is ReadingMode.ViewerType.Webtoon) {
        WebtoonViewerSettings(viewModel)
        // SY -->
        WebtoonWithGapsViewerSettings(viewModel)
        // SY <--
    } else {
        PagerViewerSettings(viewModel)
    }
}

@Composable
private fun ColumnScope.PagerViewerSettings(viewModel: ReaderSettingsViewModel) {
    HeadingItem(MR.strings.pager_viewer)

    // SY -->
    val pageLayout by viewModel.preferences.pageLayout.collectAsState()
    // TNK -->
    SettingsButtonGroup(
        labelRes = SYMR.strings.page_layout,
        options = ReaderPreferences.PageLayouts.map { stringResource(it) },
        selectedIndex = pageLayout,
        onSelect = { viewModel.preferences.pageLayout.set(it) },
    )
    // TNK <--
    // SY <--

    CheckboxItem(
        label = stringResource(MR.strings.pref_crop_borders),
        pref = viewModel.preferences.cropBorders,
    )

    // TNK -->
    // Settings people rarely change stay folded, so the sheet opens on the ones used while reading
    CollapsibleBox(heading = stringResource(MR.strings.pref_reader_navigation)) {
        Column {
            // TNK <--
            val navigationModePager by viewModel.preferences.navigationModePager.collectAsState()
            val pagerNavInverted by viewModel.preferences.pagerNavInverted.collectAsState()
            TapZonesItems(
                selected = navigationModePager,
                onSelect = viewModel.preferences.navigationModePager::set,
                invertMode = pagerNavInverted,
                onSelectInvertMode = viewModel.preferences.pagerNavInverted::set, // TNK -->
                smallerTapZone = viewModel.preferences.smallerTapZone,
                // TNK <--
            )

            CheckboxItem(
                label = stringResource(MR.strings.pref_navigate_pan),
                pref = viewModel.preferences.navigateToPan,
            )

            // TNK -->
            val panelNavigation by viewModel.preferences.panelNavigation.collectAsState()
            CheckboxItem(
                label = stringResource(TNKMR.strings.pref_panel_navigation),
                pref = viewModel.preferences.panelNavigation,
            )

            if (panelNavigation) {
                CheckboxItem(
                    label = stringResource(TNKMR.strings.pref_panel_isolation),
                    pref = viewModel.preferences.panelIsolation,
                )
            }
            // TNK <--

            // SY -->
            CheckboxItem(
                label = stringResource(MR.strings.pref_page_transitions),
                pref = viewModel.preferences.pageTransitionsPager,
            )
            // SY <--
            // TNK -->
            val transitionDuration by viewModel.preferences.pageTransitionDuration.collectAsState()
            SliderItem(
                value = transitionDuration,
                valueRange = 0..1000 step 50,
                steps = 19,
                label = stringResource(TNKMR.strings.pref_page_transition_duration),
                valueString = if (transitionDuration == 0) {
                    stringResource(MR.strings.label_default)
                } else {
                    stringResource(MR.strings.pref_flash_duration_summary, transitionDuration)
                },
                onChange = { viewModel.preferences.pageTransitionDuration.set(it) },
                pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            CheckboxItem(
                label = stringResource(TNKMR.strings.pref_book_page_turn),
                pref = viewModel.preferences.bookPageTurn,
            )
            // TNK <--
            // TNK -->
        }
    }

    CollapsibleBox(heading = stringResource(TNKMR.strings.pref_category_zoom)) {
        Column {
            // TNK <--
            val imageScaleType by viewModel.preferences.imageScaleType.collectAsState()
            // TNK -->
            ChoiceItem(
                labelRes = MR.strings.pref_image_scale_type,
                options = ReaderPreferences.ImageScaleType,
                selectedIndex = imageScaleType - 1,
                onSelect = { viewModel.preferences.imageScaleType.set(it + 1) },
            )
            // TNK <--

            val zoomStart by viewModel.preferences.zoomStart.collectAsState()
            // TNK -->
            ChoiceItem(
                labelRes = MR.strings.pref_zoom_start,
                options = ReaderPreferences.ZoomStart,
                selectedIndex = zoomStart - 1,
                onSelect = { viewModel.preferences.zoomStart.set(it + 1) },
            )

            val verticalInset by viewModel.preferences.pagerVerticalInset.collectAsState()
            SliderItem(
                value = verticalInset,
                valueRange = 0..64,
                label = stringResource(TNKMR.strings.pref_pager_vertical_inset),
                valueString = "$verticalInset dp",
                onChange = { viewModel.preferences.pagerVerticalInset.set(it) },
                pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            // TNK <--

            CheckboxItem(
                label = stringResource(MR.strings.pref_landscape_zoom),
                pref = viewModel.preferences.landscapeZoom,
            )

            // TNK -->
            CheckboxItem(
                label = stringResource(TNKMR.strings.pref_paged_disable_zoom_in),
                pref = viewModel.preferences.pagedDisableZoomIn,
            )

            val pagedDisableZoomIn by viewModel.preferences.pagedDisableZoomIn.collectAsState()
            if (!pagedDisableZoomIn) {
                CheckboxItem(
                    label = stringResource(MR.strings.pref_double_tap_zoom),
                    pref = viewModel.preferences.pagedDoubleTapZoomEnabled,
                )
                CheckboxItem(
                    label = stringResource(TNKMR.strings.pref_long_press_zoom),
                    pref = viewModel.preferences.pagedLongPressZoom,
                )
            }
        }
    }

    CollapsibleBox(heading = stringResource(SYMR.strings.double_pages)) {
        Column {
            // TNK <--
            val dualPageSplitPaged by viewModel.preferences.dualPageSplitPaged.collectAsState()
            CheckboxItem(
                label = stringResource(MR.strings.pref_dual_page_split),
                pref = viewModel.preferences.dualPageSplitPaged,
            )

            if (dualPageSplitPaged) {
                CheckboxItem(
                    label = stringResource(MR.strings.pref_dual_page_invert),
                    pref = viewModel.preferences.dualPageInvertPaged,
                )
            }

            val dualPageRotateToFit by viewModel.preferences.dualPageRotateToFit.collectAsState()
            CheckboxItem(
                label = stringResource(MR.strings.pref_page_rotate),
                pref = viewModel.preferences.dualPageRotateToFit,
            )

            if (dualPageRotateToFit) {
                CheckboxItem(
                    label = stringResource(MR.strings.pref_page_rotate_invert),
                    pref = viewModel.preferences.dualPageRotateToFitInvert,
                )
            }

            // SY -->
            CheckboxItem(
                label = stringResource(SYMR.strings.invert_double_pages),
                pref = viewModel.preferences.invertDoublePages,
            )

            // TNK -->
            CheckboxItem(
                label = stringResource(TNKMR.strings.pref_first_page_alone),
                pref = viewModel.preferences.firstPageAlone,
            )
            CheckboxItem(
                label = stringResource(TNKMR.strings.pref_detect_split_spreads),
                pref = viewModel.preferences.detectSplitSpreads,
            )

            val doublePageScaleType by viewModel.preferences.doublePageScaleType.collectAsState()
            ChoiceItem(
                labelRes = MR.strings.pref_image_scale_type,
                // Index 0 follows single pages, and every other index is the scale type's value
                options = listOf(TNKMR.strings.double_page_same_as_single) + ReaderPreferences.ImageScaleType,
                selectedIndex = doublePageScaleType,
                onSelect = { viewModel.preferences.doublePageScaleType.set(it) },
            )

            val doublePageZoomStart by viewModel.preferences.doublePageZoomStart.collectAsState()
            ChoiceItem(
                labelRes = MR.strings.pref_zoom_start,
                options = listOf(TNKMR.strings.double_page_same_as_single) + ReaderPreferences.ZoomStart,
                selectedIndex = doublePageZoomStart,
                onSelect = { viewModel.preferences.doublePageZoomStart.set(it) },
            )
            // TNK <--

            val centerMarginType by viewModel.preferences.centerMarginType.collectAsState()
            // TNK -->
            ChoiceItem(
                labelRes = SYMR.strings.pref_center_margin,
                options = ReaderPreferences.CenterMarginTypes,
                selectedIndex = centerMarginType,
                onSelect = { viewModel.preferences.centerMarginType.set(it) },
            )
        }
    }
    // TNK <--
    // SY <--
}

@Composable
private fun ColumnScope.WebtoonViewerSettings(viewModel: ReaderSettingsViewModel) {
    val numberFormat = remember { NumberFormat.getPercentInstance() }

    HeadingItem(MR.strings.webtoon_viewer)

    // TNK -->
    val webtoonScaleType by viewModel.preferences.webtoonScaleType.collectAsState()
    ChoiceItem(
        labelRes = TNKMR.strings.pref_webtoon_scale_type,
        options = ReaderPreferences.WebtoonScaleType.entries.map { it.titleRes },
        selectedIndex = webtoonScaleType.ordinal,
        onSelect = { viewModel.preferences.webtoonScaleType.set(ReaderPreferences.WebtoonScaleType.entries[it]) },
    )
    // TNK <--

    val webtoonSidePadding by viewModel.preferences.webtoonSidePadding.collectAsState()
    SliderItem(
        value = webtoonSidePadding,
        valueRange = ReaderPreferences.let { it.WEBTOON_PADDING_MIN..it.WEBTOON_PADDING_MAX },
        label = stringResource(MR.strings.pref_webtoon_side_padding),
        valueString = numberFormat.format(webtoonSidePadding / 100f),
        onChange = {
            viewModel.preferences.webtoonSidePadding.set(it)
        },
        pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )

    CheckboxItem(
        label = stringResource(MR.strings.pref_crop_borders),
        pref = viewModel.preferences.cropBordersWebtoon,
    )

    // TNK -->
    CollapsibleBox(heading = stringResource(MR.strings.pref_reader_navigation)) {
        Column {
            // TNK <--
            val navigationModeWebtoon by viewModel.preferences.navigationModeWebtoon.collectAsState()
            val webtoonNavInverted by viewModel.preferences.webtoonNavInverted.collectAsState()
            TapZonesItems(
                selected = navigationModeWebtoon,
                onSelect = viewModel.preferences.navigationModeWebtoon::set,
                invertMode = webtoonNavInverted,
                onSelectInvertMode = viewModel.preferences.webtoonNavInverted::set, // TNK -->
                smallerTapZone = viewModel.preferences.smallerTapZone,
                // TNK <--
            )

            // SY -->
            CheckboxItem(
                label = stringResource(SYMR.strings.pref_smooth_scroll),
                pref = viewModel.preferences.smoothAutoScroll,
            )

            CheckboxItem(
                label = stringResource(MR.strings.pref_page_transitions),
                pref = viewModel.preferences.pageTransitionsWebtoon,
            )
            // SY <--
            // TNK -->
            val transitionDuration by viewModel.preferences.pageTransitionDuration.collectAsState()
            SliderItem(
                value = transitionDuration,
                valueRange = 0..1000 step 50,
                steps = 19,
                label = stringResource(TNKMR.strings.pref_page_transition_duration),
                valueString = if (transitionDuration == 0) {
                    stringResource(MR.strings.label_default)
                } else {
                    stringResource(MR.strings.pref_flash_duration_summary, transitionDuration)
                },
                onChange = { viewModel.preferences.pageTransitionDuration.set(it) },
                pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            val scrollDistance by viewModel.preferences.webtoonScrollDistance.collectAsState()
            SliderItem(
                value = scrollDistance,
                valueRange = 25..100 step 5,
                steps = 14,
                label = stringResource(TNKMR.strings.pref_webtoon_scroll_distance),
                valueString = "$scrollDistance%",
                onChange = { viewModel.preferences.webtoonScrollDistance.set(it) },
                pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            // TNK <--
            // TNK -->
        }
    }

    CollapsibleBox(heading = stringResource(TNKMR.strings.pref_category_zoom)) {
        Column {
            // TNK <--
            CheckboxItem(
                label = stringResource(MR.strings.pref_double_tap_zoom),
                pref = viewModel.preferences.webtoonDoubleTapZoomEnabled,
            )
            CheckboxItem(
                label = stringResource(MR.strings.pref_webtoon_disable_zoom_out),
                pref = viewModel.preferences.webtoonDisableZoomOut,
            )
            // TNK -->
        }
    }

    CollapsibleBox(heading = stringResource(SYMR.strings.double_pages)) {
        Column {
            // TNK <--
            val dualPageSplitWebtoon by viewModel.preferences.dualPageSplitWebtoon.collectAsState()
            CheckboxItem(
                label = stringResource(MR.strings.pref_dual_page_split),
                pref = viewModel.preferences.dualPageSplitWebtoon,
            )

            if (dualPageSplitWebtoon) {
                CheckboxItem(
                    label = stringResource(MR.strings.pref_dual_page_invert),
                    pref = viewModel.preferences.dualPageInvertWebtoon,
                )
            }

            val dualPageRotateToFitWebtoon by viewModel.preferences.dualPageRotateToFitWebtoon.collectAsState()
            CheckboxItem(
                label = stringResource(MR.strings.pref_page_rotate),
                pref = viewModel.preferences.dualPageRotateToFitWebtoon,
            )

            if (dualPageRotateToFitWebtoon) {
                CheckboxItem(
                    label = stringResource(MR.strings.pref_page_rotate_invert),
                    pref = viewModel.preferences.dualPageRotateToFitInvertWebtoon,
                )
            }
            // TNK -->
        }
    }
    // TNK <--
}

// SY -->
@Composable
private fun ColumnScope.WebtoonWithGapsViewerSettings(viewModel: ReaderSettingsViewModel) {
    HeadingItem(MR.strings.vertical_plus_viewer)

    CheckboxItem(
        label = stringResource(MR.strings.pref_crop_borders),
        pref = viewModel.preferences.cropBordersContinuousVertical,
    )
}
// SY <--

@Composable
internal fun TapZonesItems(
    selected: Int,
    onSelect: (Int) -> Unit,
    invertMode: ReaderPreferences.TappingInvertMode,
    onSelectInvertMode: (ReaderPreferences.TappingInvertMode) -> Unit,
    // TNK -->
    smallerTapZone: Preference<Boolean>,
    // TNK <--
) {
    // TNK -->
    ChoiceItem(
        labelRes = MR.strings.pref_viewer_nav,
        options = ReaderPreferences.TapZones,
        selectedIndex = selected,
        onSelect = onSelect,
    )
    // TNK <--

    if (selected != 5) {
        // TNK -->
        ChoiceItem(
            labelRes = MR.strings.pref_read_with_tapping_inverted,
            options = ReaderPreferences.TappingInvertMode.entries.map { it.titleRes },
            selectedIndex = invertMode.ordinal,
            onSelect = { onSelectInvertMode(ReaderPreferences.TappingInvertMode.entries[it]) },
        )

        CheckboxItem(
            label = stringResource(TNKMR.strings.pref_viewer_nav_smaller_tap_zone),
            pref = smallerTapZone,
        )
        // TNK <--
    }
}

// TNK -->

/**
 * A dropdown for a setting with more options than fit in a row of chips.
 */
@Composable
internal fun ChoiceItem(
    labelRes: StringResource,
    options: List<StringResource>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val containerColor = MaterialTheme.colorScheme.surfaceContainerHighest

    // A filled, rounded field like the sheet's chips and cards, rather than SelectItem's outlined text field
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        TextField(
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .padding(
                    horizontal = SettingsItemsPaddings.Horizontal,
                    vertical = SettingsItemsPaddings.Vertical,
                ),
            label = { Text(text = stringResource(labelRes)) },
            value = options.getOrNull(selectedIndex)?.let { stringResource(it) }.orEmpty(),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = MaterialTheme.shapes.large,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = containerColor,
                unfocusedContainerColor = containerColor,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )

        ExposedDropdownMenu(
            modifier = Modifier.exposedDropdownSize(),
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option)) },
                    onClick = {
                        onSelect(index)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}
// TNK <--
