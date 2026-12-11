package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.GlobalSearchScreen
import eu.kanade.presentation.browse.components.BulkFavoriteDialogs
import eu.kanade.tachiyomi.ui.browse.BulkFavoriteViewModel
import mihon.core.navigation.BrowseSourceRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.domain.manga.model.Manga
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun GlobalSearchScreen(
    searchQuery: String,
    extensionFilter: String?,
    // SY -->
    categoryId: Long? = null,
    // SY <--
) {
    val navigator = LocalNavigator.current

    val viewModel =
        assistedMetroViewModel<GlobalSearchViewModel, GlobalSearchViewModel.Factory> {
            // SY -->
            create(initialQuery = searchQuery, initialExtensionFilter = extensionFilter, initialCategoryId = categoryId)
            // SY <--
        }
    val state by viewModel.state.collectAsState()
    // TNK -->
    val bulkFavoriteViewModel = metroViewModel<BulkFavoriteViewModel>()
    val openManga: (Manga) -> Unit = { navigator.push(MangaRoute(it.id, true)) }
    // TNK <--
    var showSingleLoadingScreen by remember {
        mutableStateOf(searchQuery.isNotEmpty() && !extensionFilter.isNullOrEmpty() && state.total == 1)
    }

    if (showSingleLoadingScreen) {
        LoadingScreen()

        LaunchedEffect(state.items) {
            when (val result = state.items.values.singleOrNull()) {
                SearchItemResult.Loading -> return@LaunchedEffect
                is SearchItemResult.Success -> {
                    val manga = result.result.singleOrNull()
                    if (manga != null) {
                        navigator.replace(MangaRoute(manga.id, true))
                    } else {
                        // Backoff to result screen
                        showSingleLoadingScreen = false
                    }
                }
                else -> showSingleLoadingScreen = false
            }
        }
    } else {
        GlobalSearchScreen(
            state = state,
            navigateUp = navigator::pop,
            onChangeSearchQuery = viewModel::updateSearchQuery,
            onSearch = { viewModel.search() },
            getManga = { viewModel.getManga(it) },
            // TNK -->
            getChapterInfo = { viewModel.getChapterInfo(it) },
            // TNK <--
            // TNK -->
            onChangeSearchFilter = viewModel::selectSourceFilter,
            // TNK <--
            onToggleResults = viewModel::toggleFilterResults,
            onClickSource = {
                navigator.push(BrowseSourceRoute(it.id, state.searchQuery))
            },
            // TNK -->
            onClickItem = { bulkFavoriteViewModel.onClick(it, openManga) },
            onLongClickItem = { bulkFavoriteViewModel.onLongClick(it, openManga, withMenu = true) },
            // TNK <--
            // SY -->
            onCategoryFilterChange = viewModel::setCategoryFilter,
            // SY <--
            // TNK -->
            bulkFavoriteViewModel = bulkFavoriteViewModel,
            // TNK <--
        )

        // TNK -->
        BulkFavoriteDialogs(bulkFavoriteViewModel)
        // TNK <--
    }
}
