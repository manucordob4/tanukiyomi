package tachiyomi.domain.history.interactor

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Test
import tachiyomi.domain.history.model.ReadingSession
import tachiyomi.domain.history.repository.ReadingSessionRepository

/**
 * Tanukiyomi-specific file
 */
class GetReadingWeekTest {

    private val timeZone = TimeZone.UTC

    // A Thursday
    private val today = LocalDate(2026, 12, 10)

    private fun session(chapterId: Long, date: LocalDate) =
        ReadingSession(mangaId = 1, chapterId = chapterId, startedAt = date.atTime(12, 0).toInstant(timeZone), duration = 0)

    @Test
    fun `counts distinct chapters over the whole week and today`() = runTest {
        val repository = mockk<ReadingSessionRepository>()
        coEvery { repository.getBetween(any(), any()) } returns listOf(
            session(1, LocalDate(2026, 12, 7)),
            session(1, LocalDate(2026, 12, 8)),
            session(2, LocalDate(2026, 12, 8)),
            session(2, today),
            session(3, today),
        )

        val week = GetReadingWeek(repository).await(DayOfWeek.MONDAY, today.atTime(20, 0).toInstant(timeZone), timeZone)

        week shouldBe ReadingWeek(chaptersToday = 2, chaptersThisWeek = 3, daysWithReading = 3)
    }

    @Test
    fun `asks for the sessions from the locale's first day of the week up to tomorrow`() = runTest {
        val repository = mockk<ReadingSessionRepository>()
        coEvery { repository.getBetween(any(), any()) } returns emptyList()

        GetReadingWeek(repository).await(DayOfWeek.SUNDAY, today.atTime(20, 0).toInstant(timeZone), timeZone)

        coVerify {
            repository.getBetween(
                LocalDate(2026, 12, 6).atStartOfDayIn(timeZone),
                LocalDate(2026, 12, 11).atStartOfDayIn(timeZone),
            )
        }
    }
}
