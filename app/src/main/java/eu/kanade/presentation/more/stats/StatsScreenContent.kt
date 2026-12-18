package eu.kanade.presentation.more.stats

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.more.stats.components.ReadingHeatmap
import eu.kanade.presentation.more.stats.components.StatsItem
import eu.kanade.presentation.more.stats.components.StatsOverviewItem
import eu.kanade.presentation.more.stats.data.StatsData
import eu.kanade.presentation.util.toDurationString
import kotlinx.datetime.toJavaLocalDate
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import mihon.icons.materialsymbols.rounded.LocalLibrary
import mihon.icons.materialsymbols.rounded.Schedule
import tachiyomi.domain.history.model.ReadingStreak
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.LocalPaperColors
import tachiyomi.presentation.core.components.PaperPanel
import tachiyomi.presentation.core.components.SectionCard
import tachiyomi.presentation.core.components.heavy
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.ReadableWidth
import tachiyomi.presentation.core.util.plus
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.DurationUnit
import kotlin.time.toDuration

@Composable
fun StatsScreenContent(
    state: StatsScreenState.Success,
    paddingValues: PaddingValues,
) {
    // TNK -->
    ReadableWidth { readablePadding ->
        // TNK <--
        LazyColumn(
            contentPadding = paddingValues /* TNK --> */ + readablePadding /* TNK <-- */,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        ) {
            // TNK -->
            item {
                ChaptersReadHero(state.chapters)
            }
            // TNK <--
            item {
                OverviewSection(state.overview)
            }
            item {
                TitlesStats(state.titles)
            }
            item {
                ChapterStats(state.chapters)
            }
            item {
                TrackerStats(state.trackers)
            }
            // TNK -->
            item {
                ReadingStats(state.reading)
            }
            item {
                ReadingStreakStats(state.reading.streak)
            }
            item {
                ReadingHeatmapStats(state.reading)
            }
            // TNK <--
        }
        // TNK -->
    }
    // TNK <--
}

@Composable
private fun LazyItemScope.OverviewSection(
    data: StatsData.Overview,
) {
    val none = stringResource(MR.strings.none)
    val context = LocalContext.current
    val readDurationString = remember(data.totalReadDuration) {
        data.totalReadDuration
            .toDuration(DurationUnit.MILLISECONDS)
            .toDurationString(context, fallback = none)
    }
    SectionCard(MR.strings.label_overview_section) {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
        ) {
            StatsOverviewItem(
                title = data.libraryMangaCount.toString(),
                subtitle = stringResource(MR.strings.in_library),
                icon = MaterialSymbols.Rounded.CollectionsBookmark,
            )
            StatsOverviewItem(
                title = readDurationString,
                subtitle = stringResource(MR.strings.label_read_duration),
                icon = MaterialSymbols.Rounded.Schedule,
            )
            StatsOverviewItem(
                title = data.completedMangaCount.toString(),
                subtitle = stringResource(MR.strings.label_completed_titles),
                icon = MaterialSymbols.Rounded.LocalLibrary,
            )
        }
    }
}

@Composable
private fun LazyItemScope.TitlesStats(
    data: StatsData.Titles,
) {
    SectionCard(MR.strings.label_titles_section) {
        Row {
            StatsItem(
                data.globalUpdateItemCount.toString(),
                stringResource(MR.strings.label_titles_in_global_update),
            )
            StatsItem(
                data.startedMangaCount.toString(),
                stringResource(MR.strings.label_started),
            )
            StatsItem(
                data.localMangaCount.toString(),
                stringResource(MR.strings.label_local),
            )
        }
    }
}

@Composable
private fun LazyItemScope.ChapterStats(
    data: StatsData.Chapters,
) {
    SectionCard(MR.strings.chapters) {
        Row {
            StatsItem(
                data.totalChapterCount.toString(),
                stringResource(MR.strings.label_total_chapters),
            )
            StatsItem(
                data.downloadCount.toString(),
                stringResource(MR.strings.label_downloaded),
            )
        }
    }
}

@Composable
private fun LazyItemScope.TrackerStats(
    data: StatsData.Trackers,
) {
    val notApplicable = stringResource(MR.strings.not_applicable)
    val meanScoreStr = remember(data.trackedTitleCount, data.meanScore) {
        if (data.trackedTitleCount > 0 && !data.meanScore.isNaN()) {
            // All other numbers are localized in English
            "%.2f ★".format(Locale.ENGLISH, data.meanScore)
        } else {
            notApplicable
        }
    }
    SectionCard(MR.strings.label_tracker_section) {
        Row {
            StatsItem(
                data.trackedTitleCount.toString(),
                stringResource(MR.strings.label_tracked_titles),
            )
            StatsItem(
                meanScoreStr,
                stringResource(MR.strings.label_mean_score),
            )
            StatsItem(
                data.trackerCount.toString(),
                stringResource(MR.strings.label_used),
            )
        }
    }
}

