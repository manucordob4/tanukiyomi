package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.browse.components.BulkSelectionToolbar
import eu.kanade.presentation.browse.components.GlobalSearchCardRow
import eu.kanade.presentation.browse.components.GlobalSearchErrorResultItem
import eu.kanade.presentation.browse.components.GlobalSearchLoadingResultItem
import eu.kanade.presentation.browse.components.GlobalSearchResultItem
import eu.kanade.presentation.browse.components.GlobalSearchToolbar
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.network.AntiBotChallengeException
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteViewModel
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchItemResult
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchViewModel
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SourceFilter
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.chapter.model.ChapterSummary
import tachiyomi.domain.manga.model.Manga
import tachiyomi.presentation.core.components.material.Scaffold

@Composable
fun GlobalSearchScreen(
    state: SearchViewModel.State,
    navigateUp: () -> Unit,
    onChangeSearchQuery: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onChangeSearchFilter: (SourceFilter) -> Unit,
    onToggleResults: () -> Unit,
    getManga: @Composable (Manga) -> State<Manga>,
    // TNK -->
    getChapterInfo: @Composable (Manga) -> State<ChapterSummary?>,
    // TNK <--
    onClickSource: (Source) -> Unit,
    onClickItem: (Manga) -> Unit,
    onLongClickItem: (Manga) -> Unit,
    // SY -->
    onCategoryFilterChange: (Long?) -> Unit = {},
    // SY <--
    // TNK -->
    bulkFavoriteViewModel: BulkFavoriteViewModel,
    // TNK <--
) {
    // TNK -->
    val bulkFavoriteState by bulkFavoriteViewModel.state.collectAsState()
    val loadedManga = {
        state.filteredItems.values
            .filterIsInstance<SearchItemResult.Success>()
            .flatMap { it.result }
    }
    // TNK <--

    Scaffold(
        topBar = { scrollBehavior ->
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
                return@Scaffold
            }
            // TNK <--
            GlobalSearchToolbar(
                searchQuery = state.searchQuery,
                progress = state.progress,
                total = state.total,
                navigateUp = navigateUp,
                onChangeSearchQuery = onChangeSearchQuery,
                onSearch = onSearch,
                hideSourceFilter = false,
                sourceFilter = state.sourceFilter,
                onChangeSearchFilter = onChangeSearchFilter,
                onlyShowHasResults = state.onlyShowHasResults,
                onToggleResults = onToggleResults,
                scrollBehavior = scrollBehavior,
                // SY -->
                categoryFilter = state.categoryFilter,
                onCategoryFilterChange = onCategoryFilterChange,
                categories = state.categories,
                // SY <--
                // TNK -->
                onBulkSelectClick = { bulkFavoriteViewModel.toggleSelectionMode(true) },
                // TNK <--
            )
        },
    ) { paddingValues ->
        GlobalSearchContent(
            items = state.filteredItems,
            contentPadding = paddingValues,
            getManga = getManga,
            // TNK -->
            getChapterInfo = getChapterInfo,
            // TNK <--
            onClickSource = onClickSource,
            onClickItem = onClickItem,
            onLongClickItem = onLongClickItem,
            // TNK -->
            selection = bulkFavoriteState.selection.keys,
            // TNK <--
        )
    }
}

@Composable
internal fun GlobalSearchContent(
    items: Map<Source, SearchItemResult>,
    contentPadding: PaddingValues,
    getManga: @Composable (Manga) -> State<Manga>,
    // TNK -->
    getChapterInfo: @Composable (Manga) -> State<ChapterSummary?>,
    // TNK <--
    onClickSource: (Source) -> Unit,
    onClickItem: (Manga) -> Unit,
    onLongClickItem: (Manga) -> Unit,
    fromSourceId: Long? = null,
    // TNK -->
    selection: Set<Long> = emptySet(),
    // TNK <--
) {
    // TNK -->
    val context = LocalContext.current
    // TNK <--
    LazyColumn(
        contentPadding = contentPadding,
    ) {
        items.forEach { (source, result) ->
            item(key = source.id) {
                GlobalSearchResultItem(
                    title = fromSourceId?.let {
                        "▶ ${source.name}".takeIf { source.id == fromSourceId }
                    } ?: source.name,
                    subtitle = LocaleHelper.getLocalizedDisplayName(source.lang),
                    onClick = { onClickSource(source) },
                    modifier = Modifier.animateItem(),
                ) {
                    when (result) {
                        SearchItemResult.Loading -> {
                            GlobalSearchLoadingResultItem()
                        }
                        is SearchItemResult.Success -> {
                            GlobalSearchCardRow(
                                titles = result.result,
                                getManga = getManga,
                                // TNK -->
                                getChapterInfo = getChapterInfo,
                                // TNK <--
                                onClick = onClickItem,
                                onLongClick = onLongClickItem,
                                // TNK -->
                                selection = selection,
                                // TNK <--
                            )
                        }
                        is SearchItemResult.Error -> {
                            // TNK -->
                            val challenge = result.throwable as? AntiBotChallengeException
                            // TNK <--
                            GlobalSearchErrorResultItem(
                                message = /* TNK --> */challenge?.let { with(context) { it.formattedMessage } }
                                    ?: /* TNK <-- */result.throwable.message,
                                // TNK -->
                                onOpenInWebView = challenge?.let {
                                    {
                                        context.startActivity(
                                            WebViewActivity.newIntent(context, it.url, source.id, source.name),
                                        )
                                    }
                                },
                                // TNK <--
                            )
                        }
                    }
                }
            }
        }
    }
}
