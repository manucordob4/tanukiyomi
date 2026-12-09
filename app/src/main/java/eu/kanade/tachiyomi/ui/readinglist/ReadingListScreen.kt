package eu.kanade.tachiyomi.ui.readinglist

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import eu.kanade.domain.chapter.interactor.HideFilteredChapters
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.ReorderableMangaList
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.readinglist.repository.ReadingListRepository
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
data class ReadingListRoute(val listId: Long, val name: String) : NavKey

@Composable
fun ReadingListScreen(route: ReadingListRoute) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val viewModel = assistedMetroViewModel<ReadingListViewModel, ReadingListViewModel.Factory> {
        create(listId = route.listId)
    }
    val entries by viewModel.entries.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = route.name,
                navigateUp = navigator::pop,
                actions = {
                    if (!entries.isNullOrEmpty()) {
                        AppBarActions(
                            listOf(
                                AppBar.Action(
                                    title = stringResource(TNKMR.strings.action_continue_reading_list),
                                    icon = MaterialSymbols.RoundedFilled.PlayArrow,
                                    onClick = {
                                        scope.launch {
                                            val chapter = viewModel.nextChapter()
                                            if (chapter != null) {
                                                context.startActivity(
                                                    ReaderActivity.newIntent(context, chapter.mangaId, chapter.id),
                                                )
                                            } else {
                                                snackbarHostState.showSnackbar(
                                                    context.stringResource(TNKMR.strings.information_reading_list_finished),
                                                )
                                            }
                                        }
                                    },
                                ),
                            ),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        val list = entries
        when {
            list == null -> LoadingScreen(Modifier.padding(contentPadding))
            list.isEmpty() -> EmptyScreen(
                stringRes = TNKMR.strings.information_empty_reading_list,
                modifier = Modifier.padding(contentPadding),
            )
            else -> ReorderableMangaList(
                entries = list,
                contentPadding = contentPadding,
                onReorder = viewModel::reorder,
                onClick = { navigator.push(MangaRoute(it.id)) },
                onRemove = viewModel::remove,
            )
        }
    }
}

@AssistedInject
class ReadingListViewModel(
    @Assisted private val listId: Long,
    private val readingListRepository: ReadingListRepository,
    private val getNextChapters: GetNextChapters,
    private val hideFilteredChapters: HideFilteredChapters,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(listId: Long): ReadingListViewModel
    }

    /** The list's entries in order, or null while loading. */
    val entries: StateFlow<List<Manga>?> = readingListRepository.subscribeEntries(listId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds), null)

    fun reorder(orderedMangaIds: List<Long>) {
        viewModelScope.launch { readingListRepository.reorder(listId, orderedMangaIds) }
    }

    fun remove(manga: Manga) {
        viewModelScope.launch { readingListRepository.remove(listId, manga.id) }
    }

    /** The next unread chapter of the first entry that still has one. */
    suspend fun nextChapter(): Chapter? {
        return entries.value.orEmpty().firstNotNullOfOrNull { manga ->
            getNextChapters.await(manga.id, onlyUnread = true, chapterFilter = hideFilteredChapters).firstOrNull()
        }
    }
}