// TNK -->
@Composable
private fun ChaptersReadHero(
    data: StatsData.Chapters,
) {
    val locale = LocalLocale.current.platformLocale
    val numberFormat = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val readFraction = if (data.totalChapterCount > 0) {
        data.readChapterCount.toFloat() / data.totalChapterCount
    } else {
        0f
    }
    PaperPanel(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium),
    ) {
        val accent = LocalPaperColors.current.accent
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
            Text(
                text = stringResource(TNKMR.strings.stats_chapters_read).uppercase(locale),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = numberFormat.format(data.readChapterCount),
                style = MaterialTheme.typography.displayLarge.heavy(),
                // Shrinks instead of clipping when a large count doesn't fit a phone's width
                autoSize = TextAutoSize.StepBased(minFontSize = 32.sp, maxFontSize = 128.sp),
                maxLines = 1,
                modifier = Modifier.fillMaxWidth(),
            )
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
                        .fillMaxWidth(readFraction)
                        .background(accent),
                )
            }
            Text(
                text = stringResource(
                    TNKMR.strings.stats_library_share,
                    (readFraction * 100).toInt(),
                    numberFormat.format(data.totalChapterCount),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun LazyItemScope.ReadingStreakStats(
    streak: ReadingStreak,
) {
    SectionCard(TNKMR.strings.streak_title) {
        Row {
            StatsItem(
                pluralStringResource(TNKMR.plurals.streak_days, streak.current, streak.current),
                stringResource(TNKMR.strings.streak_current),
            )
            StatsItem(
                pluralStringResource(TNKMR.plurals.streak_days, streak.best, streak.best),
                stringResource(TNKMR.strings.streak_best),
            )
        }
    }
}

@Composable
private fun LazyItemScope.ReadingHeatmapStats(
    data: StatsData.Reading,
) {
    val days = data.periods.getValue(StatsData.ReadingPeriod.All).days
    // The activity card above already says nothing was read
    if (days.isEmpty()) return
    SectionCard(TNKMR.strings.heatmap_title) {
        ReadingHeatmap(
            days = days,
            today = data.today.toJavaLocalDate(),
        )
    }
}

private const val MAX_DAY_ROWS = 30

@Composable
private fun LazyItemScope.ReadingStats(
    data: StatsData.Reading,
) {
    // Saveable, as the item loses plain state when it scrolls out of the list
    var period by rememberSaveable { mutableStateOf(StatsData.ReadingPeriod.Week) }
    val periodData = data.periods.getValue(period)
    val periodDays = periodData.days
    val none = stringResource(MR.strings.none)
    val context = LocalContext.current
    val durationString = remember(periodData.duration) {
        periodData.duration
            .toDuration(DurationUnit.MILLISECONDS)
            .toDurationString(context, fallback = none)
    }
    val locale = LocalLocale.current.platformLocale
    val dateFormatter = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
    }

    SectionCard(TNKMR.strings.label_reading_activity) {
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
            StatsData.ReadingPeriod.entries.forEach { entry ->
                FilterChip(
                    selected = entry == period,
                    onClick = { period = entry },
                    label = {
                        Text(
                            text = when (entry.days) {
                                null -> stringResource(MR.strings.all)
                                else -> stringResource(TNKMR.strings.stats_last_days, entry.days)
                            },
                        )
                    },
                )
            }
        }
        Row(modifier = Modifier.padding(vertical = MaterialTheme.padding.small)) {
            StatsItem(
                periodData.chapters.toString(),
                stringResource(MR.strings.chapters),
            )
            StatsItem(
                periodData.manga.toString(),
                stringResource(MR.strings.label_titles_section),
            )
            StatsItem(
                periodDays.size.toString(),
                stringResource(TNKMR.strings.stats_days_read),
            )
            StatsItem(
                durationString,
                stringResource(MR.strings.label_read_duration),
            )
        }
        if (periodDays.isEmpty()) {
            Text(
                text = stringResource(TNKMR.strings.stats_reading_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        val maxChapters = periodDays.maxOf { it.chapters }
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall)) {
            periodDays.takeLast(MAX_DAY_ROWS).asReversed().forEach { day ->
                ReadingDayBar(
                    date = dateFormatter.format(day.date.toJavaLocalDate()),
                    fraction = day.chapters.toFloat() / maxChapters,
                    chapters = day.chapters,
                )
            }
        }
    }
}

@Composable
private fun ReadingDayBar(
    date: String,
    fraction: Float,
    chapters: Int,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = date,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(56.dp),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(12.dp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Text(
            text = chapters.toString(),
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.End,
            modifier = Modifier.width(36.dp),
        )
    }
}
// TNK <--
