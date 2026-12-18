package eu.kanade.tachiyomi.ui.library

import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastAny
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEffect
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.components.CategoryRenameDialog
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.components.FloatingSearch
import eu.kanade.presentation.library.DeleteLibraryMangaDialog
import eu.kanade.presentation.library.LIBRARY_SETTINGS_SORT_PAGE
import eu.kanade.presentation.library.LibrarySavedSearchesDialog
import eu.kanade.presentation.library.LibrarySettingsDialog
import eu.kanade.presentation.library.SmartCollectionsDialog
import eu.kanade.presentation.library.components.LibraryContent
import eu.kanade.presentation.library.components.LibraryDetailPane
import eu.kanade.presentation.library.components.LibraryToolbar
import eu.kanade.presentation.library.components.MergeFinishedDialog
import eu.kanade.presentation.library.components.SetTrackStatusDialog
import eu.kanade.presentation.library.components.SyncFavoritesConfirmDialog
import eu.kanade.presentation.library.components.SyncFavoritesProgressDialog
import eu.kanade.presentation.library.components.SyncFavoritesWarningDialog
import eu.kanade.presentation.library.components.TrackerPickerDialog
import eu.kanade.presentation.manga.components.LibraryBottomActionMenu
import eu.kanade.presentation.more.onboarding.GETTING_STARTED_URL
import eu.kanade.tachiyomi.data.library.LibraryUpdateWorker
import eu.kanade.tachiyomi.data.sync.SyncDataJob
import eu.kanade.tachiyomi.ui.home.ShowBottomNavEvent
import eu.kanade.tachiyomi.ui.home.TopLevelRoute
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.readinglist.AddToReadingListDialog
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.system.workManager
import exh.favorites.FavoritesSyncStatus
import exh.recs.RecommendsArgs
import exh.recs.RecommendsRoute
import exh.recs.batch.RecommendationSearchBottomSheetDialog
import exh.recs.batch.RecommendationSearchProgressDialog
import exh.recs.batch.SearchStatus
import exh.source.MERGED_SOURCE_ID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.app.di.appGraph
import mihon.core.designsystem.utils.isExpandedWidthWindow
import mihon.core.navigation.CategoryRoute
import mihon.core.navigation.GlobalSearchRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.MigrationConfigRoute
import mihon.core.navigation.SmartSearchConfig
import mihon.core.navigation.SourcesRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Help
import mihon.presentation.core.util.isTabletUi
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryGroup
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.sort
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.source.local.isLocal

