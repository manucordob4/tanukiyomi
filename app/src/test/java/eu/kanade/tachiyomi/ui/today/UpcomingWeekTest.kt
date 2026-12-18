package eu.kanade.tachiyomi.ui.today

import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import kotlin.time.Duration.Companion.hours

/**
 * Tanukiyomi-specific file
 */
class UpcomingWeekTest {

    private val timeZone = TimeZone.UTC
    private val today = LocalDate(2026, 12, 18)

    private fun expectedOn(id: Long, day: LocalDate) = Manga.create().copy(
        id = id,
        nextUpdate = day.atStartOfDayIn(timeZone).plus(20.hours),
    )

    @Test
    fun `Keeps the entries expected from today to six days later`() {
        val manga = listOf(
            expectedOn(1, today),
            expectedOn(2, LocalDate(2026, 12, 24)),
            expectedOn(3, LocalDate(2026, 12, 25)),
            Manga.create().copy(id = 4),
        )

        expectedWithinWeek(manga, today, timeZone).map { (day, entry) -> entry.id to day } shouldBe listOf(
            1L to today,
            2L to LocalDate(2026, 12, 24),
        )
    }
}
