package eu.kanade.tachiyomi.ui.reader.setting

import android.os.Build
import androidx.compose.ui.graphics.BlendMode
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerConfig
import eu.kanade.tachiyomi.ui.reader.viewer.webgpu.WebGpuShader
import eu.kanade.tachiyomi.ui.reader.viewer.webgpu.WebGpuShaders
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.core.common.preference.getEnumSet
import tachiyomi.core.common.util.system.AutomaticBackgroundStyle
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import java.util.UUID

@Inject
@SingleIn(AppScope::class)
class ReaderPreferences(
    /* TNK --> */
    private val /* TNK <-- */ preferenceStore: PreferenceStore,
) {

    // TNK -->

    // region Reader profiles

    /** Series open in the reader, by [readerProfileKey]. */
    private val profileSeries = MutableStateFlow<String?>(null)

    private val activeProfileState = MutableStateFlow<ReaderProfile?>(null)

    /** The profile of the series open in the reader, null when it has none or the reader is closed. */
    val activeProfile: StateFlow<ReaderProfile?> = activeProfileState.asStateFlow()

    /** Makes the settings a profile can hold, which the reader then reads from the [activeProfile] first. */
    private val profileStore = ReaderProfileStore(preferenceStore, activeProfileState, ::writeActiveProfileValue)

    val readerProfiles: Preference<List<ReaderProfile>> = preferenceStore.getObjectFromString(
        "pref_reader_profiles",
        emptyList(),
        { profilesJson.encodeToString(it) },
        { runCatching { profilesJson.decodeFromString<List<ReaderProfile>>(it) }.getOrDefault(emptyList()) },
    )

    /** Profile id of each series that has one, by [readerProfileKey]. */
    val readerProfileAssignments: Preference<Map<String, String>> = preferenceStore.getObjectFromString(
        "pref_reader_profile_assignments",
        emptyMap(),
        { profilesJson.encodeToString(it) },
        { runCatching { profilesJson.decodeFromString<Map<String, String>>(it) }.getOrDefault(emptyMap()) },
    )

    /** Called when the reader opens the series with [seriesKey]. */
    fun openReaderProfileSeries(seriesKey: String) {
        profileSeries.value = seriesKey
        refreshActiveProfile()
    }

    /** Called when the reader of [seriesKey] closes; a reader opened since keeps its series. */
    fun closeReaderProfileSeries(seriesKey: String) {
        if (profileSeries.compareAndSet(seriesKey, null)) refreshActiveProfile()
    }

    /** A new profile holding the settings the reader uses now. */
    fun captureReaderProfile(name: String, readingMode: Int, orientation: Int) = ReaderProfile(
        id = UUID.randomUUID().toString(),
        name = name,
        readingMode = readingMode,
        orientation = orientation,
        values = profileStore.storedValues(),
    )

    /** Adds [profile], or replaces the one with its id. */
    fun saveReaderProfile(profile: ReaderProfile) {
        val profiles = readerProfiles.get()
        readerProfiles.set(
            if (profiles.any { it.id == profile.id }) {
                profiles.map { if (it.id == profile.id) profile else it }
            } else {
                profiles + profile
            },
        )
        refreshActiveProfile()
    }

    fun deleteReaderProfile(profileId: String) {
        readerProfiles.set(readerProfiles.get().filterNot { it.id == profileId })
        readerProfileAssignments.set(readerProfileAssignments.get().filterValues { it != profileId })
        refreshActiveProfile()
    }

    /** Assigns the profile with [profileId] to [seriesKey], or none for the global settings. */
    fun assignReaderProfile(seriesKey: String, profileId: String?) {
        val assignments = readerProfileAssignments.get()
        readerProfileAssignments.set(if (profileId == null) assignments - seriesKey else assignments + (seriesKey to profileId))
        refreshActiveProfile()
    }

    private fun refreshActiveProfile() {
        activeProfileState.value = profileSeries.value?.let { series ->
            readerProfiles.get().assignedTo(readerProfileAssignments.get(), series)
        }
    }

    private fun writeActiveProfileValue(key: String, value: String?) {
        val profile = activeProfileState.value ?: return
        val values = if (value == null) profile.values - key else profile.values + (key to value)
        saveReaderProfile(profile.copy(values = values))
    }

    // endregion
    // TNK <--

    // region General

    // SY -->
    val pageTransitionsPager: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("pref_enable_transitions_pager_key", true)

    val pageTransitionsWebtoon: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("pref_enable_transitions_webtoon_key", true)
    // SY <--

    val loadAheadOnlyOverWifi: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_reader_load_ahead_only_over_wifi",
        true,
    )

    val flashOnPageChange: Preference<Boolean> = preferenceStore.getBoolean("pref_reader_flash", false)

    val flashDurationMillis: Preference<Int> = preferenceStore.getInt("pref_reader_flash_duration", MILLI_CONVERSION)

    val flashPageInterval: Preference<Int> = preferenceStore.getInt("pref_reader_flash_interval", 1)

    val flashColor: Preference<FlashColor> = preferenceStore.getEnum("pref_reader_flash_mode", FlashColor.BLACK)

    val doubleTapAnimSpeed: Preference<Int> = preferenceStore.getInt("pref_double_tap_anim_speed", 500)

    val showPageNumber: Preference<Boolean> = preferenceStore.getBoolean("pref_show_page_number_key", true)

    // TNK -->
    val showClock: Preference<Boolean> = preferenceStore.getBoolean("pref_reader_show_clock", false)
    // TNK <--

    val verticalNavigator: Preference<Set<ReadingMode>> = preferenceStore.getEnumSet(
        "pref_vertical_navigator",
        emptySet(),
    )

    val verticalNavigatorOnLeft: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_vertical_navigator_on_left",
        false,
    )

    val verticalNavigatorHeight: Preference<Int> = preferenceStore.getInt(
        "pref_vertical_navigator_height",
        65,
    )

    val showReadingMode: Preference<Boolean> = preferenceStore.getBoolean("pref_show_reading_mode", true)

    val fullscreen: Preference<Boolean> = preferenceStore.getBoolean("fullscreen", true)

    val drawUnderCutout: Preference<Boolean> = preferenceStore.getBoolean("cutout_short", true)

    val keepScreenOn: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("pref_keep_screen_on_key", false)

    val defaultReadingMode: Preference<Int> = preferenceStore.getInt(
        "pref_default_reading_mode_key",
        ReadingMode.RIGHT_TO_LEFT.flagValue,
    )

    // TNK -->

    /** Reading mode used instead of [defaultReadingMode] on a tablet-sized screen, [ReadingMode.DEFAULT] for none. */
    val largeScreenReadingMode: Preference<Int> = preferenceStore.getInt(
        "pref_large_screen_reading_mode",
        ReadingMode.DEFAULT.flagValue,
    )

    /** Reading mode of a source's entries that have none of their own, [ReadingMode.DEFAULT] for the global one. */
    fun sourceReadingMode(sourceId: Long): Preference<Int> = preferenceStore.getInt(
        "source_reading_mode_$sourceId",
        ReadingMode.DEFAULT.flagValue,
    )
    // TNK <--

    val defaultOrientationType: Preference<Int> = preferenceStore.getInt(
        "pref_default_orientation_type_key",
        ReaderOrientation.FREE.flagValue,
    )

    val webtoonDoubleTapZoomEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_enable_double_tap_zoom_webtoon",
        true,
    )

    val imageScaleType: Preference<Int> = /* TNK --> */ profileStore /* TNK <-- */.getInt("pref_image_scale_type_key", 1)

    val zoomStart: Preference<Int> = /* TNK --> */ profileStore /* TNK <-- */.getInt("pref_zoom_start_key", 1)

    val readerTheme: Preference<Int> = /* TNK --> */ profileStore /* TNK <-- */.getInt("pref_reader_theme_key", 1)

    val alwaysShowChapterTransition: Preference<Boolean> = preferenceStore.getBoolean(
        "always_show_chapter_transition",
        true,
    )

    val cropBorders: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("crop_borders", false)

    val navigateToPan: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("navigate_pan", true)

    val landscapeZoom: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("landscape_zoom", true)

    // TNK -->
    val panelNavigation: Preference<Boolean> = preferenceStore.getBoolean("panel_navigation", false)

    val panelIsolation: Preference<Boolean> = preferenceStore.getBoolean("panel_isolation", false)
    // TNK <--

    val cropBordersWebtoon: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("crop_borders_webtoon", false)

    val webtoonSidePadding: Preference<Int> = /* TNK --> */ profileStore /* TNK <-- */.getInt("webtoon_side_padding", /* TNK --> */ 0 /* TNK <-- */)

    // TNK -->

    /** Length of the animated page turn in ms; 0 keeps the default. */
    val pageTransitionDuration: Preference<Int> = profileStore.getInt("pref_page_transition_duration", 0)

    /** Turns pages like a book in the horizontal pagers instead of sliding them. */
    val bookPageTurn: Preference<Boolean> = profileStore.getBoolean("pref_book_page_turn", false)

    /** How far a tap scrolls the webtoon reader, as a percentage of the screen height. */
    val webtoonScrollDistance: Preference<Int> = preferenceStore.getInt("pref_webtoon_scroll_distance", 75)
    // TNK <--

    val readerHideThreshold: Preference<ReaderHideThreshold> = preferenceStore.getEnum(
        "reader_hide_threshold",
        ReaderHideThreshold.LOW,
    )

    val folderPerManga: Preference<Boolean> = preferenceStore.getBoolean("create_folder_per_manga", false)

    val skipRead: Preference<Boolean> = preferenceStore.getBoolean("skip_read", false)

    val skipFiltered: Preference<Boolean> = preferenceStore.getBoolean("skip_filtered", true)

    val skipDupe: Preference<Boolean> = preferenceStore.getBoolean("skip_dupe", false)

    val webtoonDisableZoomOut: Preference<Boolean> = preferenceStore.getBoolean("webtoon_disable_zoom_out", false)

    // TNK -->
    val pagedDisableZoomIn: Preference<Boolean> = preferenceStore.getBoolean("paged_disable_zoom_in", false)

    val pagedDoubleTapZoomEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_enable_double_tap_zoom_paged",
        true,
    )

    val pagedLongPressZoom: Preference<Boolean> = preferenceStore.getBoolean("paged_long_press_zoom", false)

    val webtoonScaleType: Preference<WebtoonScaleType> = profileStore.getEnum(
        "pref_webtoon_scale_type_key",
        WebtoonScaleType.FIT,
    )
    // TNK <--

    // endregion

    // region Split two-page spread

    val dualPageSplitPaged: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("pref_dual_page_split", false)

    val dualPageInvertPaged: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("pref_dual_page_invert", false)

    val dualPageSplitWebtoon: Preference<Boolean> = preferenceStore.getBoolean("pref_dual_page_split_webtoon", false)

    val dualPageInvertWebtoon: Preference<Boolean> = preferenceStore.getBoolean("pref_dual_page_invert_webtoon", false)

    val dualPageRotateToFit: Preference<Boolean> = preferenceStore.getBoolean("pref_dual_page_rotate", false)

    val dualPageRotateToFitInvert: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_dual_page_rotate_invert",
        false,
    )

    val dualPageRotateToFitWebtoon: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_dual_page_rotate_webtoon",
        false,
    )

    val dualPageRotateToFitInvertWebtoon: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_dual_page_rotate_invert_webtoon",
        false,
    )

    // endregion

    // region Color filter

    val customBrightness: Preference<Boolean> = preferenceStore.getBoolean("pref_custom_brightness_key", false)

    val customBrightnessValue: Preference<Int> = preferenceStore.getInt("custom_brightness_value", 0)

    val colorFilter: Preference<Boolean> = preferenceStore.getBoolean("pref_color_filter_key", false)

    val colorFilterValue: Preference<Int> = preferenceStore.getInt("color_filter_value", 0)

    val colorFilterMode: Preference<Int> = preferenceStore.getInt("color_filter_mode", 0)

    val grayscale: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("pref_grayscale", false)

    val invertedColors: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("pref_inverted_colors", false)

    // TNK -->
    val inkEffect: Preference<Boolean> = profileStore.getBoolean("pref_ink_effect", false)

    /** How far ink spreads into the paper, from 0 to 100. */
    val inkBleed: Preference<Int> = profileStore.getInt("pref_ink_bleed", 40)

    /** How much ink edges stand out, from 0 to 100. */
    val inkRelief: Preference<Int> = profileStore.getInt("pref_ink_relief", 40)
    // TNK <--

    // endregion

    // region Controls

    val readWithLongTap: Preference<Boolean> = preferenceStore.getBoolean("reader_long_tap", true)

    val readWithVolumeKeys: Preference<Boolean> = preferenceStore.getBoolean("reader_volume_keys", false)

    val readWithVolumeKeysInverted: Preference<Boolean> = preferenceStore.getBoolean(
        "reader_volume_keys_inverted",
        false,
    )

    // TNK -->

    /** Milliseconds a volume key turn must wait after the previous one, 0 to turn at once. */
    val volumeKeysDelay: Preference<Int> = preferenceStore.getInt("reader_volume_keys_delay", 0)
    // TNK <--

    val navigationModePager: Preference<Int> = /* TNK --> */ profileStore /* TNK <-- */.getInt("reader_navigation_mode_pager", 0)

    val navigationModeWebtoon: Preference<Int> = /* TNK --> */ profileStore /* TNK <-- */.getInt("reader_navigation_mode_webtoon", 0)

    val pagerNavInverted: Preference<TappingInvertMode> = /* TNK --> */ profileStore /* TNK <-- */.getEnum(
        "reader_tapping_inverted",
        TappingInvertMode.NONE,
    )

    val webtoonNavInverted: Preference<TappingInvertMode> = /* TNK --> */ profileStore /* TNK <-- */.getEnum(
        "reader_tapping_inverted_webtoon",
        TappingInvertMode.NONE,
    )

    // TNK -->
    val smallerTapZone: Preference<Boolean> = profileStore.getBoolean("reader_navigation_smaller_tap_zone", false)
    // TNK <--

    val showNavigationOverlayNewUser: Preference<Boolean> = preferenceStore.getBoolean(
        "reader_navigation_overlay_new_user",
        true,
    )

    val showNavigationOverlayOnStart: Preference<Boolean> = preferenceStore.getBoolean(
        "reader_navigation_overlay_on_start",
        false,
    )

    val autoScroll: Preference<Boolean> = preferenceStore.getBoolean("pref_reader_auto_scroll", false)

    val autoScrollInterval: Preference<Int> = preferenceStore.getInt("pref_reader_auto_scroll_interval", 8)

    // endregion

    // region WebGpu

    val transitionAnimation: Preference<TransitionAnimation> =
        preferenceStore.getEnum("webgpu_transition_animation", TransitionAnimation.BASIC)

    val transitionAnimationDual: Preference<TransitionAnimation> =
        preferenceStore.getEnum("webgpu_dual_transition_animation", TransitionAnimation.BASIC)

    val cutoutMode: Preference<CutoutMode> = preferenceStore.getEnum("webgpu_cutout_mode", CutoutMode.AVOID)

    val cutoutModeDual: Preference<CutoutMode> = preferenceStore.getEnum("webgpu_dual_cutout_mode", CutoutMode.IGNORE)

    val continuousMinWidth: Preference<Int> = preferenceStore.getInt("webgpu_continuous_minwidth", 100)

    val continuousGap: Preference<Int> = preferenceStore.getInt("webgpu_continuous_gap", 10)

    val fastRenderingOnly: Preference<Boolean> = preferenceStore.getBoolean("webgpu_fast_rendering_only", false)

    val holdUntilFinal: Preference<Boolean> = preferenceStore.getBoolean("webgpu_hold_until_final", false)

    val cropInsteadOfZoom: Preference<Boolean> = preferenceStore.getBoolean("webgpu_crop_instead_of_zoom", false)

    val disableDoubleTapGestures: Preference<Boolean> =
        preferenceStore.getBoolean("webgpu_disable_double_tap_gestures", false)

    /** In run order. */
    val imageFilters: Preference<List<WebGpuShader>> = preferenceStore.getObjectFromString(
        "webgpu_image_filters",
        emptyList(),
        WebGpuShaders::serialize,
        WebGpuShaders::deserialize,
    )

    /** In run order. */
    val tileFilters: Preference<List<WebGpuShader>> = preferenceStore.getObjectFromString(
        "webgpu_tile_filters",
        emptyList(),
        WebGpuShaders::serialize,
        WebGpuShaders::deserialize,
    )

    /** At most one; none for the default. */
    val upscaler: Preference<List<WebGpuShader>> = preferenceStore.getObjectFromString(
        "webgpu_upscaler",
        emptyList(),
        WebGpuShaders::serialize,
        WebGpuShaders::deserialize,
    )

    /** At most one; none for the default. */
    val downscaler: Preference<List<WebGpuShader>> = preferenceStore.getObjectFromString(
        "webgpu_downscaler",
        emptyList(),
        WebGpuShaders::serialize,
        WebGpuShaders::deserialize,
    )

    // endregion

    // SY -->

    val smoothAutoScroll: Preference<Boolean> = preferenceStore.getBoolean("smooth_auto_scroll", true)

    val autoscrollGesturesEnabled: Preference<Boolean> =
        preferenceStore.getBoolean("eh_util_autoscroll_gestures", false)

    val autoscrollGestureToastsEnabled: Preference<Boolean> =
        preferenceStore.getBoolean("eh_util_autoscroll_gesture_toasts", true)

    val preserveReadingPosition: Preference<Boolean> = preferenceStore.getBoolean("eh_preserve_reading_position", false)

    val useAutoWebtoon: Preference<Boolean> = preferenceStore.getBoolean("eh_use_auto_webtoon", true)

    val continuousVerticalTappingByPage: Preference<Boolean> = preferenceStore.getBoolean("continuous_vertical_tapping_by_page", false)

    val cropBordersContinuousVertical: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("crop_borders_continues_vertical", false)

    val readerBottomButtons: Preference<Set<String>> = preferenceStore.getStringSet("reader_bottom_buttons", ReaderBottomButton.BUTTONS_DEFAULTS)

    val pageLayout: Preference<Int> = /* TNK --> */ profileStore /* TNK <-- */.getInt("page_layout", PagerConfig.PageLayout.AUTOMATIC)

    val invertDoublePages: Preference<Boolean> = /* TNK --> */ profileStore /* TNK <-- */.getBoolean("invert_double_pages", false)

    // TNK -->
    val firstPageAlone: Preference<Boolean> = profileStore.getBoolean("first_page_alone", false)

    /** Re-pairs double pages when a spread cut in two would otherwise show split across two screens. */
    val detectSplitSpreads: Preference<Boolean> = profileStore.getBoolean("detect_split_spreads", true)

    /** How two pages shown together and wide pages are scaled, as a [ScaleType] value, or 0 to follow [imageScaleType]. */
    val doublePageScaleType: Preference<Int> = profileStore.getInt("double_page_scale_type", 0)

    /** Where two pages shown together and wide pages start zoomed, as a [ZoomStartType] value, or 0 to follow [zoomStart]. */
    val doublePageZoomStart: Preference<Int> = profileStore.getInt("double_page_zoom_start", 0)

    /** Space in dp kept above and below each page in the paged viewers. */
    val pagerVerticalInset: Preference<Int> = preferenceStore.getInt("pager_vertical_inset", 0)

    /** The settings e-ink mode replaced, to put back when it's turned off; empty while it's off. */
    val einkPreviousSettings: Preference<String> =
        preferenceStore.getString(Preference.appStateKey("eink_previous_settings"), "")

    /** Whether the reader is set up for an e-ink screen, as e-ink mode in More leaves it. */
    val einkMode: Flow<Boolean>
        get() = combine(
            grayscale.changes(),
            readerTheme.changes(),
            flashOnPageChange.changes(),
            flashColor.changes(),
            pageTransitionsPager.changes(),
        ) { grayscale, theme, flash, flashColor, transitions ->
            grayscale &&
                theme == ReaderTheme.WHITE.value &&
                flash &&
                flashColor == FlashColor.WHITE &&
                !transitions
        }

    /** How the automatic background fills the space around a page. */
    val automaticBackgroundStyle: Preference<AutomaticBackgroundStyle> =
        profileStore.getEnum("pref_automatic_background_style", AutomaticBackgroundStyle.SOLID)

    /** Whether the automatic background turns white into a softer paper tone in dark mode. */
    val dimPaperAtNight: Preference<Boolean> = profileStore.getBoolean("pref_dim_paper_at_night", true)

    val sharpenSavedPages: Preference<Boolean> = preferenceStore.getBoolean("sharpen_saved_pages", false)

    /** Ids of the entries whose "Series finished" milestone has been shown. */
    val seriesFinishedShown: Preference<Set<String>> =
        preferenceStore.getStringSet(Preference.appStateKey("series_finished_shown"), emptySet())
    // TNK <--

    val centerMarginType: Preference<Int> = /* TNK --> */ profileStore /* TNK <-- */.getInt("center_margin_type", PagerConfig.CenterMarginType.NONE)

    val archiveReaderMode: Preference<Int> = preferenceStore.getInt("archive_reader_mode", ArchiveReaderMode.LOAD_FROM_FILE)
    // SY <--

    enum class FlashColor {
        BLACK,
        WHITE,
        WHITE_BLACK,
    }

    enum class TappingInvertMode(
        val titleRes: StringResource,
        val shouldInvertHorizontal: Boolean = false,
        val shouldInvertVertical: Boolean = false,
    ) {
        NONE(MR.strings.tapping_inverted_none),
        HORIZONTAL(
            MR.strings.tapping_inverted_horizontal,
            shouldInvertHorizontal = true,
        ),
        VERTICAL(
            MR.strings.tapping_inverted_vertical,
            shouldInvertVertical = true,
        ),
        BOTH(MR.strings.tapping_inverted_both, shouldInvertHorizontal = true, shouldInvertVertical = true),
    }

    /**
     * The [readerTheme] preference, stored as its [value].
     */
    enum class ReaderTheme(val value: Int) {
        WHITE(0),
        BLACK(1),
        GRAY(2),
        AUTOMATIC(3),
        ;

        companion object {
            fun fromValue(value: Int) = entries.find { it.value == value } ?: BLACK
        }
    }

    /**
     * The [imageScaleType] preference, stored as its [value], which is also the scale type the image view takes.
     */
    enum class ScaleType(val value: Int) {
        FIT_SCREEN(1),
        STRETCH(2),
        FIT_WIDTH(3),
        FIT_HEIGHT(4),
        ORIGINAL_SIZE(5),
        SMART_FIT(6),
        ;

        companion object {
            fun fromValue(value: Int) = entries.find { it.value == value } ?: FIT_SCREEN
        }
    }

    /**
     * The [zoomStart] preference, stored as its [value].
     */
    enum class ZoomStartType(val value: Int) {
        AUTOMATIC(1),
        LEFT(2),
        RIGHT(3),
        CENTER(4),
        ;

        companion object {
            fun fromValue(value: Int) = entries.find { it.value == value } ?: CENTER
        }
    }

    /**
     * The [navigationModePager] and [navigationModeWebtoon] preferences, stored as their [value].
     */
    enum class NavigationMode(val value: Int) {
        DEFAULT(0),
        L_SHAPED(1),
        KINDLISH(2),
        EDGE(3),
        RIGHT_AND_LEFT(4),
        DISABLED(5),
        ;

        companion object {
            fun fromValue(value: Int) = entries.find { it.value == value } ?: DEFAULT
        }
    }

    enum class ReaderHideThreshold(val threshold: Int) {
        HIGHEST(5),
        HIGH(13),
        LOW(31),
        LOWEST(47),
    }

    // TNK -->

    /**
     * The width a long strip narrows to on a screen wider than [ratio] (width over height), so it reads like on a
     * phone of that shape.
     */
    enum class WebtoonScaleType(val titleRes: StringResource, val ratio: Float) {
        FIT(MR.strings.scale_type_fit_screen, 0f),
        R4_3(TNKMR.strings.scale_type_4_3, 3f / 4f),
        R3_2(TNKMR.strings.scale_type_3_2, 2f / 3f),
        R16_9(TNKMR.strings.scale_type_16_9, 9f / 16f),
        R20_9(TNKMR.strings.scale_type_20_9, 9f / 20f),
    }
    // TNK <--

    // SY -->
    object ArchiveReaderMode {
        const val LOAD_FROM_FILE = 0
        const val LOAD_INTO_MEMORY = 1
        const val CACHE_TO_DISK = 2
    }
    // SY <--

    enum class TransitionAnimation(val titleRes: StringResource) {
        BASIC(MR.strings.transition_animation_basic),
        FLIP(MR.strings.transition_animation_flip),
        FLIP_LEFT(MR.strings.transition_animation_flip_left),
        FLIP_RIGHT(
            MR.strings.transition_animation_flip_right,
        ),
        STACK_LEFT(MR.strings.transition_animation_stack_left),
        STACK_RIGHT(MR.strings.transition_animation_stack_right),
        STACK_UP(
            MR.strings.transition_animation_stack_up,
        ),
        STACK_DOWN(MR.strings.transition_animation_stack_down),
        SPHERE(MR.strings.transition_animation_sphere),
        CUBE_INSIDE(
            MR.strings.transition_animation_cube_inside,
        ),
        CUBE_OUTSIDE(MR.strings.transition_animation_cube_outside),
        FADE(MR.strings.transition_animation_fade),
        FADE_WHITE(
            MR.strings.transition_animation_fade_white,
        ),
        NONE(MR.strings.transition_animation_none),
    }

    enum class CutoutMode(val titleRes: StringResource) {
        IGNORE(MR.strings.cutout_mode_ignore),
        AVOID(MR.strings.cutout_mode_avoid),
        SHIFT(MR.strings.cutout_mode_shift),
    }

    enum class DualPageView(val titleRes: StringResource) {
        NEVER(MR.strings.dual_page_view_never),
        ALWAYS(MR.strings.dual_page_view_always),
        WIDE(MR.strings.dual_page_view_wide),
        ;

        // TNK -->
        companion object {
            /** The WebGPU reader follows the page layout the other readers use. */
            fun fromPageLayout(pageLayout: Int) = when (pageLayout) {
                PagerConfig.PageLayout.DOUBLE_PAGES -> ALWAYS
                PagerConfig.PageLayout.AUTOMATIC -> WIDE
                else -> NEVER
            }
        }
        // TNK <--
    }

    companion object {
        const val WEBTOON_PADDING_MIN = /* TNK --> */ -25 /* TNK <-- */
        const val WEBTOON_PADDING_MAX = /* TNK --> */ 40 /* TNK <-- */

        const val MILLI_CONVERSION = 100

        val AUTO_SCROLL_INTERVALS = 1..30

        // TNK -->
        private val profilesJson = Json { ignoreUnknownKeys = true }
        // TNK <--

        val TapZones = listOf(
            MR.strings.label_default,
            MR.strings.l_nav,
            MR.strings.kindlish_nav,
            MR.strings.edge_nav,
            MR.strings.right_and_left_nav,
            MR.strings.disabled_nav,
        )

        val ImageScaleType = listOf(
            MR.strings.scale_type_fit_screen,
            MR.strings.scale_type_stretch,
            MR.strings.scale_type_fit_width,
            MR.strings.scale_type_fit_height,
            MR.strings.scale_type_original_size,
            MR.strings.scale_type_smart_fit,
        )

        val ImageScaleTypeWebGpuViewer = listOf(
            MR.strings.scale_type_fit_screen,
            MR.strings.scale_type_fit_width,
            MR.strings.scale_type_fit_height,
            MR.strings.scale_type_original_size,
        )

        val ZoomStart = listOf(
            MR.strings.zoom_start_automatic,
            MR.strings.zoom_start_left,
            MR.strings.zoom_start_right,
            MR.strings.zoom_start_center,
        )

        val ColorFilterMode = buildList {
            addAll(
                listOf(
                    MR.strings.label_default to BlendMode.SrcOver,
                    MR.strings.filter_mode_multiply to BlendMode.Modulate,
                    MR.strings.filter_mode_screen to BlendMode.Screen,
                ),
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                addAll(
                    listOf(
                        MR.strings.filter_mode_overlay to BlendMode.Overlay,
                        MR.strings.filter_mode_lighten to BlendMode.Lighten,
                        MR.strings.filter_mode_darken to BlendMode.Darken,
                    ),
                )
            }
        }

        // SY -->
        val PageLayouts = listOf(
            SYMR.strings.single_page,
            SYMR.strings.double_pages,
            SYMR.strings.automatic_orientation,
        )

        val CenterMarginTypes = listOf(
            SYMR.strings.center_margin_none,
            SYMR.strings.center_margin_double_page,
            SYMR.strings.center_margin_wide_page,
            SYMR.strings.center_margin_double_and_wide_page,
        )

        val archiveModeTypes = listOf(
            SYMR.strings.archive_mode_load_from_file,
            SYMR.strings.archive_mode_load_into_memory,
            SYMR.strings.archive_mode_cache_to_disk,
        )
        // SY <--
    }
}
