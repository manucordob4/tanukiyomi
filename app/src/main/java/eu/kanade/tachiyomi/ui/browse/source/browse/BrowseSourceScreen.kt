package eu.kanade.tachiyomi.ui.browse.source.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarExitDirection
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.navigation3.runtime.result.ResultEffect
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.BrowseSourceContent
import eu.kanade.presentation.browse.MissingSourceScreen
import eu.kanade.presentation.browse.components.BrowseEntryFilterDialog
import eu.kanade.presentation.browse.components.BrowseSourceToolbar
import eu.kanade.presentation.browse.components.BulkFavoriteDialogs
import eu.kanade.presentation.browse.components.BulkSelectionToolbar
import eu.kanade.presentation.browse.components.RemoveMangaDialog
import eu.kanade.presentation.browse.components.SavedSearchCreateDialog
import eu.kanade.presentation.browse.components.SavedSearchDeleteDialog
import eu.kanade.presentation.browse.components.SavedSearchRenameDialog
import eu.kanade.presentation.browse.components.SavedSearchUpdateDialog
import eu.kanade.presentation.browse.components.SourceFeedAddDialog
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.components.FloatingSearch
import eu.kanade.presentation.manga.DuplicateMangaDialog
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteViewModel
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel.Listing
import eu.kanade.tachiyomi.util.system.toast
import exh.source.isEhBasedSource
import kotlinx.coroutines.launch
import mihon.core.navigation.BrowseSourceRoute
import mihon.core.navigation.CategoryRoute
import mihon.core.navigation.LocalAssistUrl
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaDexFollowsRoute
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.SmartSearchConfig
import mihon.core.navigation.SourcePreferencesRoute
import mihon.core.navigation.WebViewRoute
import mihon.feature.migration.dialog.MigrateMangaDialog
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.CloudOff
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.Verified
import mihon.icons.materialsymbols.roundedfilled.Favorite
import mihon.presentation.core.util.collectAsLazyPagingItems
import tachiyomi.core.common.Constants
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.source.model.StubSource
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.source.local.LocalSource

