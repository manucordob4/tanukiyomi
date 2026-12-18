package eu.kanade.presentation.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.readinglist.ReadingListRoute
import eu.kanade.tachiyomi.ui.today.ActiveReadingListViewModel
import kotlinx.coroutines.launch
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.CardShape
import tachiyomi.presentation.core.components.heavy
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tanukiyomi-specific file
 * The reading list marked active and the series to read next in it. Nothing while no list is active.
 */
@Composable
fun ActiveReadingListSection(modifier: Modifier = Modifier) {
    val viewModel = metroViewModel<ActiveReadingListViewModel>()
    val activeList by viewModel.activeList.collectAsStateWithLifecycle()
    val active = activeList ?: return
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nextIndex = active.nextIndex
    val next = nextIndex?.let(active.entries::get)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable { navigator.push(ReadingListRoute(active.list.id, active.list.name)) }
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (next != null) {
            MangaCover.Book(data = next.asMangaCover(), modifier = Modifier.width(80.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(TNKMR.strings.active_list_label).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = active.list.name,
                style = MaterialTheme.typography.titleMedium.heavy(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (next == null || nextIndex == null) {
                val message = if (active.entries.isEmpty()) {
                    TNKMR.strings.information_empty_reading_list
                } else {
                    TNKMR.strings.information_reading_list_finished
                }
                Text(
                    text = stringResource(message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }
            Text(
                text = next.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(TNKMR.strings.active_list_progress, nextIndex + 1, active.entries.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = {
                    scope.launch {
                        val chapter = viewModel.nextChapter(next)
                        if (chapter != null) {
                            context.startActivity(ReaderActivity.newIntent(context, chapter.mangaId, chapter.id))
                        } else {
                            navigator.push(MangaRoute(next.id))
                        }
                    }
                },
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Text(
                    text = stringResource(TNKMR.strings.action_continue_reading_list),
                    modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
                )
            }
        }
    }
}
