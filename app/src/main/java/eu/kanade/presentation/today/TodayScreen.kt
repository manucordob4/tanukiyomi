package eu.kanade.presentation.today

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import eu.kanade.presentation.components.TanukiBadge
import eu.kanade.presentation.components.TanukiBubble
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.ui.today.TodayViewModel
import kotlinx.coroutines.delay
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import mihon.presentation.core.util.isTabletUi
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.ReadingWeek
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.updates.model.UpdatesWithRelations
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.CardShape
import tachiyomi.presentation.core.components.LocalPaperColors
import tachiyomi.presentation.core.components.PaperPanel
import tachiyomi.presentation.core.components.heavy
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.plus
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Tanukiyomi-specific file
 * What to read next: the entry to resume, the week's reading, the entries in progress and the newest chapters.
 */
@Composable
fun TodayScreen(
    state: TodayViewModel.State,
    snackbarHostState: SnackbarHostState,
    onClickSearch: () -> Unit,
    onClickResume: (HistoryWithRelations) -> Unit,
    onClickManga: (mangaId: Long) -> Unit,
    onClickHistory: () -> Unit,
    onClickChapter: (UpdatesWithRelations) -> Unit,
    onClickAllUpdates: () -> Unit,
    onClickBrowse: () -> Unit,
) {
    val tabletUi = isTabletUi()
    // A tablet held sideways has room for the week beside the entry to resume
    val wide = LocalConfiguration.current.screenWidthDp >= 1000
    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        if (!state.loaded) {
            LoadingScreen(Modifier.padding(contentPadding))
            return@Scaffold
        }
        LazyColumn(
            contentPadding = contentPadding + PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val continueReading = state.continueReading
            // The welcome already shows the tanuki
            item(key = "header") { TodayHeader(showTanuki = continueReading != null, onClickSearch = onClickSearch) }
            if (continueReading == null) {
                item(key = "welcome") { Welcome(onClickBrowse) }
            } else {
                val week = state.readingWeek
                if (wide && week != null) {
                    item(key = "continue-reading") {
                        Row(
                            modifier = Modifier.height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            ContinueReadingPanel(continueReading, state.continueChapter, onClickResume, onClickManga, Modifier.weight(3f))
                            WeekCard(week, stacked = true, modifier = Modifier.weight(2f).fillMaxHeight())
                        }
                    }
                } else {
                    item(key = "continue-reading") {
                        ContinueReadingPanel(continueReading, state.continueChapter, onClickResume, onClickManga, Modifier.fillMaxWidth())
                    }
                    if (week != null) {
                        item(key = "week") { WeekCard(week, stacked = false, modifier = Modifier.fillMaxWidth()) }
                    }
                }
            }
            // TNK -->
            if (wide) {
                // Either card takes the whole row when the other has nothing to show
                item(key = "streak-and-active-list") {
                    Row(
                        modifier = Modifier.height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ReadingStreakSection(Modifier.weight(1f).fillMaxHeight())
                        ActiveReadingListSection(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            } else {
                item(key = "reading-streak") { ReadingStreakSection() }
                item(key = "active-reading-list") { ActiveReadingListSection() }
            }
            // TNK <--
            if (state.inProgress.isNotEmpty()) {
                item(key = "in-progress") {
                    InProgressRow(state.inProgress, onClickManga, onClickHistory)
                }
            }
            if (state.newChapters.isNotEmpty()) {
                item(key = "new-chapters-header") {
                    SectionHeader(
                        title = stringResource(TNKMR.strings.today_new_chapters),
                        action = stringResource(TNKMR.strings.action_see_all),
                        onClickAction = onClickAllUpdates,
                    )
                }
                // Two rows side by side on a tablet, as there is room for them
                val columns = if (wide) {
                    3
                } else if (tabletUi) {
                    2
                } else {
                    1
                }
                val rows = state.newChapters.take(if (tabletUi) 6 else 3).chunked(columns)
                items(rows, key = { row -> "new-chapter-${row.first().chapterId}" }) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { update ->
                            NewChapterRow(update, onClickChapter, Modifier.weight(1f))
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            // TNK -->
            item(key = "upcoming-week") { UpcomingWeekSection() }
            // TNK <--
        }
    }
}

@Composable
private fun TodayHeader(showTanuki: Boolean, onClickSearch: () -> Unit) {
    val locale = LocalLocale.current.platformLocale
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose {}
    }
    LaunchedEffect(today) {
        delay(Duration.between(LocalDateTime.now(), today.plusDays(1).atStartOfDay()).toMillis())
        today = LocalDate.now()
    }
    val date = remember(locale, today) {
        val pattern = DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
        today.format(DateTimeFormatter.ofPattern(pattern, locale)).uppercase(locale)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showTanuki) TanukiBadge(size = 56.dp, modifier = Modifier.padding(end = 12.dp))
        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = date,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(MR.strings.relative_time_today),
                style = MaterialTheme.typography.headlineLarge.heavy(),
            )
        }
        IconButton(onClick = onClickSearch) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Search,
                contentDescription = stringResource(MR.strings.action_global_search),
            )
        }
    }
}

