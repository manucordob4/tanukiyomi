package tachiyomi.data.history

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.datetime.LocalDate
import tachiyomi.data.Database
import tachiyomi.domain.history.model.ReadingDay
import tachiyomi.domain.history.model.ReadingSession
import tachiyomi.domain.history.model.ReadingTotals
import tachiyomi.domain.history.repository.ReadingSessionRepository
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class ReadingSessionRepositoryImpl(
    private val database: Database,
) : ReadingSessionRepository {

    override suspend fun insert(chapterId: Long, startedAt: Instant, duration: Long) {
        database.reading_sessionQueries.insert(
            startedAt = startedAt.toEpochMilliseconds(),
            duration = duration,
            chapterId = chapterId,
        )
    }

    override suspend fun getBetween(from: Instant, until: Instant): List<ReadingSession> {
        return database.reading_sessionQueries
            .getBetween(from.toEpochMilliseconds(), until.toEpochMilliseconds(), ::mapReadingSession)
            .awaitAsList()
    }

    override suspend fun getDaysSince(from: Instant): List<ReadingDay> {
        return database.reading_sessionQueries
            .getDaysSince(from.toEpochMilliseconds()) { day, chapters, manga, duration ->
                ReadingDay(LocalDate.parse(day!!), chapters.toInt(), manga.toInt(), duration ?: 0)
            }
            .awaitAsList()
    }

    override suspend fun getTotalsSince(from: Instant): ReadingTotals {
        return database.reading_sessionQueries
            .getTotalsSince(from.toEpochMilliseconds()) { chapters, manga, duration ->
                ReadingTotals(chapters.toInt(), manga.toInt(), duration ?: 0)
            }
            .awaitAsOne()
    }

    override suspend fun getByMangaId(mangaId: Long): List<ReadingSession> {
        return database.reading_sessionQueries
            .getByMangaId(mangaId, ::mapReadingSession)
            .awaitAsList()
    }

    override suspend fun getByMangaIds(mangaIds: List<Long>): List<ReadingSession> {
        return database.reading_sessionQueries
            .getByMangaIds(mangaIds, ::mapReadingSession)
            .awaitAsList()
    }

    override suspend fun moveToManga(fromMangaId: Long, toMangaId: Long, toChapterIds: Map<Long, Long>) {
        database.transaction {
            toChapterIds.forEach { (fromChapterId, toChapterId) ->
                database.reading_sessionQueries.moveChapter(
                    toMangaId = toMangaId,
                    toChapterId = toChapterId,
                    fromMangaId = fromMangaId,
                    fromChapterId = fromChapterId,
                )
            }
            database.reading_sessionQueries.moveManga(toMangaId = toMangaId, fromMangaId = fromMangaId)
        }
    }

    override suspend fun deleteByChapterId(chapterId: Long) {
        database.reading_sessionQueries.deleteByChapterId(chapterId)
    }

    override suspend fun deleteByMangaId(mangaId: Long) {
        database.reading_sessionQueries.deleteByMangaId(mangaId)
    }

    override suspend fun deleteAll() {
        database.reading_sessionQueries.deleteAll()
    }

    private fun mapReadingSession(mangaId: Long?, chapterId: Long, startedAt: Long, duration: Long): ReadingSession {
        return ReadingSession(mangaId, chapterId, Instant.fromEpochMilliseconds(startedAt), duration)
    }
}
