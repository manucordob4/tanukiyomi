package eu.kanade.tachiyomi.ui.library

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.manga.components.ReorderableMangaList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.domain.category.repository.MangaPositionRepository
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import kotlin.time.Duration.Companion.seconds

/**
 * Tanukiyomi-specific file
 */
@Serializable
data class LibraryReorderRoute(val categoryId: Long, val categoryName: String) : NavKey

/**
 * A list of its own instead of dragging in the library grid, where a long press already selects and a
 * horizontal drag already changes category.
 */
@Composable
fun LibraryReorderScreen(route: LibraryReorderRoute) {
    val navigator = LocalNavigator.current
    val viewModel = assistedMetroViewModel<LibraryReorderViewModel, LibraryReorderViewModel.Factory> {
        create(categoryId = route.categoryId)
    }
    val entries by viewModel.entries.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(TNKMR.strings.action_reorder),
                subtitle = route.categoryName,
                navigateUp = navigator::pop,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        val list = entries
        when {
            list == null -> LoadingScreen(Modifier.padding(contentPadding))
            list.isEmpty() -> EmptyScreen(
                stringRes = MR.strings.information_no_manga_category,
                modifier = Modifier.padding(contentPadding),
            )
            else -> ReorderableMangaList(
                entries = list,
                contentPadding = contentPadding,
                onReorder = viewModel::reorder,
                onClick = { navigator.push(MangaRoute(it.id)) },
            )
        }
    }
}

@AssistedInject
class LibraryReorderViewModel(
    @Assisted private val categoryId: Long,
    getLibraryManga: GetLibraryManga,
    private val mangaPositionRepository: MangaPositionRepository,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(categoryId: Long): LibraryReorderViewModel
    }

    /** The category's entries in their manual order, or null while loading. */
    val entries: StateFlow<List<Manga>?> = combine(
        getLibraryManga.subscribe(),
        mangaPositionRepository.getAllAsFlow(),
    ) { library, positions ->
        val categoryPositions = positions[categoryId].orEmpty()
        library
            .filter { categoryId in it.categories }
            .map { it.manga }
            .sortedWith(compareBy({ categoryPositions[it.id] ?: Long.MAX_VALUE }, { it.favoriteAt }))
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds), null)

    fun reorder(orderedMangaIds: List<Long>) {
        viewModelScope.launch { mangaPositionRepository.reorder(categoryId, orderedMangaIds) }
    }
}
