package eu.kanade.tachiyomi.ui.readinglist

import android.os.Parcelable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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
import eu.kanade.presentation.components.ExpressiveAppBar
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.more.settings.widget.preferenceSegment
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Edit
import mihon.icons.materialsymbols.rounded.FormatListNumbered
import mihon.icons.materialsymbols.rounded.Keep
import mihon.icons.materialsymbols.roundedfilled.Keep
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.readinglist.model.ReadingList
import tachiyomi.domain.readinglist.repository.ReadingListRepository
import tachiyomi.domain.readinglist.service.ReadingListPreferences
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.ReadableWidth
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.plus
import kotlin.time.Duration.Companion.seconds
import tachiyomi.domain.manga.model.MangaCover as MangaCoverData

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
    val covers by viewModel.covers.collectAsStateWithLifecycle()
    val activeListUid by viewModel.activeListUid.collectAsState()
    var dialog by rememberSaveable { mutableStateOf<ListDialog?>(null) }

    Scaffold(
        topBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(),
        topBar = { scrollBehavior ->
            ExpressiveAppBar(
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
                actions = listOf(
                    EmptyScreenAction(
                        stringRes = TNKMR.strings.action_new_reading_list,
                        icon = MaterialSymbols.Rounded.Add,
                        onClick = { dialog = ListDialog.Create },
                    ),
                ),
            )
            else -> ReadableWidth { readablePadding ->
                FastScrollLazyColumn(contentPadding = contentPadding + readablePadding) {
                    itemsIndexed(items = loaded, key = { _, list -> list.id }) { index, list ->
                        ListItem(
                            modifier = Modifier
                                .preferenceSegment(index, loaded.size)
                                .clickable { navigator.push(ReadingListRoute(list.id, list.name)) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            leadingContent = { CoverCollage(covers[list.id].orEmpty()) },
                            headlineContent = { Text(text = list.name) },
                            supportingContent = { Text(text = list.entryCount.toString()) },
                            trailingContent = {
                                Row {
                                    val active = list.uid == activeListUid
                                    IconButton(onClick = { viewModel.setActive(list.uid, !active) }) {
                                        Icon(
                                            imageVector = if (active) {
                                                MaterialSymbols.RoundedFilled.Keep
                                            } else {
                                                MaterialSymbols.Rounded.Keep
                                            },
                                            contentDescription = stringResource(
                                                if (active) TNKMR.strings.active_list_unset else TNKMR.strings.active_list_set,
                                            ),
                                            tint = if (active) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                                        )
                                    }
                                    IconButton(onClick = { dialog = ListDialog.Rename(list.id, list.name) }) {
                                        Icon(
                                            imageVector = MaterialSymbols.Rounded.Edit,
                                            contentDescription = stringResource(
                                                TNKMR.strings.action_rename_reading_list,
                                            ),
                                        )
                                    }
                                    IconButton(onClick = { dialog = ListDialog.Delete(list.id, list.name) }) {
                                        Icon(
                                            imageVector = MaterialSymbols.Rounded.Delete,
                                            contentDescription = stringResource(
                                                TNKMR.strings.action_delete_reading_list,
                                            ),
                                        )
                                    }
                                }
                            },
                        )
                    }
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

/** The first covers of a list fanned out, or the lists icon while it has none. */
@Composable
private fun CoverCollage(covers: List<MangaCoverData>) {
    Box(modifier = Modifier.size(width = CollageWidth, height = CollageHeight)) {
        if (covers.isEmpty()) {
            Box(
                modifier = Modifier
                    .size(width = CollageCoverWidth, height = CollageHeight)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.FormatListNumbered,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // The first cover is drawn last so it sits on top
        covers.withIndex().reversed().forEach { (index, cover) ->
            MangaCover.Book(
                data = cover,
                modifier = Modifier
                    .offset(x = CollageStep * index)
                    .height(CollageHeight),
                shape = MaterialTheme.shapes.small,
            )
        }
    }
}

private const val COLLAGE_COVERS = 3
private val CollageHeight = 60.dp
private val CollageCoverWidth = 40.dp
private val CollageStep = 14.dp
private val CollageWidth = CollageCoverWidth + CollageStep * (COLLAGE_COVERS - 1)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class ReadingListsViewModel(
    private val readingListRepository: ReadingListRepository,
    readingListPreferences: ReadingListPreferences,
) : ViewModel() {

    val activeListUid = readingListPreferences.activeListUid

    fun setActive(uid: Long, active: Boolean) {
        activeListUid.set(if (active) uid else ReadingListPreferences.NO_ACTIVE_LIST)
    }

    /** The lists, or null while loading. */
    val lists: StateFlow<List<ReadingList>?> = readingListRepository.subscribeLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds), null)

    /** The first covers of each list by its id, only queried while the lists screen shows them. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val covers: StateFlow<Map<Long, List<MangaCoverData>>> = readingListRepository.subscribeLists()
        .map { lists -> lists.map { it.id } }
        .distinctUntilChanged()
        .flatMapLatest { listIds ->
            if (listIds.isEmpty()) return@flatMapLatest flowOf(emptyMap())
            val coverFlows = listIds.map { listId ->
                readingListRepository.subscribeEntries(listId)
                    .map { entries -> listId to entries.take(COLLAGE_COVERS).map { it.asMangaCover() } }
            }
            combine(coverFlows) { it.toMap() }
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds), emptyMap())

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
