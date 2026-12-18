package tachiyomi.data.history

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import tachiyomi.data.InMemoryDatabase
import tachiyomi.domain.history.model.MangaReadingTotals
import tachiyomi.domain.history.model.ReadingDay
import tachiyomi.domain.history.model.ReadingTotals
import tachiyomi.domain.history.model.toMangaReadingTotals
import tachiyomi.domain.history.model.toReadingDays
import java.nio.file.Files
import java.nio.file.Path
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 */
class ReadingSessionTest {

    private val db = InMemoryDatabase()
    private val repository = ReadingSessionRepositoryImpl(db.database)
    private val madrid = TimeZone.of("Europe/Madrid")

    @AfterEach
    fun close() {
        db.close()
    }

    @Test
    fun `a session counts for the local day it started on`() = runTest {
        create()
        // 23:30 UTC is already the next day in Madrid
        repository.insert(chapterId = 11, startedAt = Instant.parse("2026-01-10T23:30:00Z"), duration = 60_000)
        repository.insert(chapterId = 11, startedAt = Instant.parse("2026-01-11T10:00:00Z"), duration = 30_000)
        repository.insert(chapterId = 21, startedAt = Instant.parse("2026-01-11T11:00:00Z"), duration = 10_000)
        repository.insert(chapterId = 12, startedAt = Instant.parse("2026-01-11T23:00:00Z"), duration = 5_000)

        val sessions = repository.getBetween(madridTime("2026-01-11T00:00"), madridTime("2026-01-13T00:00"))

        sessions.toReadingDays(madrid) shouldContainExactly listOf(
            ReadingDay(LocalDate(2026, 1, 11), chapters = 2, manga = 2, duration = 100_000),
            ReadingDay(LocalDate(2026, 1, 12), chapters = 1, manga = 1, duration = 5_000),
        )
    }

    @Test
    fun `the range leaves out a session at its end`() = runTest {
        create()
        repository.insert(chapterId = 11, startedAt = madridTime("2026-01-12T00:00"), duration = 1_000)

        repository.getBetween(madridTime("2026-01-11T00:00"), madridTime("2026-01-12T00:00")).shouldBeEmpty()
    }

    @Test
    fun `the days and totals since a moment match the sessions'`() = runTest {
        create()
        // At noon UTC, so the day is the same in any time zone the test runs in
        repository.insert(chapterId = 11, startedAt = Instant.parse("2026-01-10T12:00:00Z"), duration = 1_000)
        repository.insert(chapterId = 11, startedAt = Instant.parse("2026-01-11T12:00:00Z"), duration = 2_000)
        repository.insert(chapterId = 21, startedAt = Instant.parse("2026-01-11T12:30:00Z"), duration = 4_000)
        repository.insert(chapterId = 12, startedAt = Instant.parse("2026-01-12T12:00:00Z"), duration = 8_000)
        val from = Instant.parse("2026-01-11T00:00:00Z")

        repository.getDaysSince(from) shouldContainExactly
            repository.getBetween(from, Instant.DISTANT_FUTURE).toReadingDays(TimeZone.currentSystemDefault())
        repository.getTotalsSince(from) shouldBe ReadingTotals(chapters = 3, manga = 2, duration = 14_000)
    }

    @Test
    fun `an entry's totals cover its own sessions`() = runTest {
        create()
        repository.insert(chapterId = 11, startedAt = madridTime("2026-01-11T09:00"), duration = 1_000)
        repository.insert(chapterId = 12, startedAt = madridTime("2026-01-11T21:00"), duration = 2_000)
        repository.insert(chapterId = 11, startedAt = madridTime("2026-01-14T09:00"), duration = 4_000)
        repository.insert(chapterId = 21, startedAt = madridTime("2026-01-01T09:00"), duration = 8_000)

        repository.getByMangaId(1).toMangaReadingTotals(madrid) shouldBe MangaReadingTotals(
            duration = 7_000,
            days = 2,
            firstStartedAt = madridTime("2026-01-11T09:00"),
            lastStartedAt = madridTime("2026-01-14T09:00"),
        )
    }

