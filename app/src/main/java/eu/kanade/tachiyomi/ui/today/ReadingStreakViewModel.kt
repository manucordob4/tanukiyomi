package eu.kanade.tachiyomi.ui.today

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.history.model.ReadingStreak
import tachiyomi.domain.history.model.toReadingStreak
import tachiyomi.domain.history.repository.ReadingSessionRepository
import tachiyomi.domain.history.service.HistoryPreferences
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 * The reading streak and daily goal on the Today tab.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ReadingStreakViewModel(
    private val repository: ReadingSessionRepository,
    historyPreferences: HistoryPreferences,
) : ViewModel() {

    private val reading = MutableStateFlow<Reading?>(null)

    val state: StateFlow<State?> = combine(
        reading.filterNotNull(),
        historyPreferences.dailyReadingGoal.changes(),
    ) { loaded, goalMinutes ->
        State(loaded.streak, loaded.todayDuration, loaded.readToday, goalMinutes)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Reloads the days read, which have no subscription of their own. */
    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            // The query counts days in the device's time zone, so today must be taken in it too
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
            val days = repository.getDaysSince(Instant.fromEpochMilliseconds(0))
            val todayDay = days.lastOrNull { it.date == today }
            reading.value = Reading(
                streak = days.map { it.date }.toReadingStreak(today),
                todayDuration = todayDay?.duration ?: 0,
                readToday = todayDay != null,
            )
        }
    }

    private data class Reading(val streak: ReadingStreak, val todayDuration: Long, val readToday: Boolean)

    @Immutable
    data class State(
        val streak: ReadingStreak,
        /** In milliseconds. */
        val todayDuration: Long,
        val readToday: Boolean,
        /** 0 when no goal is set. */
        val goalMinutes: Int,
    )
}
