package eu.kanade.tachiyomi.ui.browse.feed

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.FeedAddDialog
import eu.kanade.presentation.browse.FeedAddSearchDialog
import eu.kanade.presentation.browse.FeedDeleteConfirmDialog
import eu.kanade.presentation.browse.FeedOrderScreen
import eu.kanade.presentation.browse.FeedScreen
import eu.kanade.presentation.browse.components.BulkFavoriteDialogs
import eu.kanade.presentation.browse.components.BulkSelectionToolbar
import eu.kanade.presentation.browse.components.bulkSelectAction
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import mihon.core.navigation.BrowseSourceRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Sort
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Close
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.interactor.GetRemoteManga
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * SY-specific file
 */
@Composable
fun feedTab(viewModel: FeedViewModel): TabContent {
    val navigator = LocalNavigator.current
    val state by viewModel.state.collectAsState()
    // TNK -->
    val bulkFavoriteViewModel = metroViewModel<BulkFavoriteViewModel>()
    val bulkFavoriteState by bulkFavoriteViewModel.state.collectAsState()
    val openManga: (Manga) -> Unit = { navigator.push(MangaRoute(it.id, true)) }
    val loadedManga = { state.items.orEmpty().flatMap { it.results.orEmpty() } }
    val selectionToolbar: @Composable () -> Unit = {
        BulkSelectionToolbar(
            selectedCount = bulkFavoriteState.selection.size,
            isRunning = bulkFavoriteState.isRunning,
            onClickClearSelection = { bulkFavoriteViewModel.toggleSelectionMode(false) },
            onClickAddToLibrary = { bulkFavoriteViewModel.addSelectionToLibrary() },
            onClickDownload = bulkFavoriteViewModel::askToDownloadSelection,
            onClickSelectAll = { bulkFavoriteViewModel.selectAll(loadedManga()) },
            onClickInvertSelection = { bulkFavoriteViewModel.invertSelection(loadedManga()) },
        )
    }
    // TNK <--

    return TabContent(
        titleRes = SYMR.strings.feed,
        // TNK -->
        topBar = selectionToolbar.takeIf { bulkFavoriteState.selectionMode },
        // TNK <--
        actions = if (state.showingFeedOrderScreen) {
            listOf(
                AppBar.Action(
                    title = stringResource(SYMR.strings.action_sort_feed),
                    icon = MaterialSymbols.Rounded.Close,
                    iconTint = MaterialTheme.colorScheme.primary,
                    onClick = { viewModel.setShowingFeedOrderScreen(false) },
                ),
            )
        } else {
            listOf(
                AppBar.Action(
                    title = stringResource(MR.strings.action_add),
                    icon = MaterialSymbols.Rounded.Add,
                    onClick = {
                        viewModel.openAddDialog()
                    },
                ),
                AppBar.Action(
                    title = stringResource(SYMR.strings.action_sort_feed),
                    icon = MaterialSymbols.AutoMirroredRounded.Sort,
                    onClick = { viewModel.setShowingFeedOrderScreen(true) },
                ),
                // TNK -->
                bulkSelectAction { bulkFavoriteViewModel.toggleSelectionMode(true) },
                // TNK <--
            )
        },
        content = { contentPadding, snackbarHostState ->
            BackHandler(enabled = state.showingFeedOrderScreen) {
                viewModel.setShowingFeedOrderScreen(false)
            }
            Crossfade(
                targetState = state.showingFeedOrderScreen,
                label = "feed_order_crossfade",
            ) { showOrder ->
                if (showOrder) {
                    FeedOrderScreen(
                        state = state,
                        onClickDelete = viewModel::openDeleteDialog,
                        onChangeOrder = viewModel::changeOrder,
                    )
                } else {
                    FeedScreen(
                        state = state,
                        contentPadding = contentPadding,
                        onClickSavedSearch = { savedSearch, source ->
                            viewModel.sourcePreferences.lastUsedSource.set(savedSearch.source)
                            navigator.push(
                                BrowseSourceRoute(
                                    source.id,
                                    listingQuery = null,
                                    savedSearch = savedSearch.id,
                                ),
                            )
                        },
                        onClickSource = { source ->
                            viewModel.sourcePreferences.lastUsedSource.set(source.id)
                            navigator.push(
                                BrowseSourceRoute(
                                    source.id,
                                    // TNK -->
                                    if (source.supportsLatest) GetRemoteManga.QUERY_LATEST else GetRemoteManga.QUERY_POPULAR,
                                    // TNK <--
                                ),
                            )
                        },
                        onClickDelete = viewModel::openDeleteDialog,
                        // TNK -->
                        onClickManga = { bulkFavoriteViewModel.onClick(it, openManga) },
                        onLongClickManga = { bulkFavoriteViewModel.onLongClick(it, openManga, withMenu = true) },
                        selection = bulkFavoriteState.selection.keys,
                        // TNK <--
                        onRefresh = viewModel::init,
                        getMangaState = { manga -> viewModel.getManga(initialManga = manga) },
                    )
                }
            }

            state.dialog?.let { dialog ->
                when (dialog) {
                    is FeedViewModel.Dialog.AddFeed -> {
                        FeedAddDialog(
                            sources = dialog.options,
                            onDismiss = viewModel::dismissDialog,
                            onClickAdd = {
                                if (it != null) {
                                    viewModel.openAddSearchDialog(it)
                                }
                                viewModel.dismissDialog()
                            },
                        )
                    }
                    is FeedViewModel.Dialog.AddFeedSearch -> {
                        FeedAddSearchDialog(
                            source = dialog.source,
                            savedSearches = dialog.options,
                            onDismiss = viewModel::dismissDialog,
                            onClickAdd = { source, savedSearch ->
                                viewModel.createFeed(source, savedSearch)
                                viewModel.dismissDialog()
                            },
                        )
                    }
                    is FeedViewModel.Dialog.DeleteFeed -> {
                        FeedDeleteConfirmDialog(
                            feed = dialog.feed,
                            onDismiss = viewModel::dismissDialog,
                            onClickDeleteConfirm = {
                                viewModel.deleteFeed(it)
                                viewModel.dismissDialog()
                            },
                        )
                    }
                }
            }

            // TNK -->
            BulkFavoriteDialogs(bulkFavoriteViewModel)
            // TNK <--

            val internalErrString = stringResource(MR.strings.internal_error)
            val tooManyFeedsString = stringResource(/* TNK --> */ TNKMR /* TNK <-- */.strings.tnk_too_many_in_feed)
            LaunchedEffect(Unit) {
                viewModel.events.collectLatest { event ->
                    when (event) {
                        FeedViewModel.Event.FailedFetchingSources -> {
                            launch { snackbarHostState.showSnackbar(internalErrString) }
                        }
                        FeedViewModel.Event.TooManyFeeds -> {
                            launch { snackbarHostState.showSnackbar(tooManyFeedsString) }
                        }
                    }
                }
            }
        },
    )
}
