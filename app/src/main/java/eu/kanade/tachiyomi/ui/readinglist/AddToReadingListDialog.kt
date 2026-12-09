package eu.kanade.tachiyomi.ui.readinglist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.components.CategoryCreateDialog
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.readinglist.model.ReadingList
import tachiyomi.domain.readinglist.repository.ReadingListRepository
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Duration.Companion.seconds

/**
 * Tanukiyomi-specific file
 * Picks a reading list, or makes a new one, and adds [mangaIds] at its end.
 */
@Composable
fun AddToReadingListDialog(
    mangaIds: List<Long>,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel = metroViewModel<ReadingListPickerViewModel>()
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }

    val onAdded = { name: String ->
        context.toast(context.stringResource(TNKMR.strings.added_to_reading_list, name))
        onDismissRequest()
    }

    if (creating) {
        CategoryCreateDialog(
            onDismissRequest = onDismissRequest,
            onCreate = { name -> viewModel.createAndAdd(name, mangaIds) { onAdded(name) } },
            categories = emptyList(),
            title = stringResource(TNKMR.strings.action_new_reading_list),
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(TNKMR.strings.action_add_to_reading_list)) },
        text = {
            LazyColumn {
                items(items = lists, key = { it.id }) { list ->
                    ListItem(
                        modifier = Modifier.clickable { viewModel.add(list.id, mangaIds) { onAdded(list.name) } },
                        headlineContent = { Text(text = list.name) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { creating = true }) {
                Text(text = stringResource(TNKMR.strings.action_new_reading_list))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class ReadingListPickerViewModel(
    private val readingListRepository: ReadingListRepository,
) : ViewModel() {

    val lists: StateFlow<List<ReadingList>> = readingListRepository.subscribeLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds), emptyList())

    fun add(listId: Long, mangaIds: List<Long>, onAdded: () -> Unit) {
        viewModelScope.launch {
            readingListRepository.add(listId, mangaIds)
            onAdded()
        }
    }

    fun createAndAdd(name: String, mangaIds: List<Long>, onAdded: () -> Unit) {
        viewModelScope.launch {
            readingListRepository.add(readingListRepository.create(name), mangaIds)
            onAdded()
        }
    }
}
