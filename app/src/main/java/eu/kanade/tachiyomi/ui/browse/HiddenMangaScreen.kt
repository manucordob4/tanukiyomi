package eu.kanade.tachiyomi.ui.browse

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.Visibility
import tachiyomi.domain.hiddenmanga.model.HiddenManga
import tachiyomi.domain.hiddenmanga.repository.HiddenMangaRepository
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import kotlin.time.Duration.Companion.seconds

/**
 * Tanukiyomi-specific file
 */
@Serializable
data object HiddenMangaRoute : NavKey

@Composable
fun HiddenMangaScreen() {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<HiddenMangaViewModel>()
    val entries by viewModel.entries.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(TNKMR.strings.label_hidden_series),
                navigateUp = navigator::pop,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        val list = entries
        when {
            list == null -> LoadingScreen(Modifier.padding(contentPadding))
            list.isEmpty() -> EmptyScreen(
                stringRes = TNKMR.strings.information_no_hidden_series,
                modifier = Modifier.padding(contentPadding),
            )
            else -> FastScrollLazyColumn(contentPadding = contentPadding) {
                items(items = list, key = { "${it.manga.source}-${it.manga.url}" }) { entry ->
                    ListItem(
                        headlineContent = { Text(text = entry.manga.title) },
                        supportingContent = { Text(text = entry.sourceName) },
                        trailingContent = {
                            IconButton(onClick = { viewModel.unhide(entry.manga) }) {
                                Icon(
                                    imageVector = MaterialSymbols.RoundedFilled.Visibility,
                                    contentDescription = stringResource(TNKMR.strings.action_unhide_series),
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class HiddenMangaViewModel(
    private val hiddenMangaRepository: HiddenMangaRepository,
    sourceManager: SourceManager,
) : ViewModel() {

    /** Hidden entries with the name of their source, or null while loading. */
    val entries: StateFlow<List<Entry>?> = hiddenMangaRepository.subscribeAll()
        .map { hidden -> hidden.map { Entry(it, sourceManager.getOrStub(it.source).name) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds), null)

    fun unhide(manga: HiddenManga) {
        viewModelScope.launch { hiddenMangaRepository.delete(manga.source, manga.url) }
    }

    data class Entry(val manga: HiddenManga, val sourceName: String)
}
