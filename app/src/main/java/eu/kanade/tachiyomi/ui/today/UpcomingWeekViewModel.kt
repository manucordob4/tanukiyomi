package eu.kanade.tachiyomi.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import logcat.LogPriority
import mihon.domain.upcoming.interactor.GetUpcomingManga
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.upcoming.service.UpcomingPreferences
import kotlin.time.Clock

/**
 * Tanukiyomi-specific file
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class UpcomingWeekViewModel(
    getUpcomingManga: GetUpcomingManga,
    upcomingPreferences: UpcomingPreferences,
) : ViewModel() {

    /** The library entries expected in the next seven days, soonest first, with their day. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val upcoming: StateFlow<List<Pair<LocalDate, Manga>>> = combine(
        upcomingPreferences.filterExcludedCategories.changes(),
        upcomingPreferences.filterIncludedCategories.changes(),
    ) { excluded, included -> excluded to included }
        // The same filters as the Upcoming screen, so its "see all" shows the same entries and more
        .flatMapLatest { (excluded, included) -> getUpcomingManga.subscribe(excluded, included) }
        .map { manga ->
            val timeZone = TimeZone.currentSystemDefault()
            expectedWithinWeek(manga, Clock.System.now().toLocalDateTime(timeZone).date, timeZone)
        }
        .catch {
            logcat(LogPriority.ERROR, it)
            emit(emptyList())
        }
        .flowOn(Dispatchers.Default)
        // Stops when Today is left, so a new day drops yesterday's entries when it's back
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())
}

/** The entries of [manga] expected from [today] to six days later, with their day, in the order given. */
internal fun expectedWithinWeek(manga: List<Manga>, today: LocalDate, timeZone: TimeZone): List<Pair<LocalDate, Manga>> {
    val end = today.plus(DatePeriod(days = 7))
    return manga.mapNotNull { entry ->
        val day = entry.expectedNextUpdate?.toLocalDateTime(timeZone)?.date ?: return@mapNotNull null
        (day to entry).takeIf { day >= today && day < end }
    }
}
