package eu.kanade.presentation.manga.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.tachiyomi.ui.manga.ChapterList
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import mihon.icons.materialsymbols.rounded.MoreVert
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.secondaryItemAlpha
import java.util.concurrent.ConcurrentHashMap

/**
 * Tanukiyomi-specific file
 * Heads the chapters of a volume in the chapter list, with actions on all of them.
 */
@Composable
fun VolumeHeaderListItem(
    volume: String?,
    chapterCount: Int,
    collapsed: Boolean,
    onClick: () -> Unit,
    onMarkAsReadClicked: (() -> Unit)?,
    onMarkAsUnreadClicked: (() -> Unit)?,
    onDownloadClicked: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
    ) {
        Icon(
            imageVector = if (collapsed) {
                MaterialSymbols.Rounded.KeyboardArrowDown
            } else {
                MaterialSymbols.Rounded.KeyboardArrowUp
            },
            contentDescription = null,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (volume != null) {
                    stringResource(TNKMR.strings.chapter_volume, volume)
                } else {
                    stringResource(TNKMR.strings.chapter_no_volume)
                },
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = pluralStringResource(MR.plurals.manga_num_chapters, chapterCount, chapterCount),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.secondaryItemAlpha(),
            )
        }
        Box {
            var menuOpen by remember { mutableStateOf(false) }
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.MoreVert,
                    contentDescription = stringResource(MR.strings.label_more),
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                listOfNotNull(
                    onMarkAsReadClicked?.let { stringResource(MR.strings.action_mark_as_read) to it },
                    onMarkAsUnreadClicked?.let { stringResource(MR.strings.action_mark_as_unread) to it },
                    onDownloadClicked?.let { stringResource(TNKMR.strings.action_download_volume) to it },
                ).forEach { (label, action) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            menuOpen = false
                            action()
                        },
                    )
                }
            }
        }
    }
}

/**
 * Returns the list without the chapters and missing counts of the volumes in [collapsedVolumes], keeping their headers.
 */
fun List<ChapterList>.withoutCollapsedVolumes(collapsedVolumes: Set<String>): List<ChapterList> {
    if (collapsedVolumes.isEmpty()) return this
    var isInCollapsedVolume = false
    return filter { item ->
        if (item is ChapterList.VolumeHeader) isInCollapsedVolume = item.key in collapsedVolumes
        item is ChapterList.VolumeHeader || !isInCollapsedVolume
    }
}

// shortcut: kept in memory only, so collapsed volumes reset when the app process ends; persist if that matters
private val collapsedVolumesByManga = ConcurrentHashMap<Long, Set<String>>()

/**
 * Holds the collapsed volumes of [mangaId], remembered for the app session so leaving the series keeps them.
 */
@Composable
fun rememberCollapsedVolumes(mangaId: Long): MutableState<Set<String>> {
    val collapsedVolumes = rememberSaveable(mangaId) { mutableStateOf(collapsedVolumesByManga[mangaId].orEmpty()) }
    LaunchedEffect(mangaId) {
        snapshotFlow { collapsedVolumes.value }.collect { collapsedVolumesByManga[mangaId] = it }
    }
    return collapsedVolumes
}
