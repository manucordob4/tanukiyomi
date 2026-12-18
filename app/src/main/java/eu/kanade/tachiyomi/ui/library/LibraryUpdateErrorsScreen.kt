// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, Jobobby04, Apache-2.0
package eu.kanade.tachiyomi.ui.library

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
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
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.BaseMangaListItem
import eu.kanade.presentation.more.settings.widget.SegmentHorizontalPadding
import eu.kanade.presentation.more.settings.widget.preferenceSegment
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.MigrationConfigRoute
import tachiyomi.domain.library.repository.LibraryUpdateErrorRepository
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.ListGroupHeader
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.ReadableWidth
import tachiyomi.presentation.core.util.plus
import kotlin.time.Duration.Companion.seconds

/**
 * Tanukiyomi-specific file
 */
@Serializable
data object LibraryUpdateErrorsRoute : NavKey

@Composable
fun LibraryUpdateErrorsScreen() {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<LibraryUpdateErrorsViewModel>()
    val errorGroups by viewModel.errorGroups.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(TNKMR.strings.label_library_update_errors),
                navigateUp = navigator::pop,
                actions = {
                    if (!errorGroups.isNullOrEmpty()) {
                        AppBarActions(
                            listOf(
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.migrate),
                                    onClick = {
                                        val mangaIds = errorGroups.orEmpty().flatMap { it.entries }.map { it.id }
                                        navigator.push(MigrationConfigRoute(mangaIds))
                                    },
                                ),
                            ),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        val groups = errorGroups
        when {
            groups == null -> LoadingScreen(Modifier.padding(contentPadding))
            groups.isEmpty() -> EmptyScreen(
                stringRes = TNKMR.strings.information_no_library_update_errors,
                modifier = Modifier.padding(contentPadding),
            )
            else -> ReadableWidth { readablePadding ->
                FastScrollLazyColumn(contentPadding = contentPadding + readablePadding) {
                    // Each error's entries form one rounded card
                    groups.forEach { group ->
                        item(key = "header-${group.message}") {
                            ListGroupHeader(
                                text = "${group.message} (${group.entries.size})",
                                modifier = Modifier.padding(horizontal = SegmentHorizontalPadding),
                            )
                        }
                        itemsIndexed(
                            items = group.entries,
                            key = { _, manga -> "${group.message}-${manga.id}" },
                        ) { index, manga ->
                            BaseMangaListItem(
                                manga = manga,
                                modifier = Modifier.preferenceSegment(index, group.entries.size),
                                onClickItem = { navigator.push(MangaRoute(manga.id)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class LibraryUpdateErrorsViewModel(
    libraryUpdateErrorRepository: LibraryUpdateErrorRepository,
    getLibraryManga: GetLibraryManga,
) : ViewModel() {

    /** Library entries whose last update failed, grouped by error, or null while loading. */
    val errorGroups: StateFlow<List<ErrorGroup>?> = combine(
        libraryUpdateErrorRepository.subscribeAll(),
        getLibraryManga.subscribe(),
    ) { errors, library ->
        // Errors of entries no longer in the library stay stored but aren't shown
        library
            .distinctBy { it.id }
            .mapNotNull { item -> errors[item.id]?.let { message -> message to item.manga } }
            .groupBy({ it.first }, { it.second })
            .map { (message, entries) -> ErrorGroup(message, entries.sortedBy { it.title }) }
            .sortedByDescending { it.entries.size }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds), null)

    data class ErrorGroup(val message: String, val entries: List<Manga>)
}
