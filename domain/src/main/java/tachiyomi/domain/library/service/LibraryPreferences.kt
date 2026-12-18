package tachiyomi.domain.library.service

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getEnum
import tachiyomi.domain.library.model.GroupLibraryMode
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryGroup
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.SmartCollection
import tachiyomi.domain.manga.model.Manga

@Inject
@SingleIn(AppScope::class)
class LibraryPreferences(
    private val preferenceStore: PreferenceStore,
) {

    val displayMode: Preference<LibraryDisplayMode> = preferenceStore.getObjectFromString(
        "pref_display_mode_library",
        LibraryDisplayMode.default,
        LibraryDisplayMode.Serializer::serialize,
        LibraryDisplayMode.Serializer::deserialize,
    )

    val sortingMode: Preference<LibrarySort> = preferenceStore.getObjectFromString(
        "library_sorting_mode",
        LibrarySort.default,
        LibrarySort.Serializer::serialize,
        LibrarySort.Serializer::deserialize,
    )

    val randomSortSeed: Preference<Int> = preferenceStore.getInt("library_random_sort_seed", 0)

    val portraitColumns: Preference<Int> = preferenceStore.getInt("pref_library_columns_portrait_key", 0)

    val landscapeColumns: Preference<Int> = preferenceStore.getInt("pref_library_columns_landscape_key", 0)

    // TNK -->

    /** Width in dp of a cover in an automatic grid, which fits as many columns as the screen allows. */
    val autoCoverSize: Preference<Int> = preferenceStore.getInt("pref_library_auto_cover_size", 128)
    // TNK <--

    val lastUpdatedTimestamp: Preference<Long> = preferenceStore.getLong(
        Preference.appStateKey("library_update_last_timestamp"),
        0L,
    )
    val autoUpdateInterval: Preference<Int> = preferenceStore.getInt("pref_library_update_interval_key", 0)

    val autoUpdateDeviceRestrictions: Preference<Set<String>> = preferenceStore.getStringSet(
        "library_update_restriction",
        setOf(
            DEVICE_ONLY_ON_WIFI,
        ),
    )
    val autoUpdateMangaRestrictions: Preference<Set<String>> = preferenceStore.getStringSet(
        "library_update_manga_restriction",
        setOf(
            MANGA_HAS_UNREAD,
            MANGA_NON_COMPLETED,
            MANGA_NON_READ,
            MANGA_OUTSIDE_RELEASE_PERIOD,
        ),
    )

    val autoUpdateMetadata: Preference<Boolean> = preferenceStore.getBoolean("auto_update_metadata", false)

    val showContinueReadingButton: Preference<Boolean> = preferenceStore.getBoolean(
        "display_continue_reading_button",
        false,
    )

    val markDuplicateReadChapterAsRead: Preference<Set<String>> = preferenceStore.getStringSet(
        "mark_duplicate_read_chapter_read",
        emptySet(),
    )

    // region Filter

    val filterDownloaded: Preference<TriState> = preferenceStore.getEnum(
        "pref_filter_library_downloaded_v2",
        TriState.DISABLED,
    )

    val filterUnread: Preference<TriState> = preferenceStore.getEnum("pref_filter_library_unread_v2", TriState.DISABLED)

    val filterStarted: Preference<TriState> = preferenceStore.getEnum(
        "pref_filter_library_started_v2",
        TriState.DISABLED,
    )

    val filterBookmarked: Preference<TriState> = preferenceStore.getEnum(
        "pref_filter_library_bookmarked_v2",
        TriState.DISABLED,
    )

    val filterCompleted: Preference<TriState> = preferenceStore.getEnum(
        "pref_filter_library_completed_v2",
        TriState.DISABLED,
    )

    val filterIntervalCustom: Preference<TriState> = preferenceStore.getEnum(
        "pref_filter_library_interval_custom",
        TriState.DISABLED,
    )

    // SY -->
    val filterLewd: Preference<TriState> = preferenceStore.getEnum(
        "pref_filter_library_lewd_v2",
        TriState.DISABLED,
    )
    // SY <--

    // TNK -->
    val filterCategories: Preference<Boolean> = preferenceStore.getBoolean("pref_filter_library_categories", false)

    val filterCategoriesInclude: Preference<Set<String>> = preferenceStore.getStringSet(
        FILTER_LIBRARY_CATEGORIES_INCLUDE_PREF_KEY,
        emptySet(),
    )

    val filterCategoriesExclude: Preference<Set<String>> = preferenceStore.getStringSet(
        FILTER_LIBRARY_CATEGORIES_EXCLUDE_PREF_KEY,
        emptySet(),
    )

    val filterSources: Preference<Boolean> = preferenceStore.getBoolean("pref_filter_library_sources", false)

    /** Source ids, and [ORPHANED_SOURCES_FILTER_KEY] for every source that isn't installed. */
    val filterSourcesInclude: Preference<Set<String>> = preferenceStore.getStringSet(
        "pref_filter_library_sources_include",
        emptySet(),
    )

    /** Source ids, and [ORPHANED_SOURCES_FILTER_KEY] for every source that isn't installed. */
    val filterSourcesExclude: Preference<Set<String>> = preferenceStore.getStringSet(
        "pref_filter_library_sources_exclude",
        emptySet(),
    )
    // TNK <--

    fun filterTracking(id: Int): Preference<TriState> = preferenceStore.getEnum(
        "pref_filter_library_tracked_${id}_v2",
        TriState.DISABLED,
    )

    // endregion

    // region Badges

    val downloadBadge: Preference<Boolean> = preferenceStore.getBoolean("display_download_badge", false)

    val unreadBadge: Preference<Boolean> = preferenceStore.getBoolean("display_unread_badge", true)

    // TNK -->

    /** From J2K: sort titles alphabetically without a leading "A", "An" or "The". */
    val removeArticles: Preference<Boolean> = preferenceStore.getBoolean("library_remove_articles", false)

    /** From J2K: show a dot instead of the unread count. */
    val unreadBadgeDot: Preference<Boolean> = preferenceStore.getBoolean("display_unread_badge_dot", false)
    // TNK <--

    val localBadge: Preference<Boolean> = preferenceStore.getBoolean("display_local_badge", true)

    val languageBadge: Preference<Boolean> = preferenceStore.getBoolean("display_language_badge", false)

    // TNK -->
    val sourceBadge: Preference<Boolean> = preferenceStore.getBoolean("display_source_badge", false)

    val orphanedBadge: Preference<Boolean> = preferenceStore.getBoolean("display_orphaned_source_badge", true)

    val useLangIcon: Preference<Boolean> = preferenceStore.getBoolean("display_language_icon", false)
    // TNK <--

    val newShowUpdatesCount: Preference<Boolean> = preferenceStore.getBoolean("library_show_updates_count", true)
    val newUpdatesCount: Preference<Int> = preferenceStore.getInt(
        Preference.appStateKey("library_unseen_updates_count"),
        0,
    )

    // endregion

    // region Category

    val defaultCategory: Preference<Int> = preferenceStore.getInt(DEFAULT_CATEGORY_PREF_KEY, -1)

    val lastUsedCategory: Preference<Int> = preferenceStore.getInt(Preference.appStateKey("last_used_category"), 0)

    val categoryTabs: Preference<Boolean> = preferenceStore.getBoolean("display_category_tabs", true)

    // TNK -->

    /** Shows the library as one list with a folding header per category instead of a tab per category. */
    val categoryList: Preference<Boolean> = preferenceStore.getBoolean("display_category_list", false)

    /** Moves the library search from the top bar to a field at the bottom of the screen. */
    val floatingSearch: Preference<Boolean> = preferenceStore.getBoolean("library_floating_search", false)

    /** On wide tablet windows, shows the picked entry's details beside the library instead of opening it. */
    val twoPane: Preference<Boolean> = preferenceStore.getBoolean("library_two_pane", false)

    /** Lets pulling down refresh the library, an entry and Updates. */
    val pullToRefresh: Preference<Boolean> = preferenceStore.getBoolean("pull_to_refresh", true)

    /** Pre-checks the categories last picked when adding an entry to the library. */
    val rememberLastCategories: Preference<Boolean> = preferenceStore.getBoolean("library_remember_last_categories", true)

    /** Ids of the categories last picked when adding an entry to the library. */
    val lastAddedCategories: Preference<Set<String>> = preferenceStore.getStringSet(
        "library_last_added_categories",
        emptySet(),
    )

    /** Ids of the categories folded in the category list. */
    val collapsedCategories: Preference<Set<String>> = preferenceStore.getStringSet(
        "library_collapsed_categories",
        emptySet(),
    )
    // TNK <--

    val categoryNumberOfItems: Preference<Boolean> = preferenceStore.getBoolean("display_number_of_items", false)

    val categorizedDisplaySettings: Preference<Boolean> = preferenceStore.getBoolean("categorized_display", false)

    // TNK -->

    /** Ids of the categories left out of the library tabs. */
    val hiddenCategories: Preference<Set<String>> = preferenceStore.getStringSet(
        HIDDEN_CATEGORIES_PREF_KEY,
        emptySet(),
    )

    val showHiddenCategories: Preference<Boolean> = preferenceStore.getBoolean("show_hidden_categories", false)
    // TNK <--

    val updateCategories: Preference<Set<String>> = preferenceStore.getStringSet(
        LIBRARY_UPDATE_CATEGORIES_PREF_KEY,
        emptySet(),
    )

    val updateCategoriesExclude: Preference<Set<String>> = preferenceStore.getStringSet(
        LIBRARY_UPDATE_CATEGORIES_EXCLUDE_PREF_KEY,
        emptySet(),
    )

    // endregion

    // region Chapter

    val filterChapterByRead: Preference<Long> = preferenceStore.getLong(
        "default_chapter_filter_by_read",
        Manga.SHOW_ALL,
    )

    val filterChapterByDownloaded: Preference<Long> = preferenceStore.getLong(
        "default_chapter_filter_by_downloaded",
        Manga.SHOW_ALL,
    )

    val filterChapterByBookmarked: Preference<Long> = preferenceStore.getLong(
        "default_chapter_filter_by_bookmarked",
        Manga.SHOW_ALL,
    )

    // TNK -->
    val filterChapterBySubChapter: Preference<Long> = preferenceStore.getLong(
        "default_chapter_filter_by_sub_chapter",
        Manga.SHOW_ALL,
    )

    val groupChapterByVolume: Preference<Long> = preferenceStore.getLong(
        "default_chapter_group_by_volume",
        Manga.CHAPTER_NO_GROUPING,
    )
    // TNK <--

    // and upload date
    val sortChapterBySourceOrNumber: Preference<Long> = preferenceStore.getLong(
        "default_chapter_sort_by_source_or_number",
        Manga.CHAPTER_SORTING_SOURCE,
    )

    val displayChapterByNameOrNumber: Preference<Long> = preferenceStore.getLong(
        "default_chapter_display_by_name_or_number",
        Manga.CHAPTER_DISPLAY_NAME,
    )

    val sortChapterByAscendingOrDescending: Preference<Long> = preferenceStore.getLong(
        "default_chapter_sort_by_ascending_or_descending",
        Manga.CHAPTER_SORT_DESC,
    )

    fun setChapterSettingsDefault(manga: Manga) {
        filterChapterByRead.set(manga.unreadFilterRaw)
        filterChapterByDownloaded.set(manga.downloadedFilterRaw)
        filterChapterByBookmarked.set(manga.bookmarkedFilterRaw)
        // TNK -->
        filterChapterBySubChapter.set(manga.subChapterFilterRaw)
        groupChapterByVolume.set(manga.chapterGrouping)
        // TNK <--
        sortChapterBySourceOrNumber.set(manga.sorting)
        displayChapterByNameOrNumber.set(manga.displayMode)
        sortChapterByAscendingOrDescending.set(
            if (manga.sortDescending()) Manga.CHAPTER_SORT_DESC else Manga.CHAPTER_SORT_ASC,
        )
    }

    val autoClearChapterCache: Preference<Boolean> = preferenceStore.getBoolean("auto_clear_chapter_cache", false)

    val hideMissingChapters: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_hide_missing_chapter_indicators",
        false,
    )

    // TNK -->
    val showEmptyCategoriesSearch: Preference<Boolean> = preferenceStore.getBoolean(
        "show_empty_categories_search",
        false,
    )

    /** Resume after the furthest read chapter rather than after the last one read. */
    val resumeFromFurthestRead: Preference<Boolean> = preferenceStore.getBoolean(
        "resume_from_furthest_read",
        false,
    )

    val refreshChaptersOnOpen: Preference<Boolean> = preferenceStore.getBoolean("refresh_chapters_on_open", false)

    val savedSearches: Preference<Set<String>> = preferenceStore.getStringSet("library_saved_searches", emptySet())

    /** In the order their pages show in the library. */
    val smartCollections: Preference<List<SmartCollection>> = preferenceStore.getObjectFromString(
        "library_smart_collections",
        emptyList(),
        { Json.encodeToString(it) },
        { Json.decodeFromString(it) },
    )
    // TNK <--

    // endregion

    // region Swipe Actions

    val swipeToStartAction: Preference<ChapterSwipeAction> = preferenceStore.getEnum(
        "pref_chapter_swipe_end_action",
        ChapterSwipeAction.ToggleBookmark,
    )

    val swipeToEndAction: Preference<ChapterSwipeAction> = preferenceStore.getEnum(
        "pref_chapter_swipe_start_action",
        ChapterSwipeAction.ToggleRead,
    )

    val updateMangaTitles: Preference<Boolean> = preferenceStore.getBoolean("pref_update_library_manga_titles", false)

    val disallowNonAsciiFilenames: Preference<Boolean> = preferenceStore.getBoolean(
        "disallow_non_ascii_filenames",
        false,
    )
    val enableChapterNameHash: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_enable_chapter_name_hash",
        false,
    )

    // endregion

    enum class ChapterSwipeAction {
        ToggleRead,
        ToggleBookmark,
        Download,
        Disabled,
    }

    // SY -->

    val sortTagsForLibrary: Preference<Set<String>> = preferenceStore.getStringSet("sort_tags_for_library", mutableSetOf())

    val groupLibraryUpdateType: Preference<GroupLibraryMode> = preferenceStore.getEnum("group_library_update_type", GroupLibraryMode.GLOBAL)

    val groupLibraryBy: Preference<Int> = preferenceStore.getInt("group_library_by", LibraryGroup.BY_DEFAULT)

    // SY <--

    companion object {
        const val DEVICE_ONLY_ON_WIFI = "wifi"
        const val DEVICE_NETWORK_NOT_METERED = "network_not_metered"
        const val DEVICE_CHARGING = "ac"

        const val MANGA_NON_COMPLETED = "manga_ongoing"
        const val MANGA_HAS_UNREAD = "manga_fully_read"
        const val MANGA_NON_READ = "manga_started"
        const val MANGA_OUTSIDE_RELEASE_PERIOD = "manga_outside_release_period"

        const val MARK_DUPLICATE_CHAPTER_READ_NEW = "new"
        const val MARK_DUPLICATE_CHAPTER_READ_EXISTING = "existing"

        const val DEFAULT_CATEGORY_PREF_KEY = "default_category"
        private const val LIBRARY_UPDATE_CATEGORIES_PREF_KEY = "library_update_categories"
        private const val LIBRARY_UPDATE_CATEGORIES_EXCLUDE_PREF_KEY = "library_update_categories_exclude"

        // TNK -->
        private const val HIDDEN_CATEGORIES_PREF_KEY = "library_hidden_categories"
        private const val FILTER_LIBRARY_CATEGORIES_INCLUDE_PREF_KEY = "pref_filter_library_categories_include"
        private const val FILTER_LIBRARY_CATEGORIES_EXCLUDE_PREF_KEY = "pref_filter_library_categories_exclude"

        const val ORPHANED_SOURCES_FILTER_KEY = "orphaned"

        // TNK <--
        val categoryPreferenceKeys = setOf(
            DEFAULT_CATEGORY_PREF_KEY,
            LIBRARY_UPDATE_CATEGORIES_PREF_KEY,
            LIBRARY_UPDATE_CATEGORIES_EXCLUDE_PREF_KEY,
            // TNK -->
            HIDDEN_CATEGORIES_PREF_KEY,
            FILTER_LIBRARY_CATEGORIES_INCLUDE_PREF_KEY,
            FILTER_LIBRARY_CATEGORIES_EXCLUDE_PREF_KEY,
            // TNK <--
        )
    }
}
