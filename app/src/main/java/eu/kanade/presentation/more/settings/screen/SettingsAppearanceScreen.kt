package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import com.materialkolor.PaletteStyle
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppIcon
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.BrowseNavLongPress
import eu.kanade.domain.ui.model.RecentsNavLongPress
import eu.kanade.domain.ui.model.TabletUiMode
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.domain.ui.model.TimeFormat
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.appearance.CustomThemeColorRoute
import eu.kanade.presentation.more.settings.widget.AppThemeModePreferenceWidget
import eu.kanade.presentation.more.settings.widget.AppThemePreferenceWidget
import eu.kanade.presentation.more.settings.widget.NavTabsPreferenceWidget
import eu.kanade.presentation.util.rememberIs24HourSystem
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import mihon.core.navigation.AppLanguageRoute
import mihon.core.navigation.LocalNavigator
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@Serializable
data object SettingsAppearanceScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_appearance

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val uiPreferences = remember { context.appGraph.uiPreferences }

        return listOf(
            getThemeGroup(uiPreferences = uiPreferences),
            // TNK -->
            getEntryGroup(uiPreferences = uiPreferences),
            // TNK <--
            getDisplayGroup(uiPreferences = uiPreferences),
            // SY -->
            getNavbarGroup(uiPreferences = uiPreferences),
            getForkGroup(uiPreferences = uiPreferences),
            // SY <--
        )
    }

    @Composable
    private fun getThemeGroup(
        uiPreferences: UiPreferences,
    ): Preference.PreferenceGroup {
        // TNK -->
        val navigator = LocalNavigator.current
        // TNK <--

        val themeModePref = uiPreferences.themeMode
        val themeMode by themeModePref.collectAsState()

        val appThemePref = uiPreferences.appTheme
        val appTheme by appThemePref.collectAsState()

        val amoledPref = uiPreferences.themeDarkAmoled
        val amoled by amoledPref.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_theme),
            preferenceItems = listOf(
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(MR.strings.pref_app_theme),
                ) {
                    Column {
                        AppThemeModePreferenceWidget(
                            value = themeMode,
                            onItemClick = { themeModePref.set(it) },
                        )

                        AppThemePreferenceWidget(
                            value = appTheme,
                            amoled = amoled,
                            onItemClick = { appThemePref.set(it) },
                        )
                    }
                },
                // TNK -->
                Preference.PreferenceItem.TextPreference(
                    tanukiyomi = true,
                    title = stringResource(TNKMR.strings.pref_custom_color),
                    subtitle = stringResource(TNKMR.strings.custom_color_description),
                    visible = appTheme == AppTheme.CUSTOM,
                    onClick = { navigator.push(CustomThemeColorRoute) },
                ),
                Preference.PreferenceItem.ListPreference(
                    tanukiyomi = true,
                    preference = uiPreferences.customThemeStyle,
                    entries = PaletteStyle.entries.associateWith { stringResource(it.titleRes()) },
                    title = stringResource(TNKMR.strings.pref_custom_theme_style),
                    visible = appTheme == AppTheme.CUSTOM,
                ),
                // TNK <--
                Preference.PreferenceItem.SwitchPreference(
                    preference = amoledPref,
                    title = stringResource(MR.strings.pref_dark_theme_pure_black),
                    visible = themeMode != ThemeMode.LIGHT,
                ),
            ),
        )
    }

    // TNK -->
    @Composable
    private fun getEntryGroup(
        uiPreferences: UiPreferences,
    ): Preference.PreferenceGroup {
        val themeCoverBased by uiPreferences.themeCoverBased.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(TNKMR.strings.pref_category_entry),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = uiPreferences.themeCoverBased,
                    title = stringResource(TNKMR.strings.pref_theme_cover_based),
                ),
                Preference.PreferenceItem.ListPreference(
                    tanukiyomi = true,
                    preference = uiPreferences.themeCoverBasedStyle,
                    entries = PaletteStyle.entries.associateWith { stringResource(it.titleRes()) },
                    title = stringResource(TNKMR.strings.pref_theme_cover_based_style),
                    visible = themeCoverBased,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = uiPreferences.usePanoramaCoverMangaInfo,
                    title = stringResource(TNKMR.strings.pref_panorama_cover),
                    subtitle = stringResource(TNKMR.strings.pref_panorama_cover_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = uiPreferences.topAlignCover,
                    title = stringResource(TNKMR.strings.pref_top_align_cover),
                    subtitle = stringResource(TNKMR.strings.pref_top_align_cover_summary),
                ),
            ),
        )
    }
    // TNK <--

    @Composable
    private fun getDisplayGroup(
        uiPreferences: UiPreferences,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.current
        val locale = LocalLocale.current
        val is24HourSystem = rememberIs24HourSystem()

        val now = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).toJavaLocalDateTime() }

        val dateFormat by uiPreferences.dateFormat.collectAsState()
        val formattedDateNow = remember(dateFormat) {
            UiPreferences.dateFormat(dateFormat, locale.platformLocale).format(now)
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_display),
            preferenceItems = listOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.pref_app_language),
                    onClick = { navigator.push(AppLanguageRoute) },
                ),
                // TNK -->
                Preference.PreferenceItem.ListPreference(
                    tanukiyomi = true,
                    preference = uiPreferences.appIcon,
                    entries = AppIcon.entries.associateWith { stringResource(it.titleRes) },
                    title = stringResource(TNKMR.strings.pref_app_icon),
                    subtitle = "%s\n" + stringResource(TNKMR.strings.pref_app_icon_summary),
                ),
                // TNK <--
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.tabletUiMode,
                    entries = TabletUiMode.entries
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.pref_tablet_ui_mode),
                    onValueChanged = {
                        context.toast(MR.strings.requires_app_restart)
                        true
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.dateFormat,
                    entries = DateFormats
                        .associateWith {
                            val formattedDate = UiPreferences.dateFormat(it, locale.platformLocale).format(now)
                            "${it.ifEmpty { stringResource(MR.strings.label_default) }} ($formattedDate)"
                        },
                    title = stringResource(MR.strings.pref_date_format),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.timeFormat,
                    entries = TimeFormat.entries
                        .associateWith {
                            val formattedTime = UiPreferences.timeFormat(
                                it,
                                locale.platformLocale,
                                is24HourSystem,
                            ).format(now)
                            "${stringResource(it.titleRes)} ($formattedTime)"
                        },
                    title = stringResource(MR.strings.pref_time_format),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.relativeTime,
                    title = stringResource(MR.strings.pref_relative_format),
                    subtitle = stringResource(
                        MR.strings.pref_relative_format_summary,
                        stringResource(MR.strings.relative_time_today),
                        formattedDateNow,
                    ),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.imagesInDescription,
                    title = stringResource(MR.strings.pref_display_images_description),
                ),
                // TNK -->
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = uiPreferences.expandMangaDescription,
                    title = stringResource(TNKMR.strings.pref_expand_manga_description),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = uiPreferences.coverSoftwareRendering,
                    title = stringResource(TNKMR.strings.pref_cover_software_rendering),
                    subtitle = stringResource(TNKMR.strings.pref_cover_software_rendering_summary),
                ),
                // TNK <--
            ),
        )
    }

    // SY -->
    @Composable
    fun getForkGroup(uiPreferences: UiPreferences): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            stringResource(SYMR.strings.pref_category_fork),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.expandFilters,
                    title = stringResource(SYMR.strings.toggle_expand_search_filters),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.recommendsInOverflow,
                    title = stringResource(SYMR.strings.put_recommends_in_overflow),
                    subtitle = stringResource(SYMR.strings.put_recommends_in_overflow_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.mergeInOverflow,
                    title = stringResource(SYMR.strings.put_merge_in_overflow),
                    subtitle = stringResource(SYMR.strings.put_merge_in_overflow_summary),
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = uiPreferences.previewsRowCount,
                    title = stringResource(SYMR.strings.pref_previews_row_count),
                    valueText = {
                        if (it > 0) {
                            pluralStringResource(SYMR.plurals.row_count, it, it)
                        } else {
                            stringResource(MR.strings.disabled)
                        }
                    },
                    valueRange = 0..10,
                ),
                // TNK -->
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = uiPreferences.tapSounds,
                    title = stringResource(TNKMR.strings.pref_tap_sounds),
                    subtitle = stringResource(TNKMR.strings.pref_tap_sounds_summary),
                ),
                // TNK <--
            ),
        )
    }

    // TNK -->
    // Beside the tab list, as the goal shows on the Today tab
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
    fun getNavbarGroup(uiPreferences: UiPreferences): Preference.PreferenceGroup {
        // TNK -->
        val showBottomBarLabels by uiPreferences.bottomBarLabels.collectAsState()
        // TNK <--
        return Preference.PreferenceGroup(
            stringResource(SYMR.strings.pref_category_navbar),
            preferenceItems = listOf(
                // TNK -->
                Preference.PreferenceItem.CustomPreference(
                    tanukiyomi = true,
                    title = stringResource(TNKMR.strings.pref_nav_tabs),
                    content = { NavTabsPreferenceWidget(uiPreferences) },
                ),
                getDailyReadingGoalPreference(),
                // TNK <--
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.bottomBarLabels,
                    title = stringResource(SYMR.strings.pref_show_bottom_bar_labels),
                ),
                // TNK -->
                Preference.PreferenceItem.SwitchPreference(
                    tanukiyomi = true,
                    preference = uiPreferences.navIconsOnly,
                    title = stringResource(TNKMR.strings.pref_nav_icons_only),
                    subtitle = stringResource(TNKMR.strings.pref_nav_icons_only_summary),
                    visible = !showBottomBarLabels,
                ),
                // TNK <--
                // TNK -->
                Preference.PreferenceItem.ListPreference(
                    tanukiyomi = true,
                    preference = uiPreferences.browseNavLongPress,
                    entries = BrowseNavLongPress.entries
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(TNKMR.strings.pref_browse_nav_long_press),
                ),
                Preference.PreferenceItem.ListPreference(
                    tanukiyomi = true,
                    preference = uiPreferences.recentsNavLongPress,
                    entries = RecentsNavLongPress.entries
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(TNKMR.strings.pref_recents_nav_long_press),
                ),
                // TNK <--
            ),
        )
    }
    // SY <--
}

private val DateFormats = listOf(
    "", // Default
    "MM/dd/yy",
    "dd/MM/yy",
    "yyyy-MM-dd",
    "dd MMM yyyy",
    "MMM dd, yyyy",
)

// TNK -->
private fun PaletteStyle.titleRes(): StringResource = when (this) {
    PaletteStyle.TonalSpot -> TNKMR.strings.custom_theme_style_tonalspot
    PaletteStyle.Neutral -> TNKMR.strings.custom_theme_style_neutral
    PaletteStyle.Vibrant -> TNKMR.strings.custom_theme_style_vibrant
    PaletteStyle.Expressive -> TNKMR.strings.custom_theme_style_expressive
    PaletteStyle.Rainbow -> TNKMR.strings.custom_theme_style_rainbow
    PaletteStyle.FruitSalad -> TNKMR.strings.custom_theme_style_fruitsalad
    PaletteStyle.Monochrome -> MR.strings.theme_monochrome
    PaletteStyle.Fidelity -> TNKMR.strings.custom_theme_style_fidelity
    PaletteStyle.Content -> TNKMR.strings.custom_theme_style_content
}
// TNK <--
