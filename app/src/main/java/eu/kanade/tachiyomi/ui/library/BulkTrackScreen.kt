package eu.kanade.tachiyomi.ui.library

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.domain.track.interactor.AddTracks
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.track.TrackerSearch
import eu.kanade.tachiyomi.data.track.EnhancedTracker
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.track.model.TrackSearch
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import mihon.core.navigation.LocalNavigator
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import kotlin.time.Duration.Companion.seconds

/**
 * Tanukiyomi-specific file
 *
 * Finds each entry's best match on one tracker so the user can review and link them all at once.
 */
@Serializable
data class BulkTrackRoute(val mangaIds: List<Long>, val trackerId: Long) : NavKey

@Composable
fun BulkTrackScreen(mangaIds: List<Long>, trackerId: Long) {
    val navigator = LocalNavigator.current
    val viewModel = assistedMetroViewModel<BulkTrackViewModel, BulkTrackViewModel.Factory> {
        create(mangaIds, trackerId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toBind = state.entries.count { it.match != null && !it.skipped }
    val tracker = viewModel.tracker

    LaunchedEffect(tracker) {
        if (tracker == null || !tracker.isLoggedIn) {
            navigator.pop()
        }
    }
    if (tracker == null || !tracker.isLoggedIn) return

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(TNKMR.strings.action_bulk_track),
                subtitle = tracker.name,
                navigateUp = navigator::pop,
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            if (state.entries.isNotEmpty()) {
                Button(
                    onClick = viewModel::bind,
                    enabled = state.searched == state.entries.size && toBind > 0 && !state.isBinding,
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(MaterialTheme.padding.medium),
                ) {
                    if (state.isBinding) {
                        CircularProgressIndicator(modifier = Modifier.height(20.dp).width(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(TNKMR.strings.action_bulk_track_bind, toBind))
                    }
                }
            }
        },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
            state.entries.isEmpty() -> EmptyScreen(
                stringRes = TNKMR.strings.information_bulk_track_all_tracked,
                modifier = Modifier.padding(contentPadding),
            )
            else -> FastScrollLazyColumn(contentPadding = contentPadding) {
                item(key = "header") {
                    Column(
                        modifier = Modifier.padding(MaterialTheme.padding.medium),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                    ) {
                        if (state.searched < state.entries.size) {
                            Text(stringResource(TNKMR.strings.bulk_track_searching, state.searched, state.entries.size))
                            LinearWavyProgressIndicator(
                                progress = { state.searched.toFloat() / state.entries.size },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (state.alreadyTracked > 0) {
                            Text(
                                text = stringResource(TNKMR.strings.bulk_track_already_tracked, state.alreadyTracked),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                items(items = state.entries, key = { it.manga.id }) { entry ->
                    BulkTrackItem(
                        entry = entry,
                        canChange = tracker !is EnhancedTracker,
                        actionsEnabled = !state.isBinding,
                        onChange = { viewModel.startChange(entry.manga) },
                        onToggleSkip = { viewModel.toggleSkip(entry.manga.id) },
                    )
                }
            }
        }
    }

    val changing = state.changing
    if (changing != null) {
        AdaptiveSheet(onDismissRequest = viewModel::cancelChange) {
            val textFieldState = rememberTextFieldState(changing.title)
            TrackerSearch(
                state = textFieldState,
                onDispatchQuery = { viewModel.changeSearch(textFieldState.text.toString()) },
                queryResult = state.changeResult,
                selected = state.changeSelected,
                onSelectedChange = viewModel::selectChange,
                onConfirmSelection = viewModel::confirmChange,
                onDismissRequest = viewModel::cancelChange,
                supportsPrivateTracking = tracker.supportsPrivateTracking,
            )
        }
    }

    val summary = state.summary
    if (summary != null) {
        AlertDialog(
            onDismissRequest = navigator::pop,
            confirmButton = {
                TextButton(onClick = navigator::pop) {
                    Text(stringResource(MR.strings.action_ok))
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                    Text(stringResource(TNKMR.strings.bulk_track_summary, summary.bound, summary.total))
                    if (summary.failed.isNotEmpty()) {
                        Text(stringResource(TNKMR.strings.bulk_track_failed, summary.failed.joinToString()))
                    }
                }
            },
        )
    }
}

@Composable
private fun BulkTrackItem(
    entry: BulkTrackViewModel.Entry,
    canChange: Boolean,
    actionsEnabled: Boolean,
    onChange: () -> Unit,
    onToggleSkip: () -> Unit,
) {
    val match = entry.match
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small)
            .alpha(if (entry.skipped) 0.5f else 1f),
    ) {
        Text(
            text = entry.manga.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleSmall,
        )
        Spacer(Modifier.height(MaterialTheme.padding.extraSmall))
        Row(verticalAlignment = Alignment.CenterVertically) {
            when {
                !entry.searched -> CircularProgressIndicator(Modifier.height(24.dp).width(24.dp), strokeWidth = 2.dp)
                match == null -> Text(
                    text = stringResource(MR.strings.error_no_match),
                    style = MaterialTheme.typography.bodyMedium,
                )
                else -> {
                    MangaCover.Book(data = match.cover_url, modifier = Modifier.height(72.dp))
                    Spacer(Modifier.width(MaterialTheme.padding.small))
                    Column {
                        Text(
                            text = match.title,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        val details = listOf(match.publishing_type, match.start_date).filter { it.isNotBlank() }
                        if (details.isNotEmpty()) {
                            Text(
                                text = details.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
        if (entry.searched) {
            Row(modifier = Modifier.align(Alignment.End)) {
                if (canChange) {
                    TextButton(onClick = onChange, enabled = actionsEnabled) {
                        Text(stringResource(TNKMR.strings.action_change))
                    }
                }
                if (match != null) {
                    TextButton(onClick = onToggleSkip, enabled = actionsEnabled) {
                        Text(
                            stringResource(if (entry.skipped) TNKMR.strings.action_include else TNKMR.strings.action_skip),
                        )
                    }
                }
            }
        }
    }
}

@AssistedInject
class BulkTrackViewModel(
    @Assisted mangaIds: List<Long>,
    @Assisted trackerId: Long,
    @AppCoroutineScope private val appScope: CoroutineScope,
    private val context: Context,
    trackerManager: TrackerManager,
    private val getManga: GetManga,
    private val getTracks: GetTracks,
    private val sourceManager: SourceManager,
    private val addTracks: AddTracks,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(mangaIds: List<Long>, trackerId: Long): BulkTrackViewModel
    }

    val tracker: Tracker? = trackerManager.get(trackerId)

    // Only trackers with a client rateLimit() interceptor throttle themselves; others must be paced here
    private val hasNoClientRateLimit = tracker != null &&
        tracker.id !in setOf(trackerManager.aniList.id, trackerManager.comick.id, trackerManager.kitsu.id)

    val state: StateFlow<State>
        field = MutableStateFlow(State())

    private val searchEngine = TrackerSmartSearchEngine()

    private var changeJob: Job? = null

    init {
        viewModelScope.launch {
            val activeTracker = tracker?.takeIf { it.isLoggedIn } ?: run {
                state.update { it.copy(isLoading = false) }
                return@launch
            }
            val trackedIds = getTracks.await(mangaIds)
                .filterValues { tracks -> tracks.any { it.trackerId == activeTracker.id } }
                .keys
            val entries = mangaIds.filterNot { it in trackedIds }
                .mapNotNull { getManga.await(it) }
                .map { Entry(it) }
            state.update {
                it.copy(isLoading = false, entries = entries, alreadyTracked = trackedIds.size)
            }

            // Trackers rate limit their API, some only server side, so searches stay few and spaced out
            val permits = Semaphore(if (hasNoClientRateLimit) 1 else SEARCH_CONCURRENCY)
            entries.forEach { entry ->
                launch {
                    val match = permits.withPermit {
                        findMatch(activeTracker, entry.manga).also { delay(SEARCH_SPACING) }
                    }
                    state.update { old ->
                        old.copy(
                            entries = old.entries.updateEntry(entry.manga.id) { it.copy(match = match, searched = true) },
                            searched = old.searched + 1,
                        )
                    }
                }
            }
        }
    }

    private suspend fun findMatch(tracker: Tracker, manga: Manga): TrackSearch? = withContext(Dispatchers.IO) {
        try {
            if (tracker is EnhancedTracker) {
                val source = sourceManager.get(manga.source)
                if (source != null && tracker.accept(source)) tracker.match(manga) else null
            } else {
                searchEngine.smartSearch(tracker::search, manga.title)
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            logcat(LogPriority.WARN, e) { "Couldn't search ${manga.title} on ${tracker.name}" }
            null
        }
    }

    fun toggleSkip(mangaId: Long) {
        if (state.value.isBinding) return
        state.update { old -> old.copy(entries = old.entries.updateEntry(mangaId) { it.copy(skipped = !it.skipped) }) }
    }

    fun startChange(manga: Manga) {
        if (state.value.isBinding) return
        state.update { it.copy(changing = manga) }
        changeSearch(manga.title)
    }

    fun changeSearch(query: String) {
        val activeTracker = tracker ?: return
        changeJob?.cancel()
        changeJob = viewModelScope.launch {
            state.update { it.copy(changeResult = null, changeSelected = null) }
            val result = withContext(Dispatchers.IO) {
                try {
                    val results = activeTracker.search(query)
                        .distinctBy { it.remote_id.takeIf { id -> id != 0L } ?: it.title }
                    Result.success(results)
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    Result.failure(e)
                }
            }
            state.update { old ->
                val current = old.entries.find { it.manga.id == old.changing?.id }?.match
                old.copy(
                    changeResult = result,
                    changeSelected = result.getOrNull()?.find {
                        (it.remote_id != 0L && it.remote_id == current?.remote_id) ||
                            (it.remote_id == 0L && it.title == current?.title)
                    },
                )
            }
        }
    }

    fun selectChange(item: TrackSearch) {
        state.update { it.copy(changeSelected = item) }
    }

    fun confirmChange(private: Boolean) {
        state.update { old ->
            val selected = old.changeSelected ?: return@update old
            val mangaId = old.changing?.id ?: return@update old
            val updated = selected.copyWithPrivate(private)
            old.copy(
                entries = old.entries.updateEntry(mangaId) { it.copy(match = updated, skipped = false) },
                changing = null,
            )
        }
    }

    fun cancelChange() {
        changeJob?.cancel()
        state.update { it.copy(changing = null, changeResult = null, changeSelected = null) }
    }

    fun bind() {
        val activeTracker = tracker ?: return
        if (state.value.isBinding) return
        val toBind = state.value.entries.filter { it.match != null && !it.skipped }
        if (toBind.isEmpty()) return
        state.update { it.copy(isBinding = true) }
        // Finish binding even if the screen is left; one at a time to respect rate limits
        val bindJob = appScope.async {
            toBind.filterNot { entry ->
                bindEntry(activeTracker, entry.manga.id, entry.match!!.copyWithPrivate(entry.match.private)).also {
                    if (hasNoClientRateLimit) delay(SEARCH_SPACING)
                }
            }
        }
        viewModelScope.launch {
            val failed = bindJob.await()
            state.update {
                it.copy(
                    isBinding = false,
                    summary = Summary(toBind.size - failed.size, toBind.size, failed.map { entry -> entry.manga.title }),
                )
            }
        }
        appScope.launch {
            val failed = bindJob.await()
            if (!viewModelScope.isActive) {
                val message = if (failed.isEmpty()) {
                    context.stringResource(TNKMR.strings.bulk_track_summary, toBind.size, toBind.size)
                } else {
                    context.stringResource(TNKMR.strings.bulk_track_failed, failed.joinToString { it.manga.title })
                }
                withContext(Dispatchers.Main) { context.toast(message) }
            }
        }
    }

    /** Binds like [eu.kanade.tachiyomi.data.track.Tracker.register], but reports failure instead of toasting it. */
    private suspend fun bindEntry(tracker: Tracker, mangaId: Long, item: TrackSearch): Boolean {
        item.manga_id = mangaId
        return try {
            addTracks.bind(tracker, item, mangaId)
            true
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            logcat(LogPriority.ERROR, e) { "Couldn't link $mangaId to ${tracker.name}" }
            false
        }
    }

    private fun TrackSearch.copyWithPrivate(private: Boolean): TrackSearch = TrackSearch.create(tracker_id).also { copy ->
        copy.id = id
        copy.manga_id = manga_id
        copy.remote_id = remote_id
        copy.library_id = library_id
        copy.title = title
        copy.last_chapter_read = last_chapter_read
        copy.total_chapters = total_chapters
        copy.score = score
        copy.status = status
        copy.started_reading_date = started_reading_date
        copy.finished_reading_date = finished_reading_date
        copy.private = private
        copy.tracking_url = tracking_url
        copy.authors = authors
        copy.artists = artists
        copy.cover_url = cover_url
        copy.summary = summary
        copy.publishing_status = publishing_status
        copy.publishing_type = publishing_type
        copy.start_date = start_date
    }

    private fun List<Entry>.updateEntry(mangaId: Long, transform: (Entry) -> Entry) =
        map { if (it.manga.id == mangaId) transform(it) else it }

    @Immutable
    data class Entry(
        val manga: Manga,
        val match: TrackSearch? = null,
        val searched: Boolean = false,
        val skipped: Boolean = false,
    )

    @Immutable
    data class Summary(val bound: Int, val total: Int, val failed: List<String>)

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val entries: List<Entry> = emptyList(),
        val alreadyTracked: Int = 0,
        val searched: Int = 0,
        val isBinding: Boolean = false,
        val summary: Summary? = null,
        val changing: Manga? = null,
        val changeResult: Result<List<TrackSearch>>? = null,
        val changeSelected: TrackSearch? = null,
    )

    private companion object {
        const val SEARCH_CONCURRENCY = 2
        val SEARCH_SPACING = 1.seconds
    }
}
