package tachiyomi.domain.history.model

import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.minutes

/**
 * Tanukiyomi-specific file
 */
class ReadingStreakTest {

    private val today = LocalDate(2026, 12, 10)

    private fun day(dayOfMonth: Int) = LocalDate(2026, 12, dayOfMonth)

    @Test
    fun `no reading has no streak`() {
        emptyList<LocalDate>().toReadingStreak(today) shouldBe ReadingStreak(current = 0, best = 0)
    }

    @Test
    fun `reading today extends the streak`() {
        listOf(day(8), day(9), day(10)).toReadingStreak(today) shouldBe ReadingStreak(current = 3, best = 3)
    }

    @Test
    fun `a streak that ended yesterday holds until today is over`() {
        listOf(day(8), day(9)).toReadingStreak(today) shouldBe ReadingStreak(current = 2, best = 2)
    }

    @Test
    fun `a whole day without reading breaks the streak`() {
        listOf(day(5), day(6), day(7), day(8)).toReadingStreak(today) shouldBe ReadingStreak(current = 0, best = 4)
    }

    @Test
    fun `a gap starts a new streak and keeps the best one`() {
        listOf(day(1), day(2), day(3), day(6), day(9), day(10)).toReadingStreak(today) shouldBe
            ReadingStreak(current = 2, best = 3)
    }

    @Test
    fun `days after today are left out`() {
        listOf(day(9), day(10), day(12)).toReadingStreak(today) shouldBe ReadingStreak(current = 2, best = 2)
    }

    @Test
    fun `a session across midnight counts for the day it started on in the device's zone`() {
        val timeZone = TimeZone.of("Europe/Madrid")
        // 23:50 local is 22:50 UTC; the session runs into the next day
        val lateSession = ReadingSession(
            mangaId = 1,
            chapterId = 1,
            startedAt = day(8).atTime(23, 50).toInstant(timeZone),
            duration = 30.minutes.inWholeMilliseconds,
        )
        val days = listOf(lateSession).toReadingDays(timeZone).map { it.date }

        days shouldBe listOf(day(8))
        days.toReadingStreak(today) shouldBe ReadingStreak(current = 0, best = 1)
        days.toReadingStreak(day(9)) shouldBe ReadingStreak(current = 1, best = 1)
    }
}
