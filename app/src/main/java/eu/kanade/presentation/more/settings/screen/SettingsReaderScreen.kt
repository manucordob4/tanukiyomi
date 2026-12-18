package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.reader.settings.ReaderProfileNameDialog
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.ui.reader.setting.ReaderBottomButton
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.isInkEffectSupported
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerConfig
import eu.kanade.tachiyomi.util.system.hasDisplayCutout
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import tachiyomi.core.common.util.system.AutomaticBackgroundStyle
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import java.text.NumberFormat
import kotlin.time.Duration.Companion.minutes

@Serializable
data object SettingsReaderScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_reader

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val readerPref = remember { context.appGraph.readerPreferences }

        return listOf(
            Preference.PreferenceItem.ListPreference(
                preference = readerPref.defaultReadingMode,
                entries = ReadingMode.entries.drop(1)
                    .associate { it.flagValue to stringResource(it.stringRes) },
                title = stringResource(MR.strings.pref_viewer_type),
            ),
            // TNK -->
            Preference.PreferenceItem.ListPreference(
                tanukiyomi = true,
                preference = readerPref.largeScreenReadingMode,
                entries = ReadingMode.entries
                    .associate { mode ->
                        val label = if (mode == ReadingMode.DEFAULT) TNKMR.strings.same_as_default_reading_mode else mode.stringRes
                        mode.flagValue to stringResource(label)
                    },
                title = stringResource(TNKMR.strings.pref_large_screen_reading_mode),
            ),
            // TNK <--
            Preference.PreferenceItem.ListPreference(
                preference = readerPref.doubleTapAnimSpeed,
                entries = mapOf(
                    1 to stringResource(MR.strings.double_tap_anim_speed_0),
                    500 to stringResource(MR.strings.double_tap_anim_speed_normal),
                    250 to stringResource(MR.strings.double_tap_anim_speed_fast),
                ),
                title = stringResource(MR.strings.pref_double_tap_anim_speed),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = readerPref.showReadingMode,
                title = stringResource(MR.strings.pref_show_reading_mode),
                subtitle = stringResource(MR.strings.pref_show_reading_mode_summary),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = readerPref.showNavigationOverlayOnStart,
                title = stringResource(MR.strings.pref_show_navigation_mode),
                subtitle = stringResource(MR.strings.pref_show_navigation_mode_summary),
            ),
            // TNK -->
            Preference.PreferenceItem.SwitchPreference(
                tanukiyomi = true,
                preference = readerPref.smallerTapZone,
                title = stringResource(TNKMR.strings.pref_viewer_nav_smaller_tap_zone),
            ),
            // TNK <--
            /* SY -->
            Preference.PreferenceItem.SwitchPreference(
                preference = readerPref.pageTransitions,
                title = stringResource(MR.strings.pref_page_transitions),
            ),
            SY <-- */
            Preference.PreferenceItem.SwitchPreference(
                preference = readerPref.loadAheadOnlyOverWifi,
                title = stringResource(MR.strings.pref_load_ahead_only_over_wifi),
                subtitle = stringResource(MR.strings.pref_load_ahead_only_over_wifi_summary),
            ),
            // TNK -->
            getProfilesGroup(readerPreferences = readerPref),
            // TNK <--
            getDisplayGroup(readerPreferences = readerPref),
            getEInkGroup(readerPreferences = readerPref),
            getReadingGroup(readerPreferences = readerPref),
            getAutoScrollGroup(readerPreferences = readerPref),
            getPagedGroup(readerPreferences = readerPref),
            getWebtoonGroup(readerPreferences = readerPref),
            // SY -->
            getContinuousVerticalGroup(readerPreferences = readerPref),
            // SY <--
            getNavigationGroup(readerPreferences = readerPref),
            getActionsGroup(readerPreferences = readerPref),
            // SY -->
            getForkSettingsGroup(readerPreferences = readerPref),
            // SY <--
        )
    }

    // TNK -->
    @Composable
    private fun getProfilesGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val profiles by readerPreferences.readerProfiles.collectAsState()
        val assignments by readerPreferences.readerProfileAssignments.collectAsState()
        var showSaveDialog by rememberSaveable { mutableStateOf(false) }
        var editedProfileId by rememberSaveable { mutableStateOf<String?>(null) }

        if (showSaveDialog) {
            ReaderProfileNameDialog(
                title = stringResource(TNKMR.strings.reader_profile_save_current),
                initialName = "",
                onDismissRequest = { showSaveDialog = false },
                onConfirm = { name ->
                    // Outside the reader there's no series to take a reading mode or rotation from
                    val profile = readerPreferences.captureReaderProfile(
                        name = name,
                        readingMode = ReadingMode.DEFAULT.flagValue,
                        orientation = ReaderOrientation.DEFAULT.flagValue,
                    )
                    readerPreferences.saveReaderProfile(profile)
                },
            )
        }
        profiles.find { it.id == editedProfileId }?.let { profile ->
            ReaderProfileNameDialog(
                title = stringResource(TNKMR.strings.reader_profile_rename),
                initialName = profile.name,
                onDismissRequest = { editedProfileId = null },
                onConfirm = { name -> readerPreferences.saveReaderProfile(profile.copy(name = name)) },
                onDelete = { readerPreferences.deleteReaderProfile(profile.id) },
            )
        }

        val profileItems = profiles.map { profile ->
            Preference.PreferenceItem.TextPreference(
                tanukiyomi = true,
                title = profile.name,
                subtitle = stringResource(
                    TNKMR.strings.reader_profile_summary,
                    assignments.count { it.value == profile.id },
                ),
                onClick = { editedProfileId = profile.id },
            )
        }
        return Preference.PreferenceGroup(
            title = stringResource(TNKMR.strings.reader_profile_list_title),
            preferenceItems = listOf(
                Preference.PreferenceItem.TextPreference(
                    tanukiyomi = true,
                    title = stringResource(TNKMR.strings.reader_profile_save_current),
                    subtitle = stringResource(TNKMR.strings.reader_profile_save_current_summary),
                    onClick = { showSaveDialog = true },
                ),
            ) + profileItems,
        )
    }
    // TNK <--

    @Composable
    private fun getDisplayGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val fullscreen by readerPreferences.fullscreen.collectAsState()
        // TNK -->
        val readerTheme by readerPreferences.readerTheme.collectAsState()
        val context = LocalContext.current
        val isWebGpu by remember { context.appGraph.basePreferences.highQualityRenderer }.collectAsState()
        val inkEffect by readerPreferences.inkEffect.collectAsState()
        // The high quality renderer has no ink effect, as in the reader's sheet
        val inkAvailable = isInkEffectSupported && !isWebGpu
        // TNK <--
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_display),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.defaultOrientationType,
                    entries = ReaderOrientation.entries.drop(1)
                        .associate { it.flagValue to stringResource(it.stringRes) },
                    title = stringResource(MR.strings.pref_rotation_type),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.readerTheme,
                    entries = mapOf(
                        1 to stringResource(MR.strings.black_background),
                        2 to stringResource(MR.strings.gray_background),
                        0 to stringResource(MR.strings.white_background),
                        3 to stringResource(MR.strings.automatic_background),
                    ),
                    title = stringResource(MR.strings.pref_reader_theme),
                ),
                // TNK -->
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.automaticBackgroundStyle,
                    entries = mapOf(
                        AutomaticBackgroundStyle.SOLID to stringResource(TNKMR.strings.background_style_solid),
                        AutomaticBackgroundStyle.EXTENDED_EDGES to
                            stringResource(TNKMR.strings.background_style_extended_edges),
                        AutomaticBackgroundStyle.AMBIENT to stringResource(TNKMR.strings.background_style_ambient),
                    ),
                    title = stringResource(TNKMR.strings.pref_automatic_background_style),
                    visible = readerTheme == ReaderPreferences.ReaderTheme.AUTOMATIC.value,
                    tanukiyomi = true,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.dimPaperAtNight,
                    title = stringResource(TNKMR.strings.pref_dim_paper_at_night),
                    visible = readerTheme == ReaderPreferences.ReaderTheme.AUTOMATIC.value,
                    tanukiyomi = true,
                ),
                // TNK <--
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.fullscreen,
                    title = stringResource(MR.strings.pref_fullscreen),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.drawUnderCutout,
                    title = stringResource(MR.strings.pref_cutout_short),
                    visible = LocalView.current.hasDisplayCutout() && fullscreen,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.keepScreenOn,
                    title = stringResource(MR.strings.pref_keep_screen_on),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.showPageNumber,
                    title = stringResource(MR.strings.pref_show_page_number),
                ),
                // TNK -->
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.showClock,
                    title = stringResource(TNKMR.strings.pref_reader_show_clock),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.inkEffect,
                    title = stringResource(TNKMR.strings.pref_ink_effect),
                    visible = inkAvailable,
                ),
                Preference.PreferenceItem.SliderPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.inkBleed,
                    valueRange = 0..100 step 5,
                    title = stringResource(TNKMR.strings.pref_ink_bleed),
                    valueText = { "$it%" },
                    visible = inkAvailable && inkEffect,
                ),
                Preference.PreferenceItem.SliderPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.inkRelief,
                    valueRange = 0..100 step 5,
                    title = stringResource(TNKMR.strings.pref_ink_relief),
                    valueText = { "$it%" },
                    visible = inkAvailable && inkEffect,
                ),
                // TNK <--
            ),
        )
    }

    @Composable
    private fun getEInkGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val flashPageState by readerPreferences.flashOnPageChange.collectAsState()

        val flashColorPref = readerPreferences.flashColor

        return Preference.PreferenceGroup(
            title = "E-Ink",
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.flashOnPageChange,
                    title = stringResource(MR.strings.pref_flash_page),
                    subtitle = stringResource(MR.strings.pref_flash_page_summ),
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = readerPreferences.flashDurationMillis,
                    valueRange = ReaderPreferences.MILLI_CONVERSION.let { it..it * 15 step it },
                    title = stringResource(MR.strings.pref_flash_duration),
                    valueText = { stringResource(MR.strings.pref_flash_duration_summary, it) },
                    visible = flashPageState,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = readerPreferences.flashPageInterval,
                    valueRange = 1..10,
                    title = stringResource(MR.strings.pref_flash_page_interval),
                    valueText = { pluralStringResource(MR.plurals.pref_pages, it, it) },
                    visible = flashPageState,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = flashColorPref,
                    entries = mapOf(
                        ReaderPreferences.FlashColor.BLACK to stringResource(MR.strings.pref_flash_style_black),
                        ReaderPreferences.FlashColor.WHITE to stringResource(MR.strings.pref_flash_style_white),
                        ReaderPreferences.FlashColor.WHITE_BLACK
                            to stringResource(MR.strings.pref_flash_style_white_black),
                    ),
                    title = stringResource(MR.strings.pref_flash_with),
                    visible = flashPageState,
                ),
            ),
        )
    }

    @Composable
    private fun getReadingGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_reading),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.skipRead,
                    title = stringResource(MR.strings.pref_skip_read_chapters),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.skipFiltered,
                    title = stringResource(MR.strings.pref_skip_filtered_chapters),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.skipDupe,
                    title = stringResource(MR.strings.pref_skip_dupe_chapters),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.alwaysShowChapterTransition,
                    title = stringResource(MR.strings.pref_always_show_chapter_transition),
                ),
                // TNK -->
                getDailyReadingGoalPreference(),
                // TNK <--
            ),
        )
    }

    // TNK -->
    @Composable
    private fun getDailyReadingGoalPreference(): Preference.PreferenceItem.ListPreference<Int> {
        val context = LocalContext.current
        val historyPreferences = remember { context.appGraph.historyPreferences }
        val off = stringResource(MR.strings.off)
        return Preference.PreferenceItem.ListPreference(
            tanukiyomi = true,
            preference = historyPreferences.dailyReadingGoal,
            entries = DAILY_READING_GOALS.associateWith { minutes ->
                minutes.minutes.toDurationString(context, fallback = off)
            },
            title = stringResource(TNKMR.strings.streak_pref_daily_goal),
            subtitle = "%s\n" + stringResource(TNKMR.strings.streak_pref_daily_goal_summary),
        )
    }

    private val DAILY_READING_GOALS = listOf(0, 10, 15, 20, 30, 45, 60, 90, 120)
    // TNK <--

    @Composable
    private fun getAutoScrollGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        // SY -->
        val gesturesEnabled by readerPreferences.autoscrollGesturesEnabled.collectAsState()
        // SY <--
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_auto_scroll),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.autoScroll,
                    title = stringResource(MR.strings.pref_auto_scroll_controls),
                    subtitle = stringResource(MR.strings.pref_auto_scroll_controls_summary),
                ),
                // SY -->
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.autoscrollGesturesEnabled,
                    title = stringResource(SYMR.strings.eh_autoscroll_gestures),
                    subtitle = stringResource(SYMR.strings.eh_autoscroll_gestures_help_message),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.autoscrollGestureToastsEnabled,
                    title = stringResource(SYMR.strings.eh_autoscroll_gesture_toasts),
                    subtitle = stringResource(SYMR.strings.eh_autoscroll_gesture_toasts_help_message),
                    visible = gesturesEnabled,
                ),
                // SY <--

            ),
        )
    }

    @Composable
    private fun getPagedGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val navModePref = readerPreferences.navigationModePager
        val imageScaleTypePref = readerPreferences.imageScaleType
        val dualPageSplitPref = readerPreferences.dualPageSplitPaged
        val rotateToFitPref = readerPreferences.dualPageRotateToFit

        val navMode by navModePref.collectAsState()
        val imageScaleType by imageScaleTypePref.collectAsState()
        val dualPageSplit by dualPageSplitPref.collectAsState()
        val rotateToFit by rotateToFitPref.collectAsState()
        // TNK -->
        val pagedDisableZoomIn by readerPreferences.pagedDisableZoomIn.collectAsState()
        val panelNavigation by readerPreferences.panelNavigation.collectAsState()
        // TNK <--

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pager_viewer),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = navModePref,
                    entries = ReaderPreferences.TapZones
                        .mapIndexed { index, it -> index to stringResource(it) }
                        .toMap(),
                    title = stringResource(MR.strings.pref_viewer_nav),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.pagerNavInverted,
                    entries = listOf(
                        ReaderPreferences.TappingInvertMode.NONE,
                        ReaderPreferences.TappingInvertMode.HORIZONTAL,
                        ReaderPreferences.TappingInvertMode.VERTICAL,
                        ReaderPreferences.TappingInvertMode.BOTH,
                    )
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.pref_read_with_tapping_inverted),
                    visible = navMode != 5,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = imageScaleTypePref,
                    entries = ReaderPreferences.ImageScaleType
                        .mapIndexed { index, it -> index + 1 to stringResource(it) }
                        .toMap(),
                    title = stringResource(MR.strings.pref_image_scale_type),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.zoomStart,
                    entries = ReaderPreferences.ZoomStart
                        .mapIndexed { index, it -> index + 1 to stringResource(it) }
                        .toMap(),
                    title = stringResource(MR.strings.pref_zoom_start),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.cropBorders,
                    title = stringResource(MR.strings.pref_crop_borders),
                ),
                // SY -->
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.pageTransitionsPager,
                    title = stringResource(MR.strings.pref_page_transitions),
                ),
                // SY <--
                // TNK -->
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.bookPageTurn,
                    title = stringResource(TNKMR.strings.pref_book_page_turn),
                ),
                // TNK <--
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.landscapeZoom,
                    title = stringResource(MR.strings.pref_landscape_zoom),
                    visible = imageScaleType == 1,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.navigateToPan,
                    title = stringResource(MR.strings.pref_navigate_pan),
                    visible = navMode != 5,
                ),
                // TNK -->
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.panelNavigation,
                    title = stringResource(TNKMR.strings.pref_panel_navigation),
                    subtitle = stringResource(TNKMR.strings.pref_panel_navigation_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.panelIsolation,
                    title = stringResource(TNKMR.strings.pref_panel_isolation),
                    subtitle = stringResource(TNKMR.strings.pref_panel_isolation_summary),
                    visible = panelNavigation,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.pagedDisableZoomIn,
                    title = stringResource(TNKMR.strings.pref_paged_disable_zoom_in),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.pagedDoubleTapZoomEnabled,
                    title = stringResource(MR.strings.pref_double_tap_zoom),
                    visible = !pagedDisableZoomIn,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.pagedLongPressZoom,
                    title = stringResource(TNKMR.strings.pref_long_press_zoom),
                    subtitle = stringResource(TNKMR.strings.pref_long_press_zoom_summary),
                    visible = !pagedDisableZoomIn,
                ),
                // TNK <--
                Preference.PreferenceItem.SwitchPreference(
                    preference = dualPageSplitPref,
                    title = stringResource(MR.strings.pref_dual_page_split),
                    onValueChanged = {
                        rotateToFitPref.set(false)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.dualPageInvertPaged,
                    title = stringResource(MR.strings.pref_dual_page_invert),
                    subtitle = stringResource(MR.strings.pref_dual_page_invert_summary),
                    visible = dualPageSplit,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = rotateToFitPref,
                    title = stringResource(MR.strings.pref_page_rotate),
                    onValueChanged = {
                        dualPageSplitPref.set(false)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.dualPageRotateToFitInvert,
                    title = stringResource(MR.strings.pref_page_rotate_invert),
                    visible = rotateToFit,
                ),
            ),
        )
    }

    @Composable
    private fun getWebtoonGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val numberFormat = remember { NumberFormat.getPercentInstance() }

        val navModePref = readerPreferences.navigationModeWebtoon
        val dualPageSplitPref = readerPreferences.dualPageSplitWebtoon
        val rotateToFitPref = readerPreferences.dualPageRotateToFitWebtoon

        val navMode by navModePref.collectAsState()
        val dualPageSplit by dualPageSplitPref.collectAsState()
        val rotateToFit by rotateToFitPref.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.webtoon_viewer),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = navModePref,
                    entries = ReaderPreferences.TapZones
                        .mapIndexed { index, it -> index to stringResource(it) }
                        .toMap(),
                    title = stringResource(MR.strings.pref_viewer_nav),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.webtoonNavInverted,
                    entries = listOf(
                        ReaderPreferences.TappingInvertMode.NONE,
                        ReaderPreferences.TappingInvertMode.HORIZONTAL,
                        ReaderPreferences.TappingInvertMode.VERTICAL,
                        ReaderPreferences.TappingInvertMode.BOTH,
                    )
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.pref_read_with_tapping_inverted),
                    visible = navMode != 5,
                ),
                // TNK -->
                Preference.PreferenceItem.ListPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.webtoonScaleType,
                    entries = ReaderPreferences.WebtoonScaleType.entries
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(TNKMR.strings.pref_webtoon_scale_type),
                ),
                // TNK <--
                Preference.PreferenceItem.SliderPreference(
                    preference = readerPreferences.webtoonSidePadding,
                    valueRange = ReaderPreferences.let {
                        it.WEBTOON_PADDING_MIN..it.WEBTOON_PADDING_MAX
                    },
                    title = stringResource(MR.strings.pref_webtoon_side_padding),
                    valueText = { numberFormat.format(it / 100f) },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.readerHideThreshold,
                    entries = mapOf(
                        ReaderPreferences.ReaderHideThreshold.HIGHEST to stringResource(MR.strings.pref_highest),
                        ReaderPreferences.ReaderHideThreshold.HIGH to stringResource(MR.strings.pref_high),
                        ReaderPreferences.ReaderHideThreshold.LOW to stringResource(MR.strings.pref_low),
                        ReaderPreferences.ReaderHideThreshold.LOWEST to stringResource(MR.strings.pref_lowest),
                    ),
                    title = stringResource(MR.strings.pref_hide_threshold),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.cropBordersWebtoon,
                    title = stringResource(MR.strings.pref_crop_borders),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = dualPageSplitPref,
                    title = stringResource(MR.strings.pref_dual_page_split),
                    onValueChanged = {
                        rotateToFitPref.set(false)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.dualPageInvertWebtoon,
                    title = stringResource(MR.strings.pref_dual_page_invert),
                    subtitle = stringResource(MR.strings.pref_dual_page_invert_summary),
                    visible = dualPageSplit,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = rotateToFitPref,
                    title = stringResource(MR.strings.pref_page_rotate),
                    onValueChanged = {
                        dualPageSplitPref.set(false)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.dualPageRotateToFitInvertWebtoon,
                    title = stringResource(MR.strings.pref_page_rotate_invert),
                    visible = rotateToFit,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.webtoonDoubleTapZoomEnabled,
                    title = stringResource(MR.strings.pref_double_tap_zoom),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.webtoonDisableZoomOut,
                    title = stringResource(MR.strings.pref_webtoon_disable_zoom_out),
                ),
                // SY -->
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.pageTransitionsWebtoon,
                    title = stringResource(MR.strings.pref_page_transitions),
                ),
                // SY <--
            ),
        )
    }

    // SY -->
    @Composable
    private fun getContinuousVerticalGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.vertical_plus_viewer),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.continuousVerticalTappingByPage,
                    title = stringResource(SYMR.strings.tap_scroll_page),
                    subtitle = stringResource(SYMR.strings.tap_scroll_page_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.cropBordersContinuousVertical,
                    title = stringResource(MR.strings.pref_crop_borders),
                ),
            ),
        )
    }
    // SY <--

    @Composable
    private fun getNavigationGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val readWithVolumeKeysPref = readerPreferences.readWithVolumeKeys
        val readWithVolumeKeys by readWithVolumeKeysPref.collectAsState()

        val verticalNavigator by readerPreferences.verticalNavigator.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_reader_navigation),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readWithVolumeKeysPref,
                    title = stringResource(MR.strings.pref_read_with_volume_keys),
                    subtitle = stringResource(MR.strings.pref_read_with_volume_keys_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.readWithVolumeKeysInverted,
                    title = stringResource(MR.strings.pref_read_with_volume_keys_inverted),
                    visible = readWithVolumeKeys,
                ),
                // TNK -->
                Preference.PreferenceItem.SliderPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.volumeKeysDelay,
                    valueRange = 0..1000 step 50,
                    title = stringResource(TNKMR.strings.pref_volume_keys_delay),
                    valueText = {
                        if (it == 0) {
                            stringResource(MR.strings.off)
                        } else {
                            stringResource(MR.strings.pref_flash_duration_summary, it)
                        }
                    },
                    visible = readWithVolumeKeys,
                ),
                // TNK <--
                Preference.PreferenceItem.MultiSelectListPreference(
                    preference = readerPreferences.verticalNavigator,
                    entries = ReadingMode.entries.filter { it != ReadingMode.DEFAULT }
                        .associate { it to stringResource(it.stringRes) },
                    title = stringResource(MR.strings.pref_vertical_navigator),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.verticalNavigatorOnLeft,
                    title = stringResource(MR.strings.pref_webtoon_vertical_navigator_on_left),
                    visible = verticalNavigator.isNotEmpty(),
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = readerPreferences.verticalNavigatorHeight,
                    valueRange = 65..100,
                    steps = 6,
                    title = stringResource(MR.strings.pref_vertical_navigator_height),
                    visible = verticalNavigator.isNotEmpty(),
                ),
            ),
        )
    }

    @Composable
    private fun getActionsGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_reader_actions),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.readWithLongTap,
                    title = stringResource(MR.strings.pref_read_with_long_tap),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.folderPerManga,
                    title = stringResource(MR.strings.pref_create_folder_per_manga),
                    subtitle = stringResource(MR.strings.pref_create_folder_per_manga_summary),
                ),
                // TNK -->
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.sharpenSavedPages,
                    title = stringResource(TNKMR.strings.pref_sharpen_saved_pages),
                    subtitle = stringResource(TNKMR.strings.pref_sharpen_saved_pages_summary),
                ),
                // TNK <--
            ),
        )
    }

    // SY -->
    @Composable
    private fun getForkSettingsGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val pageLayout by readerPreferences.pageLayout.collectAsState()
        return Preference.PreferenceGroup(
            title = stringResource(SYMR.strings.pref_category_fork),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.preserveReadingPosition,
                    title = stringResource(SYMR.strings.preserve_reading_position),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.useAutoWebtoon,
                    title = stringResource(SYMR.strings.auto_webtoon_mode),
                    subtitle = stringResource(SYMR.strings.auto_webtoon_mode_summary),
                ),
                Preference.PreferenceItem.MultiSelectListPreference(
                    preference = readerPreferences.readerBottomButtons,
                    title = stringResource(SYMR.strings.reader_bottom_buttons),
                    subtitle = stringResource(SYMR.strings.reader_bottom_buttons_summary),
                    entries = ReaderBottomButton.entries
                        .associate { it.value to stringResource(it.stringRes) },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.pageLayout,
                    title = stringResource(SYMR.strings.page_layout),
                    subtitle = stringResource(SYMR.strings.automatic_can_still_switch),
                    entries = ReaderPreferences.PageLayouts
                        .mapIndexed { index, it -> index to stringResource(it) }
                        .toMap(),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.invertDoublePages,
                    title = stringResource(SYMR.strings.invert_double_pages),
                    visible = pageLayout != PagerConfig.PageLayout.SINGLE_PAGE,
                ),
                // TNK -->
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.firstPageAlone,
                    title = stringResource(TNKMR.strings.pref_first_page_alone),
                    subtitle = stringResource(TNKMR.strings.pref_first_page_alone_summary),
                    visible = pageLayout != PagerConfig.PageLayout.SINGLE_PAGE,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = readerPreferences.detectSplitSpreads,
                    title = stringResource(TNKMR.strings.pref_detect_split_spreads),
                    subtitle = stringResource(TNKMR.strings.pref_detect_split_spreads_summary),
                    visible = pageLayout != PagerConfig.PageLayout.SINGLE_PAGE,
                ),
                // TNK <--
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.centerMarginType,
                    title = stringResource(SYMR.strings.center_margin),
                    subtitle = stringResource(SYMR.strings.pref_center_margin_summary),
                    entries = ReaderPreferences.CenterMarginTypes
                        .mapIndexed { index, it -> index + 1 to stringResource(it) }
                        .toMap(),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.archiveReaderMode,
                    title = stringResource(SYMR.strings.pref_archive_reader_mode),
                    subtitle = stringResource(SYMR.strings.pref_archive_reader_mode_summary),
                    entries = ReaderPreferences.archiveModeTypes
                        .mapIndexed { index, it -> index to stringResource(it) }
                        .toMap(),
                ),
            ),
        )
    }
    // SY <--
}
