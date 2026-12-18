package eu.kanade.presentation.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.today.UpcomingWeekViewModel
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.UpcomingRoute
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tanukiyomi-specific file
 * The library entries expected in the next seven days, labelled by day. Nothing while none is expected.
 */
@Composable
fun UpcomingWeekSection() {
    val viewModel = metroViewModel<UpcomingWeekViewModel>()
    val upcoming by viewModel.upcoming.collectAsStateWithLifecycle()
    if (upcoming.isEmpty()) return
    val navigator = LocalNavigator.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(TNKMR.strings.upcoming_week_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { navigator.push(UpcomingRoute) }) {
                Text(stringResource(TNKMR.strings.action_see_all))
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(upcoming, key = { _, (_, manga) -> manga.id }) { index, (day, manga) ->
                Column(
                    modifier = Modifier
                        .width(UpcomingCoverWidth)
                        .clickable { navigator.push(MangaRoute(manga.id)) },
                ) {
                    // Only the first entry of each day names it; the others keep its line so the covers align
                    val firstOfDay = index == 0 || upcoming[index - 1].first != day
                    Text(
                        text = if (firstOfDay) relativeDateText(day) else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    )
                    MangaCover.Book(
                        data = manga.asMangaCover(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = manga.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

private val UpcomingCoverWidth = 96.dp
