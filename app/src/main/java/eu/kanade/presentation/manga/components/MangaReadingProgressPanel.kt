package eu.kanade.presentation.manga.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.relativeTimeSpanString
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.LocalPaperColors
import tachiyomi.presentation.core.components.PaperPanel
import tachiyomi.presentation.core.components.heavy
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 * How far the entry is read, with the button that starts or resumes [nextChapter].
 */
@Composable
fun MangaReadingProgressPanel(
    readCount: Int,
    chapterCount: Int,
    lastReadAt: Instant?,
    nextChapter: Chapter?,
    onContinueReading: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PaperPanel(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (chapterCount == 0) {
                Text(text = stringResource(MR.strings.no_chapters_error), style = MaterialTheme.typography.titleMedium)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = readCount.toString(),
                        style = MaterialTheme.typography.displayMedium.heavy(),
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(
                        text = pluralStringResource(
                            TNKMR.plurals.manga_progress_of_chapters,
                            count = chapterCount,
                            chapterCount,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
                ProgressBar(fraction = readCount.toFloat() / chapterCount)
                val leftCount = chapterCount - readCount
                val details = listOfNotNull(
                    pluralStringResource(TNKMR.plurals.manga_chapters_left, count = leftCount, leftCount),
                    lastReadAt?.let {
                        // The relative time comes capitalised, and here it sits mid-sentence
                        val relativeTime = relativeTimeSpanString(it.toEpochMilliseconds()).replaceFirstChar(Char::lowercase)
                        stringResource(TNKMR.strings.manga_last_read, relativeTime)
                    },
                )
                Text(text = details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
            }
            if (nextChapter != null) {
                ContinueButton(chapter = nextChapter, resume = readCount > 0, onClick = onContinueReading)
            }
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(LocalContentColor.current.copy(alpha = 0.15f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .clip(CircleShape)
                .background(LocalPaperColors.current.accent),
        )
    }
}

@Composable
private fun ContinueButton(chapter: Chapter, resume: Boolean, onClick: () -> Unit) {
    val paperColors = LocalPaperColors.current
    // Sources report an unknown chapter number as -1
    val chapterLabel = if (chapter.chapterNumber >= 0) formatChapterNumber(chapter.chapterNumber) else chapter.name
    // Same rule as the read button on phones, so the two never disagree
    val text = stringResource(
        if (resume) TNKMR.strings.action_resume_chapter else TNKMR.strings.action_start_chapter,
        chapterLabel,
    )
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = paperColors.button, contentColor = paperColors.onButton),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) {
        Icon(
            imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
            contentDescription = null,
            modifier = Modifier
                .padding(end = 8.dp)
                .size(20.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
