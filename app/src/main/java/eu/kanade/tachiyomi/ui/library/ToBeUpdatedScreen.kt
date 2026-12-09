// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, Apache-2.0
package eu.kanade.tachiyomi.ui.library

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.manga.components.BaseMangaListItem
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.UpdateStrategy
import exh.source.LIBRARY_UPDATE_EXCLUDED_SOURCES
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_HAS_UNREAD
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_NON_COMPLETED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_NON_READ
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_OUTSIDE_RELEASE_PERIOD
import tachiyomi.domain.manga.interactor.FetchInterval
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import kotlin.time.Clock

/**
 * Tanukiyomi-specific file
 */
@Serializable
data object ToBeUpdatedRoute : NavKey

@Composable
fun ToBeUpdatedScreen() {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<ToBeUpdatedViewModel>()
    val entries by viewModel.entries.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(TNKMR.strings.label_to_be_updated),
                navigateUp = navigator::pop,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        val loadedEntries = entries
        when {
            loadedEntries == null -> LoadingScreen(Modifier.padding(contentPadding))
            loadedEntries.isEmpty() -> EmptyScreen(
                stringRes = TNKMR.strings.information_nothing_to_update,
                modifier = Modifier.padding(contentPadding),
            )
            else -> FastScrollLazyColumn(contentPadding = contentPadding) {
                items(items = loadedEntries, key = { it.id }) { manga ->
                    BaseMangaListItem(
                        manga = manga,
                        onClickItem = { navigator.push(MangaRoute(manga.id)) },
                    )
                }
            }
        }
    }
}

/**
 * Mirrors the selection a global update makes in LibraryUpdateWorker: the update categories, then the entry
 * restrictions.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class ToBeUpdatedViewModel(
    private val getLibraryManga: GetLibraryManga,
    private val libraryPreferences: LibraryPreferences,
    private val fetchInterval: FetchInterval,
) : ViewModel() {

    /** Null while loading. */
    val entries: StateFlow<List<Manga>?>
        field = MutableStateFlow<List<Manga>?>(null)

    init {
        viewModelScope.launch {
            getLibraryManga.subscribe().collectLatest { library -> entries.value = filterEntries(library) }
        }
    }

    private fun filterEntries(library: List<LibraryManga>): List<Manga> {
        val includedCategories = libraryPreferences.updateCategories.get().map { it.toLong() }.toSet()
        val excludedCategories = libraryPreferences.updateCategoriesExclude.get().map { it.toLong() }.toSet()
        val restrictions = libraryPreferences.autoUpdateMangaRestrictions.get()
        val timeZone = TimeZone.currentSystemDefault()
        val fetchWindowUpperBound = fetchInterval.getWindow(
            Clock.System.now().toLocalDateTime(timeZone).date,
            timeZone,
        ).endInclusive

        return library
            .filter {
                val included = includedCategories.isEmpty() || it.categories.intersect(includedCategories).isNotEmpty()
                val excluded = it.categories.intersect(excludedCategories).isNotEmpty()
                included && !excluded
            }
            .distinctBy { it.manga.id }
            .filterNot {
                it.manga.source in LIBRARY_UPDATE_EXCLUDED_SOURCES ||
                    (it.manga.updateStrategy == UpdateStrategy.ONLY_FETCH_ONCE && it.totalChapters > 0L) ||
                    (MANGA_NON_COMPLETED in restrictions && it.manga.status.toInt() == SManga.COMPLETED) ||
                    (MANGA_HAS_UNREAD in restrictions && it.unreadCount != 0L) ||
                    (MANGA_NON_READ in restrictions && it.totalChapters > 0L && !it.hasStarted) ||
                    (
                        MANGA_OUTSIDE_RELEASE_PERIOD in restrictions &&
                            it.manga.nextUpdate.let { next -> next != null && next > fetchWindowUpperBound }
                        )
            }
            .map { it.manga }
            .sortedBy { it.title }
    }
}