@Composable
fun LibraryTab() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val resultBus = LocalResultEventBus.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val viewModel = metroViewModel<LibraryViewModel>()
    val settingsViewModel = metroViewModel<LibrarySettingsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    // TNK -->
    var readingListMangaIds by rememberSaveable { mutableStateOf<List<Long>?>(null) }
    val floatingSearch by remember { context.appGraph.libraryPreferences.floatingSearch }.collectAsState()
    val persistedCollapsedIds by viewModel.collapsedCategoryIds.collectAsState()
    var sessionCollapsedIds by rememberSaveable(state.groupType) { mutableStateOf(emptySet<Long>()) }
    val twoPanePref by remember { context.appGraph.libraryPreferences.twoPane }.collectAsState()
    // Tablets only, and only while the window is wide enough to keep the grid usable beside the pane
    val twoPane = twoPanePref && isTabletUi() && isExpandedWidthWindow()
    var detailMangaId by rememberSaveable { mutableStateOf<Long?>(null) }
    val detailManga = detailMangaId?.takeIf { twoPane }?.let { state.libraryData.favoritesById[it]?.libraryManga }
    LaunchedEffect(detailMangaId, state.libraryData) {
        val id = detailMangaId ?: return@LaunchedEffect
        if (state.libraryData.isInitialized && id !in state.libraryData.favoritesById) detailMangaId = null
    }
    // TNK <--

    val onClickRefresh: suspend (Category?) -> Boolean = { category ->
        // SY -->
        val started = LibraryUpdateWorker.startNow(
            workManager = context.workManager,
            syncPreferences = context.appGraph.syncPreferences,
            category = if (state.groupType == LibraryGroup.BY_DEFAULT) {
                // TNK -->
                // A smart collection isn't a category the update can select by, so the whole library updates
                category?.takeUnless { it.isSmartCollection }
                // TNK <--
            } else {
                null
            },
            group = state.groupType,
            groupExtra = when (state.groupType) {
                LibraryGroup.BY_DEFAULT -> null
                LibraryGroup.BY_SOURCE, LibraryGroup.BY_TRACK_STATUS -> category?.id?.toString()
                LibraryGroup.BY_STATUS -> category?.id?.minus(1)?.toString()
                // TNK -->
                LibraryGroup.BY_TAG, LibraryGroup.BY_AUTHOR, LibraryGroup.BY_LANGUAGE -> category?.name
                // TNK <--
                else -> null
            },
        )
        // SY <--
        scope.launch {
            val msgRes = when {
                !started -> MR.strings.update_already_running
                category != null -> MR.strings.updating_category
                else -> MR.strings.updating_library
            }
            snackbarHostState.showSnackbar(context.stringResource(msgRes))
        }
        started
    }

    Scaffold(
        topBar = { scrollBehavior ->
            val title = state.getToolbarTitle(
                defaultTitle = stringResource(MR.strings.label_library),
                defaultCategoryTitle = stringResource(MR.strings.label_default),
                page = state.coercedActiveCategoryIndex,
            )
            LibraryToolbar(
                hasActiveFilters = state.hasActiveFilters,
                selectedCount = state.selection.size,
                title = title,
                onClickUnselectAll = viewModel::clearSelection,
                onClickSelectAll = viewModel::selectAll,
                onClickInvertSelection = viewModel::invertSelection,
                onClickFilter = viewModel::showSettingsDialog,
                onClickRefresh = {
                    scope.launch { onClickRefresh(/* TNK --> */ state.activeCategory.takeUnless { state.showCategoryList } /* TNK <-- */) }
                },
                onClickGlobalUpdate = { scope.launch { onClickRefresh(null) } },
                onClickOpenRandomManga = {
                    scope.launch {
                        val randomItem = viewModel.getRandomLibraryItemForCurrentCategory()
                        if (randomItem != null) {
                            navigator.push(MangaRoute(randomItem.libraryManga.manga.id))
                        } else {
                            snackbarHostState.showSnackbar(
                                context.stringResource(MR.strings.information_no_entries_found),
                            )
                        }
                    }
                },
                // TNK -->
                onClickOpenRandomMangaFromLibrary = {
                    scope.launch {
                        val randomItem = viewModel.getRandomLibraryItem()
                        if (randomItem != null) {
                            navigator.push(MangaRoute(randomItem.libraryManga.manga.id))
                        } else {
                            snackbarHostState.showSnackbar(
                                context.stringResource(MR.strings.information_no_entries_found),
                            )
                        }
                    }
                },
                incognitoMode = viewModel.incognitoMode,
                onIncognitoModeChange = { viewModel.incognitoMode = it },
                onClickReorder = state.activeCategory
                    ?.takeIf { !state.showCategoryList }
                    ?.takeIf {
                        state.groupType == LibraryGroup.BY_DEFAULT &&
                            !it.isSystemCategory &&
                            !it.isSmartCollection &&
                            it.sort.type == LibrarySort.Type.Manual
                    }
                    ?.let { category -> { navigator.push(LibraryReorderRoute(category.id, category.name)) } },
                onClickSavedSearches = viewModel::openSavedSearchesDialog,
                onClickSmartCollections = viewModel::openSmartCollectionsDialog,
                // TNK <--
                // SY -->
                onClickSyncNow = {
                    scope.launch {
                        if (!SyncDataJob.isRunning(context)) {
                            SyncDataJob.startNow(context, manual = true)
                        } else {
                            context.toast(SYMR.strings.sync_in_progress)
                        }
                    }
                },
                onClickSyncExh = viewModel::openFavoritesSyncDialog.takeIf { state.showSyncExh },
                isSyncEnabled = state.isSyncEnabled,
                // SY <--
                // TNK -->
                searchQuery = state.searchQuery.takeUnless { floatingSearch },
                onSearchQueryChange = viewModel::search,
                searchEnabled = !floatingSearch,
                // TNK <--
                // For scroll overlay when no tab
                scrollBehavior = scrollBehavior.takeIf { !state.showCategoryTabs },
            )
        },
        bottomBar = {
            LibraryBottomActionMenu(
                visible = state.selectionMode,
                onChangeCategoryClicked = viewModel::openChangeCategoryDialog,
                onMarkAsReadClicked = { viewModel.markReadSelection(true) },
                onMarkAsUnreadClicked = { viewModel.markReadSelection(false) },
                onDownloadClicked = viewModel::performDownloadAction
                    .takeIf { state.selectedManga.fastAll { !it.isLocal() } },
                onDeleteClicked = viewModel::openDeleteMangaDialog,
                onMigrateClicked = {
                    val selection = state.selectedManga
                        // SY -->
                        .filterNot { it.source == MERGED_SOURCE_ID }
                        .map { it.id }
                    // SY <--
                    viewModel.clearSelection()
                    // SY -->
                    if (selection.isNotEmpty()) {
                        navigator.push(MigrationConfigRoute(selection.toList()))
                    } else {
                        context.toast(SYMR.strings.no_valid_entry)
                    }
                    // SY <--
                },
                // SY -->
                onClickCleanTitles = viewModel::cleanTitles.takeIf { state.showCleanTitles },
                onClickCollectRecommendations = viewModel::showRecommendationSearchDialog.takeIf { state.selection.size > 1 },
                onClickAddToMangaDex = viewModel::syncMangaToDex.takeIf { state.showAddToMangadex },
                onClickResetInfo = viewModel::resetInfo.takeIf { state.showResetInfo },
                onClickMerge = {
                    val selection = state.selectedManga
                    if (selection.size == 1) {
                        val manga = selection.first()
                        viewModel.clearSelection()
                        navigator.push(SourcesRoute(SmartSearchConfig(manga.title, manga.id)))
                    } else if (selection.isNotEmpty()) {
                        viewModel.clearSelection()
                        scope.launch(Dispatchers.IO) {
                            when (val result = viewModel.mergeLibraryEntries(selection)) {
                                is LibraryViewModel.LibraryMergeResult.Success -> {
                                    viewModel.showMergeFinishedDialog(result.removableEntries, result.mergedMangaId)
                                }
                                is LibraryViewModel.LibraryMergeResult.Nothing -> {
                                    snackbarHostState.showSnackbar(context.stringResource(SYMR.strings.merged_references_invalid))
                                }
                                is LibraryViewModel.LibraryMergeResult.Error -> {
                                    withContext(Dispatchers.Main) {
                                        context.toast(
                                            context.stringResource(SYMR.strings.failed_merge, result.message),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        viewModel.clearSelection()
                        context.toast(SYMR.strings.no_valid_entry)
                    }
                },
                // SY <--
                // TNK -->
                onClickSetTrackStatus = viewModel::openSetTrackStatusDialog,
                onClickBulkTrack = viewModel::openBulkTrackDialog,
                onClickAddToReadingList = {
                    readingListMangaIds = state.selection.toList()
                    viewModel.clearSelection()
                },
                // TNK <--
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        // TNK -->
        floatingActionButton = {
            if (floatingSearch && state.selection.isEmpty()) {
                FloatingSearch(
                    searchQuery = state.searchQuery,
                    onSearchQueryChange = viewModel::search,
                    onLongClick = viewModel::showSettingsDialog,
                    onLongClickLabel = stringResource(MR.strings.action_display),
                    modifier = Modifier.padding(start = 32.dp),
                )
            }
        },
        // TNK <--
    ) { contentPadding ->
        when {
            state.isLoading -> {
                LoadingScreen(Modifier.padding(contentPadding))
            }

            state.searchQuery.isNullOrEmpty() && !state.hasActiveFilters && state.isLibraryEmpty -> {
                val handler = LocalUriHandler.current
                EmptyScreen(
                    stringRes = MR.strings.information_empty_library,
                    modifier = Modifier.padding(contentPadding),
                    actions = listOf(
                        EmptyScreenAction(
                            stringRes = MR.strings.getting_started_guide,
                            icon = MaterialSymbols.AutoMirroredRounded.Help,
                            onClick = { handler.openUri(GETTING_STARTED_URL) },
                        ),
                    ),
                )
            }

            // TNK -->
            else -> Box(modifier = Modifier.fillMaxSize()) {
                val layoutDirection = LocalLayoutDirection.current
                val libraryPadding = if (twoPane) {
                    PaddingValues(
                        start = contentPadding.calculateStartPadding(layoutDirection),
                        top = contentPadding.calculateTopPadding(),
                        end = TwoPaneDetailWidth,
                        bottom = contentPadding.calculateBottomPadding(),
                    )
                } else {
                    contentPadding
                }
                // TNK <--
                LibraryContent(
                    categories = state.displayedCategories,
                    searchQuery = state.searchQuery,
                    selection = state.selection,
                    contentPadding = /* TNK --> */ libraryPadding /* TNK <-- */,
                    currentPage = state.coercedActiveCategoryIndex,
                    hasActiveFilters = state.hasActiveFilters,
                    showPageTabs = state.showCategoryTabs || !state.searchQuery.isNullOrEmpty(),
                    onChangeCurrentPage = viewModel::updateActiveCategoryIndex,
                    onClickManga = {
                        // TNK -->
                        if (twoPane) detailMangaId = it else /* TNK <-- */ navigator.push(MangaRoute(it))
                    },
                    onContinueReadingClicked = { it: LibraryManga ->
                        scope.launch {
                            val chapter = viewModel.getNextUnreadChapter(it.manga)
                            if (chapter != null) {
                                context.startActivity(
                                    ReaderActivity.newIntent(context, chapter.mangaId, chapter.id),
                                )
                            } else {
                                snackbarHostState.showSnackbar(context.stringResource(MR.strings.no_next_chapter))
                            }
                        }
                        Unit
                    }.takeIf { state.showMangaContinueButton },
                    onToggleSelection = viewModel::toggleSelection,
                    onToggleRangeSelection = { category, manga ->
                        viewModel.toggleRangeSelection(category, manga)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onRefresh = { onClickRefresh(/* TNK --> */ state.activeCategory.takeUnless { state.showCategoryList } /* TNK <-- */) },
                    onGlobalSearchClicked = {
                        navigator.push(GlobalSearchRoute(viewModel.state.value.searchQuery ?: ""))
                    },
                    getItemCountForCategory = { state.getItemCountForCategory(it) },
                    getDisplayMode = { viewModel.getDisplayMode() },
                    getColumnsForOrientation = { viewModel.getColumnsForOrientation(it) },
                    getItemsForCategory = { state.getItemsForCategory(it) },
                    // TNK -->
                    showCategoryList = state.showCategoryList,
                    collapsedCategoryIds = if (state.groupType == LibraryGroup.BY_DEFAULT) {
                        persistedCollapsedIds
                    } else {
                        sessionCollapsedIds
                    },
                    onToggleCategoryCollapsed = { category ->
                        // Groups other than categories have made-up ids that can match a real category's
                        if (state.groupType == LibraryGroup.BY_DEFAULT) {
                            viewModel.toggleCategoryCollapsed(category.id)
                        } else {
                            sessionCollapsedIds = if (category.id in sessionCollapsedIds) {
                                sessionCollapsedIds - category.id
                            } else {
                                sessionCollapsedIds + category.id
                            }
                        }
                    },
                    getReorderAction = { category ->
                        val canReorder = state.groupType == LibraryGroup.BY_DEFAULT &&
                            !category.isSystemCategory &&
                            !category.isSmartCollection &&
                            category.sort.type == LibrarySort.Type.Manual
                        if (canReorder) {
                            { navigator.push(LibraryReorderRoute(category.id, category.name)) }
                        } else {
                            null
                        }
                    },
                    // Grouped pages aren't categories, so they have no sort of their own; smart collections share
                    // the library-wide one, which the display settings change
                    getSortAction = { category ->
                        if (state.groupType == LibraryGroup.BY_DEFAULT && !category.isSmartCollection) {
                            { viewModel.openCategorySort(category) }
                        } else {
                            null
                        }
                    },
                    // The default category has no name of its own to change
                    getRenameAction = { category ->
                        when {
                            state.groupType != LibraryGroup.BY_DEFAULT || category.isSystemCategory -> null
                            category.isSmartCollection -> viewModel::openSmartCollectionsDialog
                            else -> {
                                { viewModel.openRenameCategory(category) }
                            }
                        }
                    },
                    // TNK <--
                )
                // TNK -->
                if (twoPane) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .fillMaxHeight()
                            .width(TwoPaneDetailWidth)
                            .padding(
                                top = contentPadding.calculateTopPadding(),
                                end = contentPadding.calculateEndPadding(layoutDirection),
                                bottom = contentPadding.calculateBottomPadding(),
                            ),
                    ) {
                        VerticalDivider()
                        LibraryDetailPane(
                            item = detailManga,
                            getNextUnreadChapter = viewModel::getNextUnreadChapter,
                            onReadChapter = { chapter ->
                                context.startActivity(ReaderActivity.newIntent(context, chapter.mangaId, chapter.id))
                            },
                            onOpen = { navigator.push(MangaRoute(it)) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                // TNK <--
            }
        }
    }

    // TNK -->
    readingListMangaIds?.let { mangaIds ->
        AddToReadingListDialog(mangaIds = mangaIds, onDismissRequest = { readingListMangaIds = null })
    }
    // TNK <--

    val onDismissRequest = viewModel::closeDialog
    when (val dialog = state.dialog) {
        is LibraryViewModel.Dialog.SettingsSheet -> run {
            LibrarySettingsDialog(
                onDismissRequest = onDismissRequest,
                viewModel = settingsViewModel,
                category = state.activeCategory,
                // SY -->
                hasCategories = state.libraryData.categories.fastAny { !it.isSystemCategory },
                // SY <--
                // TNK -->
                categories = state.libraryData.categories.filterNot { it.isSystemCategory },
                // TNK <--
            )
        }
        // TNK -->
        is LibraryViewModel.Dialog.CategorySort -> {
            LibrarySettingsDialog(
                onDismissRequest = onDismissRequest,
                viewModel = settingsViewModel,
                category = dialog.category,
                hasCategories = state.libraryData.categories.fastAny { !it.isSystemCategory },
                categories = state.libraryData.categories.filterNot { it.isSystemCategory },
                initialPage = LIBRARY_SETTINGS_SORT_PAGE,
            )
        }
        is LibraryViewModel.Dialog.RenameCategory -> {
            CategoryRenameDialog(
                onDismissRequest = onDismissRequest,
                onRename = { viewModel.renameCategory(dialog.category, it) },
                categories = state.libraryData.categories.map { it.name },
                category = dialog.category.name,
            )
        }
        LibraryViewModel.Dialog.SavedSearches -> {
            val savedSearches by viewModel.savedSearches.collectAsState()
            LibrarySavedSearchesDialog(
                savedSearches = savedSearches,
                currentQuery = state.searchQuery,
                onDismissRequest = onDismissRequest,
                onLoad = viewModel::search,
                onSave = { viewModel.savedSearches.set(savedSearches + it) },
                onDelete = { viewModel.savedSearches.set(savedSearches - it) },
            )
        }
        LibraryViewModel.Dialog.SmartCollections -> {
            val smartCollections by viewModel.smartCollections.collectAsState()
            SmartCollectionsDialog(
                collections = smartCollections,
                currentQuery = state.searchQuery,
                showsInLibrary = state.groupType == LibraryGroup.BY_DEFAULT,
                onDismissRequest = onDismissRequest,
                onChange = viewModel.smartCollections::set,
            )
        }
        // TNK <--
        is LibraryViewModel.Dialog.ChangeCategory -> {
            ChangeCategoryDialog(
                initialSelection = dialog.initialSelection,
                onDismissRequest = onDismissRequest,
                onEditCategories = {
                    viewModel.clearSelection()
                    navigator.push(CategoryRoute)
                },
                onConfirm = { include, exclude ->
                    viewModel.clearSelection()
                    viewModel.setMangaCategories(dialog.manga, include, exclude)
                },
            )
        }
        is LibraryViewModel.Dialog.DeleteManga -> {
            DeleteLibraryMangaDialog(
                containsLocalManga = dialog.manga.any(Manga::isLocal),
                onDismissRequest = onDismissRequest,
                onConfirm = { deleteManga, deleteChapter ->
                    // TNK -->
                    // Deleted chapters can't come back, so undo is offered only when nothing left storage
                    val canUndo = deleteManga && !deleteChapter
                    // TNK <--
                    viewModel.removeMangas(
                        dialog.manga,
                        deleteManga,
                        deleteChapter,
                        // TNK -->
                        keepCovers = canUndo,
                        // TNK <--
                    )
                    viewModel.clearSelection()
                    // TNK -->
                    if (canUndo) {
                        scope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = context.stringResource(TNKMR.strings.manga_removed_library),
                                actionLabel = context.stringResource(TNKMR.strings.action_undo),
                                withDismissAction = true,
                                duration = SnackbarDuration.Long,
                            )
                            // shortcut: leaving the library while the snackbar shows cancels this and keeps the
                            // covers on disk; fine for now, move the timeout into the view model if it piles up
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.undoRemoveMangas(dialog.manga)
                            } else {
                                viewModel.dropKeptCovers(dialog.manga)
                            }
                        }
                    }
                    // TNK <--
                },
            )
        }
        // SY -->
        LibraryViewModel.Dialog.SyncFavoritesWarning -> {
            SyncFavoritesWarningDialog(
                onDismissRequest = onDismissRequest,
                onAccept = {
                    onDismissRequest()
                    viewModel.onAcceptSyncWarning()
                },
            )
        }

        LibraryViewModel.Dialog.SyncFavoritesConfirm -> {
            SyncFavoritesConfirmDialog(
                onDismissRequest = onDismissRequest,
                onAccept = {
                    onDismissRequest()
                    viewModel.runSync()
                },
            )
        }

        is LibraryViewModel.Dialog.RecommendationSearchSheet -> {
            RecommendationSearchBottomSheetDialog(
                selectedCount = dialog.manga.size,
                onDismissRequest = onDismissRequest,
                onSearchRequest = {
                    onDismissRequest()
                    viewModel.clearSelection()
                    viewModel.runRecommendationSearch(dialog.manga)
                },
            )
        }

        is LibraryViewModel.Dialog.MergeFinished -> {
            val navigateToMerged = {
                navigator.push(MangaRoute(dialog.mergedMangaId))
                onDismissRequest()
            }
            MergeFinishedDialog(
                onDismissRequest = navigateToMerged,
                onConfirm = { removeEntries ->
                    if (removeEntries) {
                        viewModel.removeMangas(dialog.entries, deleteFromLibrary = true, deleteChapters = false)
                    }
                    navigateToMerged()
                },
            )
        }
        // SY <--
        // TNK -->
        is LibraryViewModel.Dialog.SetTrackStatus -> {
            SetTrackStatusDialog(
                trackers = dialog.trackers,
                onDismissRequest = onDismissRequest,
                onConfirm = { tracker, status -> viewModel.setTrackStatus(dialog.tracks, tracker, status) },
            )
        }
        is LibraryViewModel.Dialog.BulkTrack -> {
            TrackerPickerDialog(
                trackers = dialog.trackers,
                onDismissRequest = onDismissRequest,
                onPick = { tracker ->
                    onDismissRequest()
                    viewModel.clearSelection()
                    navigator.push(BulkTrackRoute(dialog.mangaIds, tracker.id))
                },
            )
        }
        // TNK <--
        null -> {}
    }

    // SY -->
    SyncFavoritesProgressDialog(
        status = viewModel.favoritesSync.status.collectAsStateWithLifecycle().value,
        setStatusIdle = { viewModel.favoritesSync.status.value = FavoritesSyncStatus.Idle },
        openManga = { navigator.push(MangaRoute(it)) },
        cancelSync = { viewModel.cancelSync() },
    )

    RecommendationSearchProgressDialog(
        status = viewModel.recommendationSearch.status.collectAsStateWithLifecycle().value,
        setStatusIdle = { viewModel.recommendationSearch.status.value = SearchStatus.Idle },
        setStatusCancelling = { viewModel.recommendationSearch.status.value = SearchStatus.Cancelling },
    )
    // SY <--

    BackHandler(enabled = state.selectionMode || state.searchQuery != null /* TNK --> */ || detailManga != null /* TNK <-- */) {
        when {
            state.selectionMode -> viewModel.clearSelection()
            // TNK -->
            detailManga != null -> detailMangaId = null
            // TNK <--
            state.searchQuery != null -> viewModel.search(null)
        }
    }

    LaunchedEffect(state.selectionMode, state.dialog) {
        resultBus.sendResult(
            result = ShowBottomNavEvent(!state.selectionMode),
        )
    }

    LaunchedEffect(state.isLoading) {
        if (!state.isLoading) {
            (context as? MainActivity)?.ready = true
        }
    }
    // Lets startup be measured up to the library, not just its loading screen
    ReportDrawnWhen { !state.isLoading }

    // SY -->
    val recSearchState by viewModel.recommendationSearch.status.collectAsStateWithLifecycle()
    LaunchedEffect(recSearchState) {
        when (val current = recSearchState) {
            is SearchStatus.Finished.WithResults -> {
                navigator.push(RecommendsRoute(RecommendsArgs.MergedSourceMangas(current.results)))

                viewModel.recommendationSearch.status.value = SearchStatus.Idle
            }

            is SearchStatus.Finished.WithoutResults -> {
                context.toast(SYMR.strings.rec_no_results)
                viewModel.recommendationSearch.status.value = SearchStatus.Idle
            }

            is SearchStatus.Cancelling -> {
                viewModel.cancelRecommendationSearch()
                viewModel.recommendationSearch.status.value = SearchStatus.Idle
            }

            else -> {}
        }
    }
    // SY <--

    ResultEffect<LibrarySearchEvent> {
        viewModel.search(it.query)
    }

    ResultEffect<Unit>(resultKey = TopLevelRoute.Library.reselectEventKey) {
        viewModel.showSettingsDialog()
    }
}

data class LibrarySearchEvent(val query: String)

// TNK -->
private val TwoPaneDetailWidth = 380.dp
// TNK <--