@Composable
fun BrowseSourceScreen(
    sourceId: Long,
    listingQuery: String?,
    // SY -->
    filtersJson: String? = null,
    savedSearch: Long? = null,
    smartSearchConfig: SmartSearchConfig? = null,
    // SY <--
) {
    val viewModel =
        assistedMetroViewModel<BrowseSourceViewModel, BrowseSourceViewModel.Factory> {
            create(
                sourceId = sourceId,
                listingQuery = listingQuery,
                // SY -->
                filtersJson = filtersJson,
                savedSearch = savedSearch,
                // SY <--
            )
        }
    val state by viewModel.state.collectAsState()

    val navigator = LocalNavigator.current
    val setAssistUrl = LocalAssistUrl.current
    val navigateUp: () -> Unit = {
        when {
            !state.isUserQuery && state.toolbarQuery != null -> viewModel.setToolbarQuery(null)
            else -> navigator.pop()
        }
    }

    // SY -->
    val context = LocalContext.current
    // SY <--

    val source = state.source
    if (source == null) {
        LoadingScreen()
        return
    }

    if (source is StubSource) {
        MissingSourceScreen(
            source = source,
            navigateUp = navigateUp,
        )
        return
    }

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
    val snackbarHostState = remember { SnackbarHostState() }

    val onHelpClick = { uriHandler.openUri(LocalSource.HELP_URL) }
    val onWebViewClick = f@{
        val httpSource = source as? HttpSource ?: return@f
        navigator.push(
            WebViewRoute(
                url = httpSource.getHomeUrl(),
                initialTitle = httpSource.name,
                sourceId = httpSource.id,
            ),
        )
    }

    LaunchedEffect(source) {
        setAssistUrl((source as? HttpSource)?.getHomeUrl())
    }

    // TNK -->
    val bulkFavoriteViewModel = metroViewModel<BulkFavoriteViewModel>()
    val bulkFavoriteState by bulkFavoriteViewModel.state.collectAsState()
    val mangaList = viewModel.mangaPagerFlowFlow.collectAsLazyPagingItems()
    val loadedManga = { mangaList.itemSnapshotList.items.map { it.value.first } }
    val floatingToolbarScrollBehavior = FloatingToolbarDefaults.exitAlwaysScrollBehavior(
        exitDirection = FloatingToolbarExitDirection.Bottom,
    )
    // Searching from the bottom bar, in reach of the thumb, instead of the top one
    var isFloatingSearchOpen by rememberSaveable { mutableStateOf(false) }
    var showEntryFilter by rememberSaveable { mutableStateOf(false) }
    var showJumpToPage by rememberSaveable { mutableStateOf(false) }
    // EH keys its pages by gallery, the local source has a single one and a snapshot's are only how it loads
    val canJumpToPage = !source.isEhBasedSource() && source !is LocalSource && state.listing != Listing.Snapshot
    val hasSnapshot by viewModel.hasSnapshot.collectAsState()
    val hasAnchor by viewModel.hasAnchor.collectAsState()
    val onMarkAnchor: () -> Unit = {
        loadedManga().firstOrNull()?.let { first ->
            viewModel.markAnchor(first)
            scope.launch {
                snackbarHostState.showSnackbar(context.stringResource(TNKMR.strings.browse_anchor_marked, first.title))
            }
        }
    }
    val onLoadToAnchor: () -> Unit = {
        viewModel.loadToAnchor(context)
        scope.launch { snackbarHostState.showSnackbar(context.stringResource(TNKMR.strings.browse_anchor_started)) }
    }
    val onSaveSnapshot: () -> Unit = {
        val manga = loadedManga()
        viewModel.saveSnapshot(manga)
        scope.launch {
            snackbarHostState.showSnackbar(
                context.pluralStringResource(TNKMR.plurals.browse_snapshot_saved, manga.size, manga.size),
            )
        }
    }
    if (showJumpToPage) {
        JumpToPageDialog(
            onDismissRequest = { showJumpToPage = false },
            onJump = viewModel::jumpToPage,
        )
    }
    if (showEntryFilter) {
        BrowseEntryFilterDialog(
            sourcePreferences = viewModel.sourcePreferences,
            onDismissRequest = { showEntryFilter = false },
        )
    }
    // TNK <--

    Scaffold(
        /* TNK --> */ modifier = Modifier.nestedScroll(floatingToolbarScrollBehavior), /* TNK <-- */
        topBar = {
            Column(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .pointerInput(Unit) {},
            ) {
                // TNK -->
                if (bulkFavoriteState.selectionMode) {
                    BulkSelectionToolbar(
                        selectedCount = bulkFavoriteState.selection.size,
                        isRunning = bulkFavoriteState.isRunning,
                        onClickClearSelection = { bulkFavoriteViewModel.toggleSelectionMode(false) },
                        onClickAddToLibrary = { bulkFavoriteViewModel.addSelectionToLibrary() },
                        onClickDownload = bulkFavoriteViewModel::askToDownloadSelection,
                        onClickSelectAll = { bulkFavoriteViewModel.selectAll(loadedManga()) },
                        onClickInvertSelection = { bulkFavoriteViewModel.invertSelection(loadedManga()) },
                    )
                } else {
                    // TNK <--
                    BrowseSourceToolbar(
                        searchQuery = state.toolbarQuery/* TNK --> */.takeUnless { isFloatingSearchOpen } /* TNK <-- */,
                        onSearchQueryChange = viewModel::setToolbarQuery,
                        source = source,
                        displayMode = viewModel.displayMode,
                        onDisplayModeChange = { viewModel.displayMode = it },
                        navigateUp = navigateUp,
                        onWebViewClick = onWebViewClick,
                        onHelpClick = onHelpClick,
                        onSettingsClick = { navigator.push(SourcePreferencesRoute(sourceId)) },
                        onSearch = viewModel::search,
                        // TNK -->
                        onBulkSelectClick = { bulkFavoriteViewModel.toggleSelectionMode(true) },
                        onEntryFilterClick = { showEntryFilter = true },
                        onSaveSnapshotClick = onSaveSnapshot.takeIf { state.listing != Listing.Snapshot },
                        onJumpToPageClick = { showJumpToPage = true }.takeIf { canJumpToPage },
                        onMarkAnchorClick = onMarkAnchor.takeIf { state.listing == Listing.Latest },
                        onLoadToAnchorClick = onLoadToAnchor.takeIf { hasAnchor && state.listing != Listing.Snapshot },
                        onFetchDetailsClick = {
                            val count = viewModel.fetchMissingDetails(loadedManga())
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    context.pluralStringResource(TNKMR.plurals.fetching_details, count, count),
                                )
                            }
                        },
                        // TNK <--
                    )
                    // TNK -->
                }
                // TNK <--
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        // TNK -->
        floatingActionButton = {
            if (isFloatingSearchOpen) {
                FloatingSearch(
                    searchQuery = state.toolbarQuery.orEmpty(),
                    onSearchQueryChange = { query ->
                        if (query == null) isFloatingSearchOpen = false
                        viewModel.setToolbarQuery(query)
                    },
                    onLongClick = null,
                    onLongClickLabel = null,
                    onSearch = { viewModel.search(state.toolbarQuery) },
                    modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
                )
                return@Scaffold
            }
            HorizontalFloatingToolbar(
                expanded = true,
                scrollBehavior = floatingToolbarScrollBehavior,
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = MaterialTheme.padding.small),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                ) {
                    if (state.filterable) {
                        IconButton(onClick = { isFloatingSearchOpen = true }) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Search,
                                contentDescription = stringResource(MR.strings.action_search),
                            )
                        }
                    }
                    FilterChip(
                        selected = state.listing == Listing.Popular,
                        onClick = {
                            viewModel.resetFilters()
                            viewModel.setListing(Listing.Popular)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = MaterialSymbols.RoundedFilled.Favorite,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(FilterChipDefaults.IconSize),
                            )
                        },
                        label = {
                            Text(text = stringResource(MR.strings.popular))
                        },
                    )
                    if (source.supportsLatest) {
                        FilterChip(
                            selected = state.listing == Listing.Latest,
                            onClick = {
                                viewModel.resetFilters()
                                viewModel.setListing(Listing.Latest)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.Verified,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(FilterChipDefaults.IconSize),
                                )
                            },
                            label = {
                                Text(text = stringResource(MR.strings.latest))
                            },
                        )
                    }
                    // TNK -->
                    if (hasSnapshot) {
                        FilterChip(
                            selected = state.listing == Listing.Snapshot,
                            onClick = { viewModel.setListing(Listing.Snapshot) },
                            leadingIcon = {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.CloudOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                                )
                            },
                            label = { Text(text = stringResource(TNKMR.strings.label_browse_snapshot)) },
                        )
                    }
                    // TNK <--
                    if (/* SY --> */ state.filterable /* SY <-- */) {
                        FilterChip(
                            selected = state.listing is Listing.Search,
                            onClick = viewModel::openFilterSheet,
                            leadingIcon = {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.FilterList,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(FilterChipDefaults.IconSize),
                                )
                            },
                            label = {
                                // SY -->
                                Text(
                                    text = if (state.filters.isNotEmpty()) {
                                        stringResource(MR.strings.action_filter)
                                    } else {
                                        stringResource(MR.strings.action_search)
                                    },
                                )
                                // SY <--
                            },
                        )
                    }
                }
            }
        },
        floatingActionButtonPosition = FabPosition.Center,
        // TNK <--
    ) { paddingValues ->
        BrowseSourceContent(
            source = source,
            mangaList = /* TNK --> */ mangaList /* TNK <-- */,
            columns = viewModel.getColumnsPreference(LocalConfiguration.current.orientation),
            // SY -->
            ehentaiBrowseDisplayMode = viewModel.ehentaiBrowseDisplayMode,
            // SY <--
            displayMode = viewModel.displayMode,
            snackbarHostState = snackbarHostState,
            contentPadding = paddingValues,
            onWebViewClick = onWebViewClick,
            onHelpClick = { uriHandler.openUri(Constants.URL_HELP) },
            onLocalSourceHelpClick = onHelpClick,
            onMangaClick = { manga ->
                // TNK -->
                if (bulkFavoriteState.selectionMode) {
                    bulkFavoriteViewModel.toggleSelection(manga)
                    return@BrowseSourceContent
                }
                // TNK <--
                navigator.push(MangaRoute(manga.id, true, /* SY --> */smartSearchConfig/* SY <-- */))
            },
            onMangaLongClick = { manga ->
                // TNK -->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                bulkFavoriteViewModel.onLongClick(manga, { navigator.push(MangaRoute(it.id, true)) }, withMenu = true)
                // TNK <--
            },
            // TNK -->
            selection = bulkFavoriteState.selection.keys,
            // TNK <--
        )
    }

    // TNK -->
    BulkFavoriteDialogs(bulkFavoriteViewModel)
    // TNK <--

    val onDismissRequest = { viewModel.setDialog(null) }
    when (val dialog = state.dialog) {
        is BrowseSourceViewModel.Dialog.Filter -> {
            // SY -->
            val savedSearches by viewModel.savedSearches.collectAsState()
            // SY <--
            SourceFilterDialog(
                onDismissRequest = onDismissRequest,
                filters = state.filters,
                onReset = viewModel::resetFilters,
                onFilter = { viewModel.search(filters = state.filters) },
                onUpdate = viewModel::setFilters,
                // SY -->
                startExpanded = viewModel.startExpanded,
                onSave = viewModel::onSaveSearch,
                savedSearches = savedSearches,
                onSavedSearch = { search ->
                    viewModel.onSavedSearch(search) {
                        context.toast(it)
                    }
                },
                onSavedSearchRename = viewModel::onSavedSearchRename,
                onSavedSearchUpdate = viewModel::onSavedSearchUpdate,
                onSavedSearchAddToFeed = { search ->
                    viewModel.onSavedSearchAddToFeed(search) {
                        context.toast(it)
                    }
                },
                onSavedSearchDelete = viewModel::onSavedSearchDelete,
                onSavedSearchReorder = viewModel::onSavedSearchReorder,
                openMangaDexRandom = if (viewModel.sourceIsMangaDex) {
                    {
                        viewModel.onMangaDexRandom {
                            navigator.replace(
                                BrowseSourceRoute(
                                    sourceId,
                                    "id:$it",
                                ),
                            )
                        }
                    }
                } else {
                    null
                },
                openMangaDexFollows = if (viewModel.sourceIsMangaDex) {
                    {
                        navigator.replace(MangaDexFollowsRoute(sourceId))
                    }
                } else {
                    null
                },
                // SY <--
            )
        }
        is BrowseSourceViewModel.Dialog.AddDuplicateManga -> {
            DuplicateMangaDialog(
                duplicates = dialog.duplicates,
                onDismissRequest = onDismissRequest,
                onConfirm = { viewModel.addFavorite(dialog.manga) },
                onOpenManga = { navigator.push(MangaRoute(it.id)) },
                onMigrate = { viewModel.setDialog(BrowseSourceViewModel.Dialog.Migrate(dialog.manga, it)) },
            )
        }

        is BrowseSourceViewModel.Dialog.Migrate -> {
            MigrateMangaDialog(
                current = dialog.current,
                target = dialog.target,
                // Initiated from the context of [dialog.target] so we show [dialog.current].
                onClickTitle = { navigator.push(MangaRoute(dialog.current.id)) },
                onDismissRequest = onDismissRequest,
            )
        }
        is BrowseSourceViewModel.Dialog.RemoveManga -> {
            RemoveMangaDialog(
                onDismissRequest = onDismissRequest,
                onConfirm = {
                    viewModel.changeMangaFavorite(dialog.manga)
                },
                mangaToRemove = dialog.manga,
            )
        }
        is BrowseSourceViewModel.Dialog.ChangeMangaCategory -> {
            ChangeCategoryDialog(
                initialSelection = dialog.initialSelection,
                onDismissRequest = onDismissRequest,
                onEditCategories = { navigator.push(CategoryRoute) },
                onConfirm = { include, _ ->
                    viewModel.changeMangaFavorite(dialog.manga)
                    viewModel.moveMangaToCategories(dialog.manga, include)
                },
            )
        }
        // SY -->
        is BrowseSourceViewModel.Dialog.CreateSavedSearch -> SavedSearchCreateDialog(
            onDismissRequest = onDismissRequest,
            currentSavedSearches = dialog.currentSavedSearches,
            saveSearch = { name ->
                viewModel.saveSearch(name) { context.toast(it) }
            },
        )
        is BrowseSourceViewModel.Dialog.DeleteSavedSearch -> SavedSearchDeleteDialog(
            onDismissRequest = onDismissRequest,
            name = dialog.name,
            deleteSavedSearch = {
                viewModel.deleteSearch(dialog.idToDelete)
            },
        )
        is BrowseSourceViewModel.Dialog.RenameSavedSearch -> SavedSearchRenameDialog(
            onDismissRequest = onDismissRequest,
            name = dialog.name,
            renameSavedSearch = { name ->
                viewModel.renameSearch(dialog.id, name) { context.toast(it) }
            },
        )
        is BrowseSourceViewModel.Dialog.UpdateSavedSearch -> SavedSearchUpdateDialog(
            onDismissRequest = onDismissRequest,
            updateSavedSearch = {
                viewModel.updateSearch(dialog.name) { context.toast(it) }
            },
        )
        is BrowseSourceViewModel.Dialog.AddFeed -> SourceFeedAddDialog(
            onDismissRequest = onDismissRequest,
            name = dialog.name,
            addFeed = {
                viewModel.createFeed(dialog.feedId)
                onDismissRequest()
            },
        )
        // SY <--
        else -> {}
    }

    ResultEffect<BrowseSearchEvent> {
        if (it.genre) viewModel.searchGenre(it.query) else viewModel.search(it.query)
    }
}

data class BrowseSearchEvent(val query: String, val genre: Boolean = false)

// TNK -->
@Composable
private fun JumpToPageDialog(onDismissRequest: () -> Unit, onJump: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val page = text.toIntOrNull()?.takeIf { it >= 1 }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(TNKMR.strings.action_jump_to_page)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { value -> text = value.filter(Char::isDigit) },
                label = { Text(text = stringResource(TNKMR.strings.label_source_page)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(
                enabled = page != null,
                onClick = {
                    onJump(page!!)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
// TNK <--
