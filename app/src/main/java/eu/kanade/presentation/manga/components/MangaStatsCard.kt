package eu.kanade.presentation.manga.components

import android.icu.text.CompactDecimalFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.util.toDurationString
import mihon.app.di.appGraph
import tachiyomi.domain.history.model.MangaReadingTotals
import tachiyomi.domain.track.model.MangaCommunityStats
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.heavy
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.secondaryItemAlpha
import java.text.NumberFormat
import kotlin.time.Duration.Companion.milliseconds

/**
 * Tanukiyomi-specific file
 * How the tracker's community rates the entry and how much the user has read it. A row without figures is left
 * out, and the card with it when both are.
 */
@Composable
fun MangaStatsCard(
    communityStats: MangaCommunityStats?,
    readingTotals: MangaReadingTotals?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val accent = MaterialTheme.colorScheme.primary
    val scoreFormat = remember(locale) {
        NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 2
        }
    }
    val rankFormat = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val membersFormat = remember(locale) {
        CompactDecimalFormat.getInstance(locale, CompactDecimalFormat.CompactStyle.SHORT)
    }

    val communityFigures = communityStats?.let { stats ->
        listOfNotNull(
            stats.score?.let { score ->
                Figure(scoreFormat.format(score), stringResource(MR.strings.score), accent)
            },
            stats.rank?.let { rank ->
                Figure("#" + rankFormat.format(rank), stringResource(TNKMR.strings.manga_stats_rank))
            },
            stats.members?.let { members ->
                Figure(membersFormat.format(members), stringResource(TNKMR.strings.manga_stats_members))
            },
        )
    }.orEmpty()
    val youFigures = readingTotals?.takeIf { it.duration > 0 }?.let { totals ->
        listOfNotNull(
            Figure(
                totals.duration.milliseconds.toDurationString(context, fallback = ""),
                stringResource(TNKMR.strings.manga_stats_time_read),
            ),
            Figure(totals.days.toString(), stringResource(TNKMR.strings.stats_days_read)),
            totals.firstStartedAt?.let { Figure(relativeDateText(it), stringResource(TNKMR.strings.manga_stats_started)) },
        )
    }.orEmpty()
    if (communityFigures.isEmpty() && youFigures.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (communityFigures.isNotEmpty()) {
            val trackerName = remember(communityStats?.trackerId) {
                communityStats?.let { context.appGraph.trackerManager.get(it.trackerId)?.name }.orEmpty()
            }
            FigureRow(caption = stringResource(TNKMR.strings.manga_stats_community, trackerName), figures = communityFigures)
        }
        if (communityFigures.isNotEmpty() && youFigures.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (youFigures.isNotEmpty()) {
            FigureRow(caption = stringResource(TNKMR.strings.manga_stats_you), figures = youFigures)
        }
    }
}

private data class Figure(val value: String, val label: String, val color: Color = Color.Unspecified)

@Composable
private fun FigureRow(caption: String, figures: List<Figure>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = caption.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.08.em,
            modifier = Modifier.secondaryItemAlpha(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            figures.forEach { figure ->
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = figure.value,
                        style = MaterialTheme.typography.headlineSmall.heavy(),
                        color = figure.color,
                        autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 26.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = figure.label,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.secondaryItemAlpha(),
                    )
                }
            }
            // Empty slots keep the figures of both rows in line
            repeat(3 - figures.size) { Spacer(modifier = Modifier.weight(1f)) }
        }
    }
}
