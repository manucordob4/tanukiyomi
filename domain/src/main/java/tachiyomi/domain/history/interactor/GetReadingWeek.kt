package tachiyomi.domain.history.interactor

import dev.zacsweers.metro.Inject
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.history.model.toReadingDays
import tachiyomi.domain.history.repository.ReadingSessionRepository
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 * Chapters are counted once however many times they were opened.
 */
data class ReadingWeek(
    val chaptersToday: Int,
    val chaptersThisWeek: Int,
    val daysWithReading: Int,
)

@Inject
class GetReadingWeek(
    private val repository: ReadingSessionRepository,
) {

    /** The reading of today and of the week holding it, which starts on [firstDayOfWeek], by default the locale's. */
    suspend fun await(
        firstDayOfWeek: DayOfWeek = DayOfWeek(WeekFields.of(Locale.getDefault()).firstDayOfWeek.value),
        now: Instant = Clock.System.now(),
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): ReadingWeek {
        val today = now.toLocalDateTime(timeZone).date
        val daysSinceWeekStart = (today.dayOfWeek.isoDayNumber - firstDayOfWeek.isoDayNumber + 7) % 7
        val weekStart = today.minus(daysSinceWeekStart, DateTimeUnit.DAY).atStartOfDayIn(timeZone)
        val todayStart = today.atStartOfDayIn(timeZone)
        val tomorrowStart = today.plus(1, DateTimeUnit.DAY).atStartOfDayIn(timeZone)

        val sessions = repository.getBetween(weekStart, tomorrowStart)
        return ReadingWeek(
            chaptersToday = sessions.filter { it.startedAt >= todayStart }.distinctBy { it.chapterId }.size,
            chaptersThisWeek = sessions.distinctBy { it.chapterId }.size,
            daysWithReading = sessions.toReadingDays(timeZone).size,
        )
    }
}