@Composable
private fun ContinueReadingPanel(
    item: HistoryWithRelations,
    resumedChapter: Chapter?,
    onClickResume: (HistoryWithRelations) -> Unit,
    onClickManga: (mangaId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    PaperPanel(
        modifier = modifier
            .clip(CardShape)
            .clickable { onClickManga(item.mangaId) },
    ) {
        val paperColors = LocalPaperColors.current
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // TNK -->
            Box {
                // TNK <--
                MangaCover.Book(
                    data = item.coverData,
                    modifier = Modifier.width(104.dp),
                )
                // TNK -->
                LastPagePeek(
                    mangaId = item.mangaId,
                    readAt = item.readAt,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 10.dp, y = 6.dp),
                )
            }
            // TNK <--
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(TNKMR.strings.label_continue_reading).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = paperColors.accent,
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineSmall.heavy(),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                // Names the chapter the button opens, the next one once the last one read is finished
                val progress = if (resumedChapter != null && resumedChapter.id != item.chapterId) {
                    resumedChapter.chapterNumber.takeIf { it >= 0 }
                        ?.let { stringResource(MR.strings.display_mode_chapter, formatChapterNumber(it)) }
                } else {
                    progressText(item)
                }
                progress?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium)
                }
                Button(
                    onClick = { onClickResume(item) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = paperColors.button,
                        contentColor = paperColors.onButton,
                    ),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Text(
                        text = stringResource(TNKMR.strings.label_continue_reading),
                        modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
                    )
                }
            }
        }
    }
}

/** Only what the app stores: the chapter and, while it is unfinished, the page reached. */
@Composable
private fun progressText(item: HistoryWithRelations): String? {
    // Sources report an unknown chapter number as -1
    if (item.chapterNumber < 0) return null
    val chapter = formatChapterNumber(item.chapterNumber)
    return if (item.chapterRead || item.lastPageRead <= 0) {
        stringResource(MR.strings.display_mode_chapter, chapter)
    } else {
        // The stored page is an index
        stringResource(TNKMR.strings.today_chapter_page, chapter, item.lastPageRead + 1)
    }
}

/**
 * The week in figures. [stacked] puts today's figure above the other two, to fill the tall card beside the entry
 * to resume on a wide screen.
 */
@Composable
private fun WeekCard(week: ReadingWeek, stacked: Boolean, modifier: Modifier = Modifier) {
    // A full-width card on a tablet has room for bigger figures
    val large = stacked || isTabletUi()
    val today: @Composable (Modifier) -> Unit = {
        Figure(
            value = week.chaptersToday.toString(),
            caption = pluralStringResource(TNKMR.plurals.today_chapters_today, week.chaptersToday),
            large = large,
            highlighted = true,
            modifier = it,
        )
    }
    val thisWeek: @Composable (Modifier) -> Unit = {
        Figure(
            value = week.chaptersThisWeek.toString(),
            caption = stringResource(TNKMR.strings.today_chapters_this_week),
            large = large,
            modifier = it,
        )
    }
    val daysWithReading: @Composable (Modifier) -> Unit = {
        Figure(
            value = week.daysWithReading.toString(),
            suffix = "/7",
            caption = stringResource(TNKMR.strings.today_days_with_reading),
            large = large,
            modifier = it,
        )
    }
    val cardModifier = modifier
        .clip(CardShape)
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .padding(20.dp)
    if (stacked) {
        Column(modifier = cardModifier, verticalArrangement = Arrangement.SpaceBetween) {
            today(Modifier)
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                thisWeek(Modifier.weight(1f))
                daysWithReading(Modifier.weight(1f))
            }
        }
    } else {
        Row(
            modifier = cardModifier,
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            today(Modifier.weight(1f))
            thisWeek(Modifier.weight(1f))
            daysWithReading(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Figure(
    value: String,
    caption: String,
    large: Boolean,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    highlighted: Boolean = false,
) {
    val typography = MaterialTheme.typography
    Column(modifier = modifier) {
        Row {
            Text(
                text = value,
                style = (if (large) typography.displayMedium else typography.displaySmall).heavy(),
                color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.alignByBaseline(),
            )
            if (suffix != null) {
                Text(
                    text = suffix,
                    style = (if (large) typography.titleLarge else typography.titleMedium).heavy(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        Text(
            text = caption,
            style = if (large) typography.bodyMedium else typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SectionHeader(title: String, action: String, onClickAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onClickAction) { Text(action) }
    }
}

@Composable
private fun InProgressRow(
    items: List<HistoryWithRelations>,
    onClickManga: (mangaId: Long) -> Unit,
    onClickHistory: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(
            title = stringResource(TNKMR.strings.today_in_progress),
            action = stringResource(TNKMR.strings.action_see_history),
            onClickAction = onClickHistory,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.mangaId }) { item ->
                Column(
                    modifier = Modifier
                        .width(InProgressCoverWidth)
                        .clickable { onClickManga(item.mangaId) },
                ) {
                    MangaCover.Book(
                        data = item.coverData,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (item.chapterNumber >= 0) {
                        Text(
                            text = stringResource(MR.strings.display_mode_chapter, formatChapterNumber(item.chapterNumber)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewChapterRow(
    update: UpdatesWithRelations,
    onClickChapter: (UpdatesWithRelations) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable { onClickChapter(update) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MangaCover.Square(
            data = update.coverData,
            modifier = Modifier.size(48.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = update.mangaTitle,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = update.chapterName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Welcome(onClickBrowse: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TanukiBubble(text = stringResource(TNKMR.strings.today_welcome))
        Button(onClick = onClickBrowse, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(MR.strings.browse))
        }
    }
}

private val InProgressCoverWidth = 112.dp
