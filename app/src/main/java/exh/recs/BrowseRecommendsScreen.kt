package exh.recs

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.BrowseSourceContent
import eu.kanade.presentation.browse.components.BrowseSourceSimpleToolbar
import eu.kanade.presentation.browse.components.BulkFavoriteDialogs
import eu.kanade.presentation.browse.components.BulkSelectionToolbar
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteViewModel
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import exh.recs.batch.RankedSearchResults
import kotlinx.serialization.Serializable
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.SmartSearchConfig
import mihon.core.navigation.SourcesRoute
import mihon.presentation.core.util.collectAsLazyPagingItems
import tachiyomi.domain.manga.model.Manga
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.screens.LoadingScreen

/**
 * SY-specific file
 */
@Composable
fun BrowseRecommendsScreen(
    args: BrowseRecommendsArgs,
    isExternalSource: Boolean,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current

    val viewModel = assistedMetroViewModel<BrowseRecommendsViewModel, BrowseRecommendsViewModel.Factory> {
        create(args = args)
    }
    val state by viewModel.state.collectAsState()
    val recommendationState by viewModel.recommendationState.collectAsState()
    if (recommendationState == null) {
        LoadingScreen()
        return
    }
    val snackbarHostState = remember { SnackbarHostState() }
    // TNK -->
    val bulkFavoriteViewModel = metroViewModel<BulkFavoriteViewModel>()
    val bulkFavoriteState by bulkFavoriteViewModel.state.collectAsState()
    val mangaList = viewModel.mangaPagerFlowFlow.collectAsLazyPagingItems()
    val loadedManga = { mangaList.itemSnapshotList.items.map { it.value.first } }
    // TNK <--

    val onClickItem = { manga: Manga ->
        navigator.push(
            when (isExternalSource) {
                true -> SourcesRoute(SmartSearchConfig(manga.ogTitle))
                false -> MangaRoute(manga.id, true)
            },
        )
    }

    val onLongClickItem = { manga: Manga ->
        when (isExternalSource) {
            true -> WebViewActivity.newIntent(context, manga.url, title = manga.title).let(context::startActivity)
            false -> /* TNK --> */ bulkFavoriteViewModel.onLongClick(manga, onClickItem) /* TNK <-- */
        }
    }

    Scaffold(
        topBar = { scrollBehavior ->
            recommendationState ?: return@Scaffold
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
            val title = remember {
                val recSource = recommendationState!!
                "${recSource.name} (${recSource.category.getString(context)})"
            }

            BrowseSourceSimpleToolbar(
                navigateUp = navigator::pop,
                title = title,
                displayMode = viewModel.displayMode,
                onDisplayModeChange = { viewModel.displayMode = it },
                scrollBehavior = scrollBehavior,
                // TNK -->
                // Entries of an external source aren't in the database, so they can't be added
                onBulkSelectClick = { bulkFavoriteViewModel.toggleSelectionMode(true) }.takeUnless { isExternalSource },
                // TNK <--
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { paddingValues ->
        BrowseSourceContent(
            source = state.source,
            mangaList = /* TNK --> */ mangaList /* TNK <-- */,
            columns = viewModel.getColumnsPreference(LocalConfiguration.current.orientation),
            // SY -->
            ehentaiBrowseDisplayMode = false,
            // SY <--
            displayMode = viewModel.displayMode,
            snackbarHostState = snackbarHostState,
            contentPadding = paddingValues,
            onWebViewClick = null,
            onHelpClick = null,
            onLocalSourceHelpClick = null,
            onMangaClick = /* TNK --> */ { bulkFavoriteViewModel.onClick(it, onClickItem) } /* TNK <-- */,
            onMangaLongClick = onLongClickItem,
            // TNK -->
            selection = bulkFavoriteState.selection.keys,
            // TNK <--
        )
    }

    // TNK -->
    BulkFavoriteDialogs(bulkFavoriteViewModel)
    // TNK <--
}

@Serializable
sealed interface BrowseRecommendsArgs {
    @Serializable
    data class SingleSourceManga(
        val mangaId: Long,
        val sourceId: Long,
        val recommendationSourceName: String,
    ) : BrowseRecommendsArgs

    @Serializable
    data class MergedSourceMangas(
        val results: RankedSearchResults = RankedSearchResults("", 0, null, emptyList()),
    ) : BrowseRecommendsArgs
}

@Serializable
data class BrowseRecommendsRoute(val args: BrowseRecommendsArgs, val isExternalSource: Boolean) : NavKey
