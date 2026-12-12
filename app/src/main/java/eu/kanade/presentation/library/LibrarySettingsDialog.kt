package eu.kanade.presentation.library

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.library.components.CommonMangaItemDefaults
import eu.kanade.presentation.more.settings.widget.TriStateListDialog
import eu.kanade.tachiyomi.ui.library.LibrarySettingsViewModel
import eu.kanade.tachiyomi.util.system.isDebugBuildType
import eu.kanade.tachiyomi.util.system.isPreviewBuildType
import kotlinx.coroutines.flow.map
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Label
import mihon.icons.materialsymbols.rounded.DragHandle
import mihon.icons.materialsymbols.rounded.Person
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.rounded.Sync
import mihon.icons.sy.custommaterialsymbols.SYCustomMaterialSymbols
import mihon.icons.sy.custommaterialsymbols.rounded.Ungroup
import mihon.icons.sy.materialsymbols.SYMaterialSymbols
import mihon.icons.sy.materialsymbols.rounded.Timelapse
import mihon.icons.sy.materialsymbols.rounded.Translate
import mihon.icons.sy.materialsymbols.roundedfilled.Explore
import mihon.presentation.core.util.isTabletUi
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.toggle
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryGroup
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.sort
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.BaseSortItem
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.IconItem
import tachiyomi.presentation.core.components.SettingsDropdown
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.components.SortItem
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Composable
fun LibrarySettingsDialog(
    onDismissRequest: () -> Unit,
    viewModel: LibrarySettingsViewModel,
    category: Category?,
    // SY -->
    hasCategories: Boolean,
    // SY <--
    // TNK -->
    categories: List<Category>,
    initialPage: Int = 0,
    // TNK <--
) {
    TabbedDialog(
        onDismissRequest = onDismissRequest,
        // TNK -->
        pagerState = rememberPagerState(initialPage) { LIBRARY_SETTINGS_TABS },
        // TNK <--
        tabTitles = listOf(
            stringResource(MR.strings.action_filter),
            stringResource(MR.strings.action_sort),
            stringResource(MR.strings.action_display),
            // SY -->
            stringResource(SYMR.strings.group),
            // SY <--
        ),
    ) { page ->
        Column(
            modifier = Modifier
                .padding(vertical = TabbedDialogPaddings.Vertical)
                .verticalScroll(rememberScrollState()),
        ) {
            when (page) {
                0 -> FilterPage(
                    viewModel = viewModel,
                    // TNK -->
                    categories = categories,
                    // TNK <--
                )
                1 -> SortPage(
                    category = category,
                    viewModel = viewModel,
                )
                2 -> DisplayPage(
                    viewModel = viewModel,
                )
                // SY -->
                3 -> GroupPage(
                    viewModel = viewModel,
                    hasCategories = hasCategories,
                )
                // SY <--
            }
        }
    }
}

