package eu.kanade.tachiyomi.ui.today

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.chapter.interactor.HideFilteredChapters
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.history.interactor.GetReadingWeek
import tachiyomi.domain.history.interactor.ReadingWeek
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.updates.interactor.GetUpdates
import tachiyomi.domain.updates.model.UpdatesWithRelations
import kotlin.time.Clock

/**
 * Tanukiyomi-specific file
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class TodayViewModel(
    getHistory: GetHistory,
    getUpdates: GetUpdates,
    private val getReadingWeek: GetReadingWeek,
    private val getNextChapters: GetNextChapters,
    private val hideFilteredChapters: HideFilteredChapters,
) : ViewModel() {

    private val readingWeek = MutableStateFlow<ReadingWeek?>(null)

    private val _events = Channel<Event>(Channel.UNLIMITED)
    val events: Flow<Event> = _events.receiveAsFlow()

    private val history = getHistory.subscribe("", limit = (CONTINUE_CANDIDATES + IN_PROGRESS_COUNT).toLong())
        // Reading a chapter changes history, and the week's figures with it
        .onEach { refreshReadingWeek() }
        .catch {
            logcat(LogPriority.ERROR, it)
            emit(emptyList())
        }
        // Here rather than in the combine, so the week's figures or new chapters arriving don't load chapters again
        .map { entries ->
            val recent = entries.distinctBy { it.mangaId }
            // A series read to its last chapter has nothing to continue, so the panel offers the next one that has
            val resumable = recent.take(CONTINUE_CANDIDATES).firstNotNullOfOrNull { item ->
                nextChapter(item)?.let { chapter -> item to chapter }
            }
            val continueReading = resumable?.first ?: recent.firstOrNull()
            State(
                continueReading = continueReading,
                continueChapter = resumable?.second,
                inProgress = recent.filter { it != continueReading }.take(IN_PROGRESS_COUNT),
            )
        }

    private val newChapters = getUpdates
        .subscribe(
            read = false,
            after = Clock.System.now().minus(3, DateTimeUnit.MONTH, TimeZone.currentSystemDefault()),
            limit = NEW_CHAPTERS_COUNT.toLong(),
        )
        .catch {
            logcat(LogPriority.ERROR, it)
            emit(emptyList())
        }

    val state: StateFlow<State> = combine(history, newChapters, readingWeek) { continuing, updates, week ->
        continuing.copy(newChapters = updates, readingWeek = week, loaded = true)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), State())

    /** Reloads the week's figures, which have no subscription of their own. */
    fun refreshReadingWeek() {
        viewModelScope.launch {
            readingWeek.value = getReadingWeek.await()
        }
    }

    fun resume(item: HistoryWithRelations) {
        viewModelScope.launch {
            _events.send(Event.OpenChapter(nextChapter(item)))
        }
    }

    private suspend fun nextChapter(item: HistoryWithRelations): Chapter? {
        return getNextChapters.await(
            item.mangaId,
            item.chapterId,
            onlyUnread = false,
            chapterFilter = hideFilteredChapters,
        ).firstOrNull()
    }

    @Immutable
    data class State(
        val continueReading: HistoryWithRelations? = null,
        /** The chapter [continueReading] resumes, the next one once its own is read. */
        val continueChapter: Chapter? = null,
        val inProgress: List<HistoryWithRelations> = emptyList(),
        val newChapters: List<UpdatesWithRelations> = emptyList(),
        val readingWeek: ReadingWeek? = null,
        val loaded: Boolean = false,
    )

    sealed interface Event {
        data class OpenChapter(val chapter: Chapter?) : Event
    }

    companion object {
        private const val IN_PROGRESS_COUNT = 12
        private const val CONTINUE_CANDIDATES = 6
        private const val NEW_CHAPTERS_COUNT = 6
    }
}
