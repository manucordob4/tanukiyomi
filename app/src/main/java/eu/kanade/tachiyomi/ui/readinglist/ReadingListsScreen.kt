package eu.kanade.tachiyomi.ui.readinglist

import android.os.Parcelable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import eu.kanade.presentation.category.components.CategoryCreateDialog
import eu.kanade.presentation.category.components.CategoryDeleteDialog
import eu.kanade.presentation.category.components.CategoryRenameDialog
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Edit
import tachiyomi.domain.readinglist.model.ReadingList
import tachiyomi.domain.readinglist.repository.ReadingListRepository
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
data object ReadingListsRoute : NavKey

private sealed interface ListDialog : Parcelable {
    @Parcelize
    data object Create : ListDialog

    @Parcelize
    data class Rename(val listId: Long, val name: String) : ListDialog

    @Parcelize
    data class Delete(val listId: Long, val name: String) : ListDialog
}

@Composable
fun ReadingListsScreen() {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<ReadingListsViewModel>()
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    var dialog by rememberSaveable { mutableStateOf<ListDialog?>(null) }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(TNKMR.strings.label_reading_lists),
                navigateUp = navigator::pop,
                actions = {
                    AppBarActions(
                        listOf(
                            AppBar.Action(
                                title = stringResource(TNKMR.strings.action_new_reading_list),
                                icon = MaterialSymbols.Rounded.Add,
                                onClick = { dialog = ListDialog.Create },
                            ),
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        val loaded = lists
        when {
            loaded == null -> LoadingScreen(Modifier.padding(contentPadding))
            loaded.isEmpty() -> EmptyScreen(
                stringRes = TNKMR.strings.information_no_reading_lists,
                modifier = Modifier.padding(contentPadding),
            )
            else -> FastScrollLazyColumn(contentPadding = contentPadding) {
                items(items = loaded, key = { it.id }) { list ->
                    ListItem(
                        modifier = Modifier.clickable { navigator.push(ReadingListRoute(list.id, list.name)) },
                        headlineContent = { Text(text = list.name) },
                        supportingContent = { Text(text = list.entryCount.toString()) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { dialog = ListDialog.Rename(list.id, list.name) }) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.Edit,
                                        contentDescription = stringResource(TNKMR.strings.action_rename_reading_list),
                                    )
                                }
                                IconButton(onClick = { dialog = ListDialog.Delete(list.id, list.name) }) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.Delete,
                                        contentDescription = stringResource(TNKMR.strings.action_delete_reading_list),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    val onDismissRequest = { dialog = null }
    when (val current = dialog) {
        null -> {}
        ListDialog.Create -> CategoryCreateDialog(
            onDismissRequest = onDismissRequest,
            onCreate = viewModel::create,
            // Lists may share a name
            categories = emptyList(),
            title = stringResource(TNKMR.strings.action_new_reading_list),
        )
        is ListDialog.Rename -> CategoryRenameDialog(
            onDismissRequest = onDismissRequest,
            onRename = { viewModel.rename(current.listId, it) },
            categories = emptyList(),
            category = current.name,
            title = stringResource(TNKMR.strings.action_rename_reading_list),
        )
        is ListDialog.Delete -> CategoryDeleteDialog(
            onDismissRequest = onDismissRequest,
            onDelete = { viewModel.delete(current.listId) },
            title = stringResource(TNKMR.strings.action_delete_reading_list),
            text = stringResource(TNKMR.strings.delete_reading_list_confirmation, current.name),
        )
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class ReadingListsViewModel(
    private val readingListRepository: ReadingListRepository,
) : ViewModel() {

    /** The lists, or null while loading. */
    val lists: StateFlow<List<ReadingList>?> = readingListRepository.subscribeLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds), null)

    fun create(name: String) {
        viewModelScope.launch { readingListRepository.create(name) }
    }

    fun rename(listId: Long, name: String) {
        viewModelScope.launch { readingListRepository.rename(listId, name) }
    }

    fun delete(listId: Long) {
        viewModelScope.launch { readingListRepository.delete(listId) }
    }

    fun add(listId: Long, mangaIds: List<Long>): Job {
        return viewModelScope.launch { readingListRepository.add(listId, mangaIds) }
    }

    fun createAndAdd(name: String, mangaIds: List<Long>): Job {
        return viewModelScope.launch { readingListRepository.add(readingListRepository.create(name), mangaIds) }
    }
}
