package tachiyomi.domain.history.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * Tanukiyomi-specific file
 * Runs of consecutive days with reading. [current] is 0 once a whole day has passed without reading.
 */
data class ReadingStreak(
    val current: Int,
    val best: Int,
)

/**
 * The streak of these days with reading, oldest first, as seen on [today]. A streak that ended yesterday is still
 * current, as today isn't over yet.
 */
fun List<LocalDate>.toReadingStreak(today: LocalDate): ReadingStreak {
    var best = 0
    var run = 0
    var previous: LocalDate? = null
    // A day after today only comes from a clock that was set ahead, and can't hold a streak up
    for (day in this) {
        if (day > today) break
        run = if (previous != null && previous.plus(1, DateTimeUnit.DAY) == day) run + 1 else 1
        best = maxOf(best, run)
        previous = day
    }
    val last = previous
    val current = if (last != null && last.plus(1, DateTimeUnit.DAY) >= today) run else 0
    return ReadingStreak(current = current, best = best)
}
