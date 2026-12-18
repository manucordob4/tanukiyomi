package eu.kanade.presentation.reader

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import eu.kanade.presentation.components.TanukiBadge
import eu.kanade.presentation.manga.components.FinishedFigures
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.heavy
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tanukiyomi-specific file
 * The milestone shown when the user reaches the end of a finished entry. Still, so it suits e-ink screens.
 */
@Composable
fun SeriesFinishedDialog(
    dialog: ReaderViewModel.Dialog.SeriesFinished,
    onDismissRequest: () -> Unit,
    onOpenSeries: () -> Unit,
    onShare: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            Button(onClick = onOpenSeries) {
                Text(text = stringResource(TNKMR.strings.series_finished_open))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onShare) {
                    Text(text = stringResource(MR.strings.action_share))
                }
                TextButton(onClick = onDismissRequest) {
                    Text(text = stringResource(MR.strings.action_close))
                }
            }
        },
        icon = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TanukiBadge(size = 72.dp)
                EndStamp()
            }
        },
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(TNKMR.strings.series_finished_caption).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.08.em,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(TNKMR.strings.series_finished_title),
                    style = MaterialTheme.typography.headlineMedium.heavy(),
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(text = finishedMessage(dialog.mangaTitle))
                FinishedFigures(chapterCount = dialog.chapterCount, totals = dialog.totals)
            }
        },
    )
}

@Composable
private fun finishedMessage(mangaTitle: String): AnnotatedString {
    val message = stringResource(TNKMR.strings.series_finished_message, mangaTitle)
    val titleStart = message.indexOf(mangaTitle)
    return buildAnnotatedString {
        append(message)
        if (titleStart >= 0) {
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), titleStart, titleStart + mangaTitle.length)
        }
    }
}

/** An ink stamp, as printed at the end of a volume. */
@Composable
private fun EndStamp() {
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .size(64.dp)
            .rotate(-12f)
            .border(3.dp, ink, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(TNKMR.strings.series_finished_stamp).uppercase(),
            style = MaterialTheme.typography.titleMedium.heavy(),
            color = ink,
        )
    }
}
