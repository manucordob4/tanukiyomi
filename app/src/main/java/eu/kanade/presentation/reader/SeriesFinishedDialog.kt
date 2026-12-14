package eu.kanade.presentation.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.TanukiBadge
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.heavy
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.secondaryItemAlpha
import kotlin.time.Duration.Companion.milliseconds

/**
 * Tanukiyomi-specific file
 * The milestone shown when the user reaches the end of a finished entry. Still, so it suits e-ink screens.
 */
@Composable
fun SeriesFinishedDialog(
    dialog: ReaderViewModel.Dialog.SeriesFinished,
    onDismissRequest: () -> Unit,
    onOpenSeries: () -> Unit,
) {
    val context = LocalContext.current
    val totals = dialog.totals
    val figures = listOfNotNull(
        dialog.chapterCount.toString() to stringResource(TNKMR.strings.stats_chapters_read),
        // A duration under a second formats as nothing
        totals.duration.takeIf { it >= 1000 }?.let {
            it.milliseconds.toDurationString(context, fallback = "") to stringResource(TNKMR.strings.manga_stats_time_read)
        },
        totals.days.takeIf { it > 0 }?.let { it.toString() to stringResource(TNKMR.strings.stats_days_read) },
    )

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            Button(onClick = onOpenSeries) {
                Text(text = stringResource(TNKMR.strings.series_finished_open))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_close))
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    figures.forEach { (value, label) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                        ) {
                            Text(
                                text = value,
                                style = MaterialTheme.typography.headlineSmall.heavy(),
                                color = MaterialTheme.colorScheme.onSurface,
                                autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 26.sp),
                                maxLines = 1,
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                modifier = Modifier.secondaryItemAlpha(),
                            )
                        }
                    }
                }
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