    @Test
    fun `a deleted chapter keeps its sessions and a deleted entry leaves them without one`() = runTest {
        create()
        db.execute("PRAGMA foreign_keys = ON")
        repository.insert(chapterId = 11, startedAt = madridTime("2026-01-11T09:00"), duration = 1_000)
        repository.insert(chapterId = 21, startedAt = madridTime("2026-01-11T10:00"), duration = 1_000)

        db.execute("DELETE FROM chapter WHERE id = 11")
        db.execute("DELETE FROM manga WHERE id = 2")

        val sessions = repository.getBetween(madridTime("2026-01-11T00:00"), madridTime("2026-01-12T00:00"))
        sessions.map { it.mangaId to it.chapterId } shouldContainExactly listOf(1L to 11L, null to 21L)
    }

    @Test
    fun `deleting by chapter, by entry and everything removes the matching sessions`() = runTest {
        create()
        listOf(11L, 12L, 21L, 22L).forEach {
            repository.insert(chapterId = it, startedAt = madridTime("2026-01-11T09:00"), duration = 1_000)
        }

        repository.deleteByChapterId(11)
        sessionChapterIds() shouldContainExactly listOf(12L, 21L, 22L)

        repository.deleteByMangaId(2)
        sessionChapterIds() shouldContainExactly listOf(12L)

        repository.deleteAll()
        sessionChapterIds().shouldBeEmpty()
    }

    @Test
    fun `moving an entry's sessions maps the matched chapters and keeps the rest`() = runTest {
        create()
        repository.insert(chapterId = 11, startedAt = madridTime("2026-01-11T09:00"), duration = 1_000)
        repository.insert(chapterId = 12, startedAt = madridTime("2026-01-11T10:00"), duration = 1_000)

        repository.moveToManga(fromMangaId = 1, toMangaId = 2, toChapterIds = mapOf(11L to 21L))

        repository.getByMangaId(1).shouldBeEmpty()
        repository.getByMangaId(2).map { it.chapterId } shouldContainExactly listOf(21L, 12L)
    }

    @Test
    fun `the migration turns each history row with a read into one session`() = runTest {
        create()
        insertHistory(chapterId = 11, readAt = 1_700_000_000_000L, readDuration = 90_000)
        insertHistory(chapterId = 12, readAt = null, readDuration = 5_000)
        insertHistory(chapterId = 21, readAt = 0, readDuration = 5_000)
        db.execute("DROP TABLE reading_session")

        Files.readString(Path.of("src/main/sqldelight/tachiyomi/migrations/62.sqm"))
            .split(";")
            .filter { it.isNotBlank() }
            .forEach { db.execute(it) }

        repository.getByMangaId(1).map { Triple(it.chapterId, it.startedAt.toEpochMilliseconds(), it.duration) }
            .shouldContainExactly(listOf(Triple(11L, 1_700_000_000_000L, 90_000L)))
        repository.getByMangaId(2).shouldBeEmpty()
    }

    private fun madridTime(localDateTime: String): Instant = LocalDateTime.parse(localDateTime).toInstant(madrid)

    private suspend fun sessionChapterIds(): List<Long> =
        repository.getBetween(Instant.fromEpochMilliseconds(0), Instant.DISTANT_FUTURE).map { it.chapterId }

    /** Entries 1 and 2, with chapters 11 and 12, and 21 and 22. */
    private suspend fun create() {
        db.create()
        for (mangaId in 1..2) {
            db.execute(
                """
                INSERT INTO manga (
                    id, source_id, remote_url, remote_title, remote_status, remote_update_strategy, remote_memo,
                    user_favorite_at, user_notes, user_reader_flags, user_chapter_flags,
                    state_chapter_fetch_interval, state_initialized
                ) VALUES ($mangaId, 1, '/m$mangaId', 'm', 0, 0, X'7B7D', NULL, '', 0, 0, 0, 0)
                """.trimIndent(),
            )
            for (chapterId in listOf(mangaId * 10 + 1, mangaId * 10 + 2)) {
                db.execute(
                    """
                    INSERT INTO chapter (
                        id, manga_id, remote_url, remote_name, remote_chapter_number, remote_order, remote_memo,
                        user_read, user_bookmark, user_last_page_read, state_date_fetch
                    ) VALUES ($chapterId, $mangaId, '/ch$chapterId', 'ch$chapterId', 1.0, 1, X'7B7D', 1, 0, 0, 0)
                    """.trimIndent(),
                )
            }
        }
    }

    private suspend fun insertHistory(chapterId: Long, readAt: Long?, readDuration: Long) {
        db.execute(
            "INSERT INTO history (manga_id, chapter_id, read_at, read_duration) " +
                "VALUES (${chapterId / 10}, $chapterId, ${readAt ?: "NULL"}, $readDuration)",
        )
    }
}
