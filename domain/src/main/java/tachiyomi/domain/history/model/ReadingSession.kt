package tachiyomi.domain.history.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 * One stretch of reading a chapter in the reader. Durations are in milliseconds.
 */
data class ReadingSession(
    /** Null once the entry is deleted. */
    val mangaId: Long?,
    val chapterId: Long,
    val startedAt: Instant,
    val duration: Long,
)

data class ReadingDay(
    val date: LocalDate,
    val chapters: Int,
    val manga: Int,
    val duration: Long,
)

/** Chapters and entries count once however many days they were read on. */
data class ReadingTotals(
    val chapters: Int,
    val manga: Int,
    val duration: Long,
)

data class MangaReadingTotals(
    val duration: Long,
    val days: Int,
    val firstStartedAt: Instant?,
    val lastStartedAt: Instant?,
)

/** The days with reading, oldest first. A session counts for the day it started on in [timeZone]. */
fun List<ReadingSession>.toReadingDays(timeZone: TimeZone): List<ReadingDay> {
    return groupBy { it.startedAt.toLocalDateTime(timeZone).date }
        .map { (date, sessions) ->
            ReadingDay(
                date = date,
                chapters = sessions.distinctBy { it.chapterId }.size,
                manga = sessions.mapNotNull { it.mangaId }.distinct().size,
                duration = sessions.sumOf { it.duration },
            )
        }
        .sortedBy { it.date }
}

fun List<ReadingSession>.toMangaReadingTotals(timeZone: TimeZone): MangaReadingTotals {
    return MangaReadingTotals(
        duration = sumOf { it.duration },
        days = toReadingDays(timeZone).size,
        firstStartedAt = minOfOrNull { it.startedAt },
        lastStartedAt = maxOfOrNull { it.startedAt },
    )
}
