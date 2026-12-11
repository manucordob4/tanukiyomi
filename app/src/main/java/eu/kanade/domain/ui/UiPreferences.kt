package eu.kanade.domain.ui

import android.text.format.DateFormat
import com.materialkolor.PaletteStyle
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.ui.model.AppIcon
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.BrowseNavLongPress
import eu.kanade.domain.ui.model.NavTab
import eu.kanade.domain.ui.model.RecentsNavLongPress
import eu.kanade.domain.ui.model.TabletUiMode
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.domain.ui.model.TimeFormat
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.core.common.util.system.logcat
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

@Inject
@SingleIn(AppScope::class)
class UiPreferences(
    preferenceStore: PreferenceStore,
) {

    val themeMode: Preference<ThemeMode> = preferenceStore.getEnum("pref_theme_mode_key", ThemeMode.SYSTEM)

    val appTheme: Preference<AppTheme> = preferenceStore.getEnum(
        "pref_app_theme",
        // TNK -->
        // The Tanukiyomi palette is the brand, so it isn't swapped for the wallpaper's colours
        AppTheme.DEFAULT,
        // TNK <--
    )

    val themeDarkAmoled: Preference<Boolean> = preferenceStore.getBoolean("pref_theme_dark_amoled_key", false)

    // TNK -->
    val colorTheme: Preference<Int> = preferenceStore.getInt("pref_color_theme", 0xFFDF0090.toInt())

    val customThemeStyle: Preference<PaletteStyle> = preferenceStore.getEnum("pref_custom_theme_style_key", PaletteStyle.Fidelity)

    val themeCoverBased: Preference<Boolean> = preferenceStore.getBoolean("pref_theme_cover_based_key", true)

    val themeCoverBasedStyle: Preference<PaletteStyle> = preferenceStore.getEnum("pref_theme_cover_based_style_key", PaletteStyle.Vibrant)

    val usePanoramaCoverMangaInfo: Preference<Boolean> = preferenceStore.getBoolean("use_panorama_cover_manga_info", false)

    val topAlignCover: Preference<Boolean> = preferenceStore.getBoolean("top_align_cover", true)

    val readButtonAtStart: Preference<Boolean> = preferenceStore.getBoolean("read_button_at_start", false)

    /** On by default, as the tablet layout always opened it expanded. */
    val expandMangaDescription: Preference<Boolean> = preferenceStore.getBoolean("expand_manga_description", true)

    val coverSoftwareRendering: Preference<Boolean> = preferenceStore.getBoolean("cover_software_rendering", false)
    // TNK <--

    val relativeTime: Preference<Boolean> = preferenceStore.getBoolean("relative_time_v2", true)

    val dateFormat: Preference<String> = preferenceStore.getString("app_date_format", "")

    val timeFormat: Preference<TimeFormat> = preferenceStore.getEnum("app_time_format", TimeFormat.FOLLOW_LANGUAGE)

    val tabletUiMode: Preference<TabletUiMode> = preferenceStore.getEnum("tablet_ui_mode", TabletUiMode.AUTOMATIC)

    val imagesInDescription: Preference<Boolean> = preferenceStore.getBoolean("pref_render_images_description", true)

    // SY -->

    val expandFilters: Preference<Boolean> = preferenceStore.getBoolean("eh_expand_filters", false)

    val hideFeedTab: Preference<Boolean> = preferenceStore.getBoolean("hide_latest_tab", false)

    val feedTabInFront: Preference<Boolean> = preferenceStore.getBoolean("latest_tab_position", false)

    val recommendsInOverflow: Preference<Boolean> = preferenceStore.getBoolean("recommends_in_overflow", false)

    val mergeInOverflow: Preference<Boolean> = preferenceStore.getBoolean("merge_in_overflow", true)

    val previewsRowCount: Preference<Int> = preferenceStore.getInt("pref_previews_row_count", 4)

    val useNewSourceNavigation: Preference<Boolean> = preferenceStore.getBoolean("use_new_source_navigation", true)

    val bottomBarLabels: Preference<Boolean> = preferenceStore.getBoolean("pref_show_bottom_bar_labels", true)

    val showNavUpdates: Preference<Boolean> = preferenceStore.getBoolean("pref_show_updates_button", true)

    val showNavHistory: Preference<Boolean> = preferenceStore.getBoolean("pref_show_history_button", true)

    // TNK -->

    /** From Komikku: off, suggestions load only when asked for, sparing the source those searches. */
    val expandRelatedMangas: Preference<Boolean> = preferenceStore.getBoolean("expand_related_mangas", true)

    val browseNavLongPress: Preference<BrowseNavLongPress> =
        preferenceStore.getEnum("pref_browse_nav_long_press", BrowseNavLongPress.EXTENSIONS)

    val recentsNavLongPress: Preference<RecentsNavLongPress> =
        preferenceStore.getEnum("pref_recents_nav_long_press", RecentsNavLongPress.DOWNLOAD_QUEUE)

    /** Without labels, leaves the title off the selected button too, so every button is just its icon. */
    val navIconsOnly: Preference<Boolean> = preferenceStore.getBoolean("pref_nav_icons_only", false)

    val tapSounds: Preference<Boolean> = preferenceStore.getBoolean("pref_tap_sounds", false)

    /** Mirrors the enabled launcher alias; app state, as a restore doesn't switch the alias. */
    val appIcon: Preference<AppIcon> = preferenceStore.getEnum(Preference.appStateKey("app_icon"), AppIcon.DEFAULT)

    val showNavLibrary: Preference<Boolean> = preferenceStore.getBoolean("pref_show_library_button", true)

    val showNavBrowse: Preference<Boolean> = preferenceStore.getBoolean("pref_show_browse_button", true)

    val showNavFiles: Preference<Boolean> = preferenceStore.getBoolean("pref_show_files_button", true)

    val showNavToday: Preference<Boolean> = preferenceStore.getBoolean("pref_show_today_button", true)

    val navTabOrder: Preference<List<NavTab>> = preferenceStore.getObjectFromString(
        "pref_nav_tab_order",
        NavTab.entries,
        NavTab::serializeOrder,
        NavTab::deserializeOrder,
    )

    fun showNavTab(tab: NavTab): Preference<Boolean> = when (tab) {
        NavTab.TODAY -> showNavToday
        NavTab.LIBRARY -> showNavLibrary
        NavTab.UPDATES -> showNavUpdates
        NavTab.BROWSE -> showNavBrowse
        NavTab.FILES -> showNavFiles
    }
    // TNK <--

    // SY <--

    companion object {
        fun dateFormat(format: String, locale: Locale): DateTimeFormatter = when (format) {
            "" -> DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)
            else -> DateTimeFormatter.ofPattern(format, locale)
        }

        fun timeFormat(timeFormat: TimeFormat, locale: Locale, is24HourSystem: Boolean): DateTimeFormatter {
            val use24Hours = when (timeFormat) {
                TimeFormat.FOLLOW_LANGUAGE -> {
                    return DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
                }

                TimeFormat.FOLLOW_SYSTEM -> is24HourSystem
                TimeFormat.HOURS_24 -> true
                TimeFormat.HOURS_12 -> false
            }

            val skeleton = if (use24Hours) "Hm" else "hm"
            val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
            return try {
                DateTimeFormatter.ofPattern(pattern, locale)
            } catch (e: IllegalArgumentException) {
                val fallbackPattern = if (use24Hours) "HH:mm" else "h:mm a"
                logcat(LogPriority.ERROR, e) {
                    "Failed to apply best pattern ('$pattern'), falling back to '$fallbackPattern'"
                }
                DateTimeFormatter.ofPattern(fallbackPattern, locale)
            }
        }

        fun dateTimeFormat(
            dateFormat: String,
            timeFormat: TimeFormat,
            locale: Locale,
            is24HourSystem: Boolean,
        ): DateTimeFormatter {
            return DateTimeFormatterBuilder()
                .append(dateFormat(dateFormat, locale))
                .appendLiteral(' ')
                .append(timeFormat(timeFormat, locale, is24HourSystem))
                .toFormatter(locale)
        }
    }
}
