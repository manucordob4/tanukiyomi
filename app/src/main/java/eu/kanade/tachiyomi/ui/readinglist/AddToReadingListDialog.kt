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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.components.CategoryCreateDialog
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource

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
    val scope = rememberCoroutineScope()
    val viewModel = metroViewModel<ReadingListsViewModel>()
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    var creating by rememberSaveable { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }

    // The write runs in the view model so it outlives a rotation; only the toast is tied to this composition.
    fun add(name: String, write: () -> Job) {
        if (adding) return
        adding = true
        scope.launch {
            write().join()
            context.toast(context.stringResource(TNKMR.strings.added_to_reading_list, name))
            onDismissRequest()
        }
    }

    if (creating) {
        CategoryCreateDialog(
            // It dismisses itself right after onCreate, which would cancel the toast; add() dismisses once done
            onDismissRequest = { if (!adding) onDismissRequest() },
            onCreate = { name -> add(name) { viewModel.createAndAdd(name, mangaIds) } },
            categories = emptyList(),
            title = stringResource(TNKMR.strings.action_new_reading_list),
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(TNKMR.strings.action_add_to_reading_list)) },
        text = {
            val loaded = lists
            if (loaded?.isEmpty() == true) {
                Text(text = stringResource(TNKMR.strings.information_no_reading_lists))
            } else {
                LazyColumn {
                    items(items = loaded.orEmpty(), key = { it.id }) { list ->
                        ListItem(
                            modifier = Modifier.clickable(enabled = !adding) {
                                add(list.name) { viewModel.add(list.id, mangaIds) }
                            },
                            headlineContent = { Text(text = list.name) },
                        )
                    }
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
