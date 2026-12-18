package eu.kanade.presentation.more.stats.components

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.util.toDurationString
import kotlinx.datetime.toJavaLocalDate
import tachiyomi.domain.history.model.ReadingDay
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import kotlin.math.ceil
import kotlin.time.DurationUnit
import kotlin.time.toDuration

/**
 * Tanukiyomi-specific file
 * The last [HEATMAP_WEEKS] weeks, a column per week and a row per weekday, each day tinted by its reading time.
 * Tapping a day names its reading time.
 */
@Composable
fun ReadingHeatmap(
    days: List<ReadingDay>,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val locale = LocalLocale.current.platformLocale
    val firstDay = remember(today, locale) {
        today
            .with(TemporalAdjusters.previousOrSame(WeekFields.of(locale).firstDayOfWeek))
            .minusWeeks(HEATMAP_WEEKS - 1L)
    }
    val durations = remember(days, firstDay) {
        days
            .map { it.date.toJavaLocalDate() to it.duration }
            .filter { (date, _) -> date >= firstDay }
            .toMap()
    }
    val maxDuration = durations.values.maxOrNull() ?: 0L
    var selected by rememberSaveable { mutableStateOf<LocalDate?>(null) }

    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val readColor = MaterialTheme.colorScheme.primary
    val selectedColor = MaterialTheme.colorScheme.onSurface
    val summary = pluralStringResource(TNKMR.plurals.more_days_with_reading, durations.size, durations.size)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // Fills a wide screen; on a phone the cells keep a tappable size and the grid scrolls, opening on this week
        val cell = ((maxWidth - HeatmapGap * (HEATMAP_WEEKS - 1)) / HEATMAP_WEEKS).coerceIn(10.dp, 18.dp)
        val step = cell + HeatmapGap
        Box(modifier = Modifier.horizontalScroll(rememberScrollState(), reverseScrolling = true)) {
            Canvas(
                modifier = Modifier
                    .size(width = step * HEATMAP_WEEKS - HeatmapGap, height = step * 7 - HeatmapGap)
                    .semantics { contentDescription = summary }
                    .pointerInput(firstDay, today, step) {
                        detectTapGestures { offset ->
                            val stepPx = step.toPx()
                            val week = (offset.x / stepPx).toInt()
                            val weekday = (offset.y / stepPx).toInt().coerceAtMost(6)
                            val date = firstDay.plusDays(week * 7L + weekday)
                            selected = date.takeIf { it <= today && it != selected }
                        }
                    },
            ) {
                val cellPx = cell.toPx()
                val stepPx = step.toPx()
                val corner = CornerRadius(cellPx / 4)
                val dayCount = ChronoUnit.DAYS.between(firstDay, today).toInt() + 1
                for (index in 0 until dayCount) {
                    val date = firstDay.plusDays(index.toLong())
                    val duration = durations[date] ?: 0L
                    val topLeft = Offset((index / 7) * stepPx, (index % 7) * stepPx)
                    val color = if (duration > 0) {
                        readColor.copy(alpha = heatAlpha(duration, maxDuration))
                    } else {
                        emptyColor
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = topLeft,
                        size = Size(cellPx, cellPx),
                        cornerRadius = corner,
                    )
                    if (date == selected) {
                        drawRoundRect(
                            color = selectedColor,
                            topLeft = topLeft,
                            size = Size(cellPx, cellPx),
                            cornerRadius = corner,
                            style = SelectedOutline,
                        )
                    }
                }
            }
        }
    }

    val context = LocalContext.current
    val none = stringResource(MR.strings.none)
    val dateFormatter = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMMy"), locale)
    }
    val day = selected
    Text(
        text = if (day == null) {
            stringResource(TNKMR.strings.heatmap_hint)
        } else {
            stringResource(
                TNKMR.strings.heatmap_day,
                dateFormatter.format(day),
                (durations[day] ?: 0L).toDuration(DurationUnit.MILLISECONDS).toDurationString(context, fallback = none),
            )
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = MaterialTheme.padding.small),
    )
}

/** Four steps of the read colour, so a day stands out against the busiest one of the year. */
private fun heatAlpha(duration: Long, maxDuration: Long): Float {
    val level = ceil(duration.toFloat() / maxDuration * 4).coerceIn(1f, 4f)
    return 0.25f * level
}

private const val HEATMAP_WEEKS = 53
private val HeatmapGap = 3.dp
private val SelectedOutline = Stroke(width = 2f)
