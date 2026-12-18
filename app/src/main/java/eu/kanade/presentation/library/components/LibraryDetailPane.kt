package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.manga.components.MangaReadingProgressPanel
import eu.kanade.tachiyomi.source.model.SManga
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.OpenInNew
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen

/**
 * Tanukiyomi-specific file
 * The right pane of the two-pane library: a summary of [item] with its reading progress, or a hint when no entry
 * is picked.
 */
@Composable
fun LibraryDetailPane(
    item: LibraryManga?,
    getNextUnreadChapter: suspend (Manga) -> Chapter?,
    onReadChapter: (Chapter) -> Unit,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (item == null) {
        EmptyScreen(stringRes = TNKMR.strings.library_two_pane_empty, modifier = modifier)
        return
    }
    val manga = item.manga
    // Keyed so the next chapter of the previous entry never shows, even for a moment, under a new one
    key(item.id) {
        val nextChapter by produceState<Chapter?>(null, item.readCount, item.totalChapters) {
            value = getNextUnreadChapter(manga)
        }
        Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MangaCover.Book(
                    data = manga.asMangaCover(),
                    contentDescription = manga.title,
                    onClick = { onOpen(manga.id) },
                    modifier = Modifier.width(112.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = manga.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    manga.author?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(statusRes(manga.status)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            manga.description?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MangaReadingProgressPanel(
                readCount = item.readCount.toInt(),
                chapterCount = item.totalChapters.toInt(),
                lastReadAt = item.lastRead,
                nextChapter = nextChapter,
                onContinueReading = { nextChapter?.let(onReadChapter) },
            )
            OutlinedButton(onClick = { onOpen(manga.id) }, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    imageVector = MaterialSymbols.AutoMirroredRounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(18.dp),
                )
                Text(text = stringResource(TNKMR.strings.library_two_pane_open))
            }
        }
    }
}

private fun statusRes(status: Long) = when (status) {
    SManga.ONGOING.toLong() -> MR.strings.ongoing
    SManga.COMPLETED.toLong() -> MR.strings.completed
    SManga.LICENSED.toLong() -> MR.strings.licensed
    SManga.PUBLISHING_FINISHED.toLong() -> MR.strings.publishing_finished
    SManga.CANCELLED.toLong() -> MR.strings.cancelled
    SManga.ON_HIATUS.toLong() -> MR.strings.on_hiatus
    else -> MR.strings.unknown
}