@Composable
private fun ColumnScope.FilterPage(
    viewModel: LibrarySettingsViewModel,
    // TNK -->
    categories: List<Category>,
    // TNK <--
) {
    val filterDownloaded by viewModel.libraryPreferences.filterDownloaded.collectAsState()
    val downloadedOnly by viewModel.preferences.downloadedOnly.collectAsState()
    val autoUpdateMangaRestrictions by viewModel.libraryPreferences.autoUpdateMangaRestrictions.collectAsState()

    TriStateItem(
        label = stringResource(MR.strings.label_downloaded),
        state = if (downloadedOnly) {
            TriState.ENABLED_IS
        } else {
            filterDownloaded
        },
        enabled = !downloadedOnly,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterDownloaded) },
    )
    val filterUnread by viewModel.libraryPreferences.filterUnread.collectAsState()
    TriStateItem(
        label = stringResource(MR.strings.action_filter_unread),
        state = filterUnread,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterUnread) },
    )
    val filterStarted by viewModel.libraryPreferences.filterStarted.collectAsState()
    TriStateItem(
        label = stringResource(MR.strings.label_started),
        state = filterStarted,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterStarted) },
    )
    val filterBookmarked by viewModel.libraryPreferences.filterBookmarked.collectAsState()
    TriStateItem(
        label = stringResource(MR.strings.action_filter_bookmarked),
        state = filterBookmarked,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterBookmarked) },
    )
    val filterCompleted by viewModel.libraryPreferences.filterCompleted.collectAsState()
    TriStateItem(
        label = stringResource(MR.strings.completed),
        state = filterCompleted,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterCompleted) },
    )
    // TODO: re-enable when custom intervals are ready for stable
    if (
        /* SY --> */(isDebugBuildType || isPreviewBuildType)/* SY <-- */ &&
        LibraryPreferences.MANGA_OUTSIDE_RELEASE_PERIOD in autoUpdateMangaRestrictions
    ) {
        val filterIntervalCustom by viewModel.libraryPreferences.filterIntervalCustom.collectAsState()
        TriStateItem(
            label = stringResource(MR.strings.action_filter_interval_custom),
            state = filterIntervalCustom,
            onClick = { viewModel.toggleFilter(LibraryPreferences::filterIntervalCustom) },
        )
    }
    // SY -->
    val filterLewd by viewModel.libraryPreferences.filterLewd.collectAsState()
    TriStateItem(
        label = stringResource(SYMR.strings.lewd),
        state = filterLewd,
        onClick = { viewModel.toggleFilter(LibraryPreferences::filterLewd) },
    )
    // SY <--
    // TNK -->
    if (categories.isNotEmpty()) {
        CategoriesFilter(
            libraryPreferences = viewModel.libraryPreferences,
            categories = categories,
        )
    }
    val sources by viewModel.sourcesFlow.collectAsState()
    if (sources.isNotEmpty()) {
        SourcesFilter(
            libraryPreferences = viewModel.libraryPreferences,
            sources = sources,
        )
    }
    // TNK <--

    val trackers by viewModel.trackersFlow.collectAsState()
    when (trackers.size) {
        0 -> {
            // No trackers
        }
        1 -> {
            val service = trackers[0]
            val filterTracker by viewModel.libraryPreferences.filterTracking(service.id.toInt()).collectAsState()
            TriStateItem(
                label = stringResource(MR.strings.action_filter_tracked),
                state = filterTracker,
                onClick = { viewModel.toggleTracker(service.id.toInt()) },
            )
        }
        else -> {
            HeadingItem(MR.strings.action_filter_tracked)
            trackers.map { service ->
                val filterTracker by viewModel.libraryPreferences.filterTracking(service.id.toInt()).collectAsState()
                TriStateItem(
                    label = service.name,
                    state = filterTracker,
                    onClick = { viewModel.toggleTracker(service.id.toInt()) },
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.SortPage(
    category: Category?,
    viewModel: LibrarySettingsViewModel,
) {
    val trackers by viewModel.trackersFlow.collectAsState()
    // SY -->
    val globalSortMode by viewModel.libraryPreferences.sortingMode.collectAsState()
    val sortingMode = if (viewModel.grouping == LibraryGroup.BY_DEFAULT) {
        category.sort.type
    } else {
        globalSortMode.type
    }
    val sortDescending = if (viewModel.grouping == LibraryGroup.BY_DEFAULT) {
        !category.sort.isAscending
    } else {
        !globalSortMode.isAscending
    }
    val hasSortTags by remember {
        viewModel.libraryPreferences.sortTagsForLibrary.changes()
            .map { it.isNotEmpty() }
    }.collectAsState(initial = viewModel.libraryPreferences.sortTagsForLibrary.get().isNotEmpty())
    // SY <--

    val options = remember(trackers.isEmpty()/* SY --> */, hasSortTags/* SY <-- *//* TNK --> */, viewModel.grouping/* TNK <-- */) {
        val trackerMeanPair = if (trackers.isNotEmpty()) {
            MR.strings.action_sort_tracker_score to LibrarySort.Type.TrackerMean
        } else {
            null
        }
        // SY -->
        val tagSortPair = if (hasSortTags) {
            SYMR.strings.tag_sorting to LibrarySort.Type.TagList
        } else {
            null
        }
        // SY <--
        listOfNotNull(
            MR.strings.action_sort_alpha to LibrarySort.Type.Alphabetical,
            MR.strings.action_sort_total to LibrarySort.Type.TotalChapters,
            MR.strings.action_sort_last_read to LibrarySort.Type.LastRead,
            MR.strings.action_sort_last_manga_update to LibrarySort.Type.LastUpdate,
            MR.strings.action_sort_unread_count to LibrarySort.Type.UnreadCount,
            // TNK -->
            TNKMR.strings.action_sort_download_count to LibrarySort.Type.DownloadCount,
            // TNK <--
            MR.strings.action_sort_latest_chapter to LibrarySort.Type.LatestChapter,
            MR.strings.action_sort_chapter_fetch_date to LibrarySort.Type.ChapterFetchDate,
            MR.strings.action_sort_date_added to LibrarySort.Type.DateAdded,
            trackerMeanPair,
            // SY -->
            tagSortPair,
            // SY <--
            MR.strings.action_sort_random to LibrarySort.Type.Random,
            // TNK -->
            // Grouped pages aren't categories, so they have no order of their own
            (TNKMR.strings.action_sort_manual to LibrarySort.Type.Manual)
                .takeIf { viewModel.grouping == LibraryGroup.BY_DEFAULT },
            // TNK <--
        )
    }

    options.map { (titleRes, mode) ->
        if (mode == LibrarySort.Type.Random) {
            BaseSortItem(
                label = stringResource(titleRes),
                icon = MaterialSymbols.Rounded.Refresh
                    .takeIf { sortingMode == LibrarySort.Type.Random },
                onClick = {
                    viewModel.setSort(category, mode, LibrarySort.Direction.Ascending)
                },
            )
            return@map
        }
        // TNK -->
        if (mode == LibrarySort.Type.Manual) {
            BaseSortItem(
                label = stringResource(titleRes),
                icon = MaterialSymbols.Rounded.DragHandle.takeIf { sortingMode == LibrarySort.Type.Manual },
                onClick = { viewModel.setSort(category, mode, LibrarySort.Direction.Ascending) },
            )
            return@map
        }
        // TNK <--
        SortItem(
            label = stringResource(titleRes),
            sortDescending = sortDescending.takeIf { sortingMode == mode },
            onClick = {
                val isTogglingDirection = sortingMode == mode
                val direction = when {
                    isTogglingDirection -> if (sortDescending) {
                        LibrarySort.Direction.Ascending
                    } else {
                        LibrarySort.Direction.Descending
                    }
                    else -> if (sortDescending) {
                        LibrarySort.Direction.Descending
                    } else {
                        LibrarySort.Direction.Ascending
                    }
                }
                viewModel.setSort(category, mode, direction)
            },
        )
    }
}

private val displayModes = listOf(
    MR.strings.action_display_grid to LibraryDisplayMode.CompactGrid,
    MR.strings.action_display_comfortable_grid to LibraryDisplayMode.ComfortableGrid,
    MR.strings.action_display_cover_only_grid to LibraryDisplayMode.CoverOnlyGrid,
    // TNK -->
    TNKMR.strings.action_display_comfortable_grid_panorama to LibraryDisplayMode.ComfortableGridPanorama,
    // TNK <--
    MR.strings.action_display_list to LibraryDisplayMode.List,
)

@Composable
private fun ColumnScope.DisplayPage(
    viewModel: LibrarySettingsViewModel,
) {
    val displayMode by viewModel.libraryPreferences.displayMode.collectAsState()
    SettingsDropdown(
        label = stringResource(MR.strings.action_display_mode),
        options = displayModes.map { (titleRes, _) -> stringResource(titleRes) },
        selectedIndex = displayModes.indexOfFirst { (_, mode) -> mode == displayMode },
        onSelect = { viewModel.setDisplayMode(displayModes[it].second) },
    )

    if (displayMode != LibraryDisplayMode.List) {
        val configuration = LocalConfiguration.current
        val columnPreference = remember {
            if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                viewModel.libraryPreferences.landscapeColumns
            } else {
                viewModel.libraryPreferences.portraitColumns
            }
        }

        val columns by columnPreference.collectAsState()
        SliderItem(
            value = columns,
            valueRange = 0..10,
            label = stringResource(MR.strings.pref_library_columns),
            valueString = if (columns > 0) {
                columns.toString()
            } else {
                stringResource(MR.strings.label_auto)
            },
            onChange = columnPreference::set,
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )

        // TNK -->
        if (columns == 0) {
            val autoCoverSizePref = viewModel.libraryPreferences.autoCoverSize
            val autoCoverSize by autoCoverSizePref.collectAsState()
            // Same layout as LazyLibraryGrid: 8dp padding on each side, spacing between covers, and the
            // navigation rail that takes the screen's left edge on tablets
            val railWidth = if (configuration.isTabletUi()) NAVIGATION_RAIL_WIDTH else 0
            val gridWidth = configuration.screenWidthDp - railWidth - 16
            val spacing = CommonMangaItemDefaults.GridHorizontalSpacer.value.toInt()
            val coversPerRow = ((gridWidth + spacing) / (autoCoverSize + spacing)).coerceAtLeast(1)
            SliderItem(
                value = autoCoverSize,
                valueRange = AUTO_COVER_SIZE_MIN..AUTO_COVER_SIZE_MAX,
                steps = (AUTO_COVER_SIZE_MAX - AUTO_COVER_SIZE_MIN) / AUTO_COVER_SIZE_STEP - 1,
                label = stringResource(TNKMR.strings.pref_library_auto_cover_size),
                valueString = pluralStringResource(TNKMR.plurals.covers_per_row, coversPerRow, coversPerRow),
                onChange = autoCoverSizePref::set,
                pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        }
        // TNK <--
    }

    HeadingItem(MR.strings.overlay_header)
    CheckboxItem(
        label = stringResource(MR.strings.action_display_download_badge),
        pref = viewModel.libraryPreferences.downloadBadge,
    )
    CheckboxItem(
        label = stringResource(MR.strings.action_display_unread_badge),
        pref = viewModel.libraryPreferences.unreadBadge,
    )
    // TNK -->
    CheckboxItem(
        label = stringResource(TNKMR.strings.action_display_unread_badge_dot),
        pref = viewModel.libraryPreferences.unreadBadgeDot,
    )
    // TNK <--
    CheckboxItem(
        label = stringResource(MR.strings.action_display_local_badge),
        pref = viewModel.libraryPreferences.localBadge,
    )
    CheckboxItem(
        label = stringResource(MR.strings.action_display_language_badge),
        pref = viewModel.libraryPreferences.languageBadge,
    )
    // TNK -->
    val showLanguageBadge by viewModel.libraryPreferences.languageBadge.collectAsState()
    if (showLanguageBadge) {
        CheckboxItem(
            label = stringResource(TNKMR.strings.action_display_language_icon),
            pref = viewModel.libraryPreferences.useLangIcon,
        )
    }
    CheckboxItem(
        label = stringResource(TNKMR.strings.action_display_source_badge),
        pref = viewModel.libraryPreferences.sourceBadge,
    )
    CheckboxItem(
        label = stringResource(TNKMR.strings.action_display_orphaned_badge),
        pref = viewModel.libraryPreferences.orphanedBadge,
    )
    // TNK <--
    CheckboxItem(
        label = stringResource(MR.strings.action_display_show_continue_reading_button),
        pref = viewModel.libraryPreferences.showContinueReadingButton,
    )

    HeadingItem(MR.strings.tabs_header)
    // TNK -->
    CheckboxItem(
        label = stringResource(TNKMR.strings.pref_library_floating_search),
        pref = viewModel.libraryPreferences.floatingSearch,
    )
    val categoryList by viewModel.libraryPreferences.categoryList.collectAsState()
    CheckboxItem(
        label = stringResource(TNKMR.strings.action_display_category_list),
        pref = viewModel.libraryPreferences.categoryList,
    )
    if (!categoryList) {
        // TNK <--
        CheckboxItem(
            label = stringResource(MR.strings.action_display_show_tabs),
            pref = viewModel.libraryPreferences.categoryTabs,
        )
        // TNK -->
    }
    CheckboxItem(
        label = stringResource(TNKMR.strings.action_show_hidden_categories),
        pref = viewModel.libraryPreferences.showHiddenCategories,
    )
    // TNK <--
    CheckboxItem(
        label = stringResource(MR.strings.action_display_show_number_of_items),
        pref = viewModel.libraryPreferences.categoryNumberOfItems,
    )
}

// SY -->
data class GroupMode(
    val int: Int,
    val nameRes: StringResource,
    val icon: ImageVector,
)

private fun groupTypeIcon(type: Int): ImageVector {
    return when (type) {
        LibraryGroup.BY_STATUS -> SYMaterialSymbols.Rounded.Timelapse
        LibraryGroup.BY_TRACK_STATUS -> MaterialSymbols.Rounded.Sync
        LibraryGroup.BY_SOURCE -> SYMaterialSymbols.RoundedFilled.Explore
        LibraryGroup.UNGROUPED -> SYCustomMaterialSymbols.Rounded.Ungroup
        // TNK -->
        LibraryGroup.BY_AUTHOR -> MaterialSymbols.Rounded.Person
        LibraryGroup.BY_LANGUAGE -> SYMaterialSymbols.Rounded.Translate
        // TNK <--
        else -> MaterialSymbols.AutoMirroredRounded.Label
    }
}

fun groupTypeStringRes(type: Int, hasCategories: Boolean = true): StringResource {
    return when (type) {
        LibraryGroup.BY_STATUS -> MR.strings.status
        LibraryGroup.BY_SOURCE -> MR.strings.label_sources
        LibraryGroup.BY_TRACK_STATUS -> SYMR.strings.tracking_status
        LibraryGroup.UNGROUPED -> SYMR.strings.ungrouped
        // TNK -->
        LibraryGroup.BY_TAG -> SYMR.strings.genre
        LibraryGroup.BY_AUTHOR -> SYMR.strings.author
        LibraryGroup.BY_LANGUAGE -> SYMR.strings.language
        // TNK <--
        else -> if (hasCategories) MR.strings.categories else SYMR.strings.ungrouped
    }
}

@Composable
private fun ColumnScope.GroupPage(
    viewModel: LibrarySettingsViewModel,
    hasCategories: Boolean,
) {
    val trackers by viewModel.trackersFlow.collectAsState()
    val groups = remember(hasCategories, trackers) {
        buildList {
            add(LibraryGroup.BY_DEFAULT)
            add(LibraryGroup.BY_SOURCE)
            add(LibraryGroup.BY_STATUS)
            // TNK -->
            add(LibraryGroup.BY_TAG)
            add(LibraryGroup.BY_AUTHOR)
            add(LibraryGroup.BY_LANGUAGE)
            // TNK <--
            if (trackers.isNotEmpty()) {
                add(LibraryGroup.BY_TRACK_STATUS)
            }
            if (hasCategories) {
                add(LibraryGroup.UNGROUPED)
            }
        }.map {
            GroupMode(
                it,
                groupTypeStringRes(it, hasCategories),
                groupTypeIcon(it),
            )
        }
    }

    groups.fastForEach {
        IconItem(
            label = stringResource(it.nameRes),
            icon = rememberVectorPainter(it.icon),
            selected = it.int == viewModel.grouping,
            onClick = {
                viewModel.setGrouping(it.int)
            },
        )
    }
}

// SY <--

// TNK -->
@Composable
private fun CategoriesFilter(
    libraryPreferences: LibraryPreferences,
    categories: List<Category>,
) {
    val filterCategories by libraryPreferences.filterCategories.collectAsState()
    val includePreference = libraryPreferences.filterCategoriesInclude
    val excludePreference = libraryPreferences.filterCategoriesExclude
    val included by includePreference.collectAsState()
    val excluded by excludePreference.collectAsState()

    var showCategoriesDialog by rememberSaveable { mutableStateOf(false) }
    if (showCategoriesDialog) {
        TriStateListDialog(
            title = stringResource(MR.strings.categories),
            message = stringResource(TNKMR.strings.pref_library_filter_categories_details),
            items = categories,
            initialChecked = included.mapNotNull { id -> categories.find { it.id.toString() == id } },
            initialInversed = excluded.mapNotNull { id -> categories.find { it.id.toString() == id } },
            itemLabel = { it.visualName },
            onDismissRequest = { showCategoriesDialog = false },
            onValueChanged = { newIncluded, newExcluded ->
                includePreference.set(newIncluded.map { it.id.toString() }.toSet())
                excludePreference.set(newExcluded.map { it.id.toString() }.toSet())
                showCategoriesDialog = false
            },
        )
    }

    Row(
        modifier = Modifier
            .clickable(onClick = { libraryPreferences.filterCategories.toggle() })
            .fillMaxWidth()
            .padding(horizontal = SettingsItemsPaddings.Horizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Checkbox(
            checked = filterCategories,
            onCheckedChange = null,
        )
        Text(
            text = stringResource(MR.strings.categories),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { showCategoriesDialog = true }) {
            Text(stringResource(MR.strings.action_edit))
        }
    }
}

/** A source to include or exclude, or every source that isn't installed under one key. */
private data class SourceFilterOption(val key: String, val label: String)

@Composable
private fun SourcesFilter(
    libraryPreferences: LibraryPreferences,
    sources: List<Source>,
) {
    val filterSources by libraryPreferences.filterSources.collectAsState()
    val includePreference = libraryPreferences.filterSourcesInclude
    val excludePreference = libraryPreferences.filterSourcesExclude
    val included by includePreference.collectAsState()
    val excluded by excludePreference.collectAsState()

    val orphanedLabel = stringResource(MR.strings.ext_obsolete)
    val options = remember(sources, orphanedLabel) {
        val installedOptions = sources.filterNot { it.isStub }.map { source ->
            val label = if (source.lang.isNotEmpty()) "${source.name} (${source.lang.uppercase()})" else source.name
            SourceFilterOption(source.id.toString(), label)
        }
        val orphanedOption = SourceFilterOption(LibraryPreferences.ORPHANED_SOURCES_FILTER_KEY, orphanedLabel)
        if (sources.any { it.isStub }) installedOptions + orphanedOption else installedOptions
    }

    var showSourcesDialog by rememberSaveable { mutableStateOf(false) }
    if (showSourcesDialog) {
        TriStateListDialog(
            title = stringResource(MR.strings.label_sources),
            message = stringResource(TNKMR.strings.pref_library_filter_sources_details),
            items = options,
            initialChecked = options.filter { it.key in included },
            initialInversed = options.filter { it.key in excluded },
            itemLabel = { it.label },
            onDismissRequest = { showSourcesDialog = false },
            onValueChanged = { newIncluded, newExcluded ->
                includePreference.set(newIncluded.mapTo(mutableSetOf()) { it.key })
                excludePreference.set(newExcluded.mapTo(mutableSetOf()) { it.key })
                showSourcesDialog = false
            },
        )
    }

    Row(
        modifier = Modifier
            .clickable(onClick = { libraryPreferences.filterSources.toggle() })
            .fillMaxWidth()
            .padding(horizontal = SettingsItemsPaddings.Horizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Checkbox(
            checked = filterSources,
            onCheckedChange = null,
        )
        Text(
            text = stringResource(MR.strings.label_sources),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { showSourcesDialog = true }) {
            Text(stringResource(MR.strings.action_edit))
        }
    }
}
// TNK <--

// TNK -->
private const val AUTO_COVER_SIZE_MIN = 80
private const val AUTO_COVER_SIZE_MAX = 208
private const val AUTO_COVER_SIZE_STEP = 16
private const val NAVIGATION_RAIL_WIDTH = 80
// TNK <--

// TNK -->
private const val LIBRARY_SETTINGS_TABS = 4

/** The sort tab, for opening the settings on it. */
const val LIBRARY_SETTINGS_SORT_PAGE = 1
// TNK <--
