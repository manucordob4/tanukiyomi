package eu.kanade.presentation.manga.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.DragHandle
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tanukiyomi-specific file
 * Entries the user drags into order by their handle, with an optional remove button.
 */
@Composable
fun ReorderableMangaList(
    entries: List<Manga>,
    contentPadding: PaddingValues,
    onReorder: (orderedMangaIds: List<Long>) -> Unit,
    onClick: (Manga) -> Unit,
    onRemove: ((Manga) -> Unit)? = null,
) {
    val lazyListState = rememberLazyListState()
    val entriesState = remember { entries.toMutableStateList() }
    var shownEntries by remember { mutableStateOf(entries) }
    val currentEntries by rememberUpdatedState(entries)
    val reorderableState = rememberReorderableLazyListState(lazyListState, contentPadding) { from, to ->
        entriesState.add(to.index, entriesState.removeAt(from.index))
    }

    // Changes that arrive mid-drag are applied once it ends. Comparing with the last applied entries keeps a drop
    // from snapping back to the old order before the saved one comes in.
    LaunchedEffect(entries, reorderableState.isAnyItemDragging) {
        if (!reorderableState.isAnyItemDragging && entries != shownEntries) {
            entriesState.clear()
            entriesState.addAll(entries)
            shownEntries = entries
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = lazyListState,
        contentPadding = contentPadding,
    ) {
        items(items = entriesState, key = { it.id }) { manga ->
            ReorderableItem(reorderableState, manga.id) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clickable { onClick(manga) }
                        .padding(end = MaterialTheme.padding.small),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.DragHandle,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(MaterialTheme.padding.medium)
                            // Saved on drop, since every write changes the entries' sync versions
                            .draggableHandle(
                                onDragStopped = {
                                    val orderedIds = entriesState.map { it.id }
                                    if (orderedIds != currentEntries.map { it.id }) onReorder(orderedIds)
                                },
                            ),
                    )
                    MangaCover.Book(
                        data = manga.asMangaCover(),
                        modifier = Modifier.padding(vertical = MaterialTheme.padding.small),
                    )
                    Text(
                        text = manga.title,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (onRemove != null) {
                        IconButton(onClick = { onRemove(manga) }) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Close,
                                contentDescription = stringResource(MR.strings.action_remove),
                            )
                        }
                    }
                }
            }
        }
    }
}
