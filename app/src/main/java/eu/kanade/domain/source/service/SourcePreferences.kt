package eu.kanade.domain.source.service

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.source.interactor.SetMigrateSorting
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SourceFilter
import eu.kanade.tachiyomi.util.system.LocaleHelper
import mihon.domain.extension.model.ContentWarning
import mihon.domain.migration.models.MigrationFlag
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getEnum
import tachiyomi.core.common.preference.getEnumSet
import tachiyomi.core.common.preference.getLongArray
import tachiyomi.domain.library.model.LibraryDisplayMode

@Inject
@SingleIn(AppScope::class)
class SourcePreferences(
    preferenceStore: PreferenceStore,
) {

    val sourceDisplayMode: Preference<LibraryDisplayMode> = preferenceStore.getObjectFromString(
        "pref_display_mode_catalogue",
        LibraryDisplayMode.default,
        LibraryDisplayMode.Serializer::serialize,
        LibraryDisplayMode.Serializer::deserialize,
    )

    val enabledLanguages: Preference<Set<String>> = preferenceStore.getStringSet(
        "source_languages",
        LocaleHelper.getDefaultEnabledLanguages(),
    )

    val disabledSources: Preference<Set<String>> = preferenceStore.getStringSet("hidden_catalogues", emptySet())

    val incognitoExtensions: Preference<Set<String>> = preferenceStore.getStringSet("incognito_extensions", emptySet())

    val pinnedSources: Preference<Set<String>> = preferenceStore.getStringSet("pinned_catalogues", emptySet())

    val lastUsedSource: Preference<Long> = preferenceStore.getLong(
        Preference.appStateKey("last_catalogue_source"),
        -1,
    )

    val enabledContentWarnings: Preference<Set<ContentWarning>> = preferenceStore.getEnumSet(
        "enabled_content_warnings",
        setOf(ContentWarning.SAFE, ContentWarning.MIXED, ContentWarning.NSFW),
    )

    val applyContentWarningsToInstalled: Preference<Boolean> = preferenceStore.getBoolean(
        "apply_content_warnings_to_installed",
        true,
    )

    val migrationSortingMode: Preference<SetMigrateSorting.Mode> = preferenceStore.getEnum(
        "pref_migration_sorting",
        SetMigrateSorting.Mode.ALPHABETICAL,
    )

    val migrationSortingDirection: Preference<SetMigrateSorting.Direction> = preferenceStore.getEnum(
        "pref_migration_direction",
        SetMigrateSorting.Direction.ASCENDING,
    )

    val hideInLibraryItems: Preference<Boolean> = preferenceStore.getBoolean("browse_hide_in_library_items", false)

    // TNK -->

    /** Spaces out page loads in browse; read by SourceRepositoryImpl through the same key. */
    val paceBrowseLoads: Preference<Boolean> = preferenceStore.getBoolean("browse_pace_loads", false)

    /** Shows each global search result's chapter count and latest chapter, fetching them when unknown. */
    val globalSearchChapterInfo: Preference<Boolean> = preferenceStore.getBoolean("global_search_chapter_info", false)

    /** Which browse entries show, by whether they're in the library, started and have their details, in every source. */
    val browseFilterInLibrary: Preference<TriState> = preferenceStore.getEnum("browse_filter_in_library", TriState.DISABLED)
    val browseFilterStarted: Preference<TriState> = preferenceStore.getEnum("browse_filter_started", TriState.DISABLED)
    val browseFilterDetails: Preference<TriState> = preferenceStore.getEnum("browse_filter_details", TriState.DISABLED)
    // TNK <--

    val extensionRepos: Preference<Set<String>> = preferenceStore.getStringSet("extension_repos", emptySet())

    // TNK -->

    /** Index URLs of the extension stores whose extensions are neither listed nor updated. */
    val disabledRepos: Preference<Set<String>> = preferenceStore.getStringSet("disabled_repos", emptySet())
    // TNK <--

    // TNK -->
    val notifyObsoleteExtensions: Preference<Boolean> = preferenceStore.getBoolean("notify_obsolete_extensions", false)

    val autoUpdateExtensions: Preference<Boolean> = preferenceStore.getBoolean("auto_update_extensions", false)

    /** Leaves the extension update count off the Browse button of the navigation bar. */
    val hideExtensionUpdatesBadge: Preference<Boolean> = preferenceStore.getBoolean("hide_extension_updates_badge", false)
    // TNK <--

    val extensionUpdatesCount: Preference<Int> = preferenceStore.getInt("ext_updates_count", 0)

    val trustedExtensions: Preference<Set<String>> = preferenceStore.getStringSet(
        Preference.appStateKey("trusted_extensions"),
        emptySet(),
    )

    val globalSearchFilterState: Preference<Boolean> = preferenceStore.getBoolean(
        Preference.appStateKey("has_filters_toggle_state"),
        false,
    )

    // TNK -->
    val globalSearchPinnedState: Preference<SourceFilter> = preferenceStore.getEnum(
        Preference.appStateKey("global_search_pinned_toggle_state"),
        SourceFilter.PinnedOnly,
    )
    // TNK <--

    // SY -->
    val enableSourceBlacklist: Preference<Boolean> = preferenceStore.getBoolean("eh_enable_source_blacklist", true)

    val sourcesTabCategories: Preference<Set<String>> = preferenceStore.getStringSet("sources_tab_categories", mutableSetOf())

    val sourcesTabCategoriesFilter: Preference<Boolean> = preferenceStore.getBoolean("sources_tab_categories_filter", false)

    val sourcesTabShowCategoryCounts: Preference<Boolean> = preferenceStore.getBoolean("sources_tab_category_counts", false)

    val sourcesTabSourcesInCategories: Preference<Set<String>> = preferenceStore.getStringSet("sources_tab_source_categories", mutableSetOf())

    val dataSaver: Preference<DataSaver> = preferenceStore.getEnum("data_saver", DataSaver.NONE)

    val dataSaverIgnoreJpeg: Preference<Boolean> = preferenceStore.getBoolean("ignore_jpeg", false)

    val dataSaverIgnoreGif: Preference<Boolean> = preferenceStore.getBoolean("ignore_gif", true)

    val dataSaverImageQuality: Preference<Int> = preferenceStore.getInt("data_saver_image_quality", 80)

    val dataSaverImageFormatJpeg: Preference<Boolean> = preferenceStore.getBoolean("data_saver_image_format_jpeg", false)

    val dataSaverServer: Preference<String> = preferenceStore.getString("data_saver_server", "")

    val dataSaverColorBW: Preference<Boolean> = preferenceStore.getBoolean("data_saver_color_bw", false)

    val dataSaverExcludedSources: Preference<Set<String>> = preferenceStore.getStringSet("data_saver_excluded", emptySet())

    val dataSaverDownloader: Preference<Boolean> = preferenceStore.getBoolean("data_saver_downloader", true)

    enum class DataSaver {
        NONE,
        BANDWIDTH_HERO,
        WSRV_NL,
    }

    val allowLocalSourceHiddenFolders: Preference<Boolean> = preferenceStore.getBoolean("allow_local_source_hidden_folders", false)

    // TNK -->
    val localSourcePreferFileNames: Preference<Boolean> = preferenceStore.getBoolean(
        "local_source_prefer_file_names",
        false,
    )
    // TNK <--

    val preferredMangaDexId: Preference<String> = preferenceStore.getString("preferred_mangaDex_id", "0")

    val mangadexSyncToLibraryIndexes: Preference<Set<String>> = preferenceStore.getStringSet(
        "pref_mangadex_sync_to_library_indexes",
        emptySet(),
    )

    val recommendationSearchFlags: Preference<Int> = preferenceStore.getInt("rec_search_flags", Int.MAX_VALUE)
    // SY <--

    val migrationSources: Preference<List<Long>> = preferenceStore.getLongArray("migration_sources", emptyList())

    val migrationFlags: Preference<Set<MigrationFlag>> = preferenceStore.getObjectFromInt(
        key = "migration_flags",
        defaultValue = MigrationFlag.entries.toSet(),
        serializer = { MigrationFlag.toBit(it) },
        deserializer = { value: Int -> MigrationFlag.fromBit(value) },
    )

    val migrationDeepSearchMode: Preference<Boolean> = preferenceStore.getBoolean("migration_deep_search", false)

    val migrationPrioritizeByChapters: Preference<Boolean> = preferenceStore.getBoolean(
        "migration_prioritize_by_chapters",
        false,
    )

    val migrationHideUnmatched: Preference<Boolean> = preferenceStore.getBoolean("migration_hide_unmatched", false)

    val migrationHideWithoutUpdates: Preference<Boolean> = preferenceStore.getBoolean(
        "migration_hide_without_updates",
        false,
    )

    // TNK -->
    val migrationSmartSearchSingleEntry: Preference<Boolean> = preferenceStore.getBoolean(
        "migration_smart_search_single_entry",
        false,
    )

    val relatedMangas: Preference<Boolean> = preferenceStore.getBoolean("related_mangas", true)

    val hideLastUsedSource: Preference<Boolean> = preferenceStore.getBoolean("sources_hide_last_used", false)

    val hideLocalSource: Preference<Boolean> = preferenceStore.getBoolean("sources_hide_local", false)

    /** Opens a source on its latest entries rather than its popular ones, when it has them. */
    val openLatestByDefault: Preference<Boolean> = preferenceStore.getBoolean("sources_open_latest", false)
    // TNK <--
}
