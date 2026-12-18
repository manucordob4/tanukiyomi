package tachiyomi.domain.history.repository

import tachiyomi.domain.history.model.ReadingDay
import tachiyomi.domain.history.model.ReadingSession
import tachiyomi.domain.history.model.ReadingTotals
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 */
interface ReadingSessionRepository {

    suspend fun insert(chapterId: Long, startedAt: Instant, duration: Long)

    /** Sessions started from [from] up to, but not at, [until], oldest first. */
    suspend fun getBetween(from: Instant, until: Instant): List<ReadingSession>

    /** The days with reading since [from], oldest first, by the date in the device's time zone. */
    suspend fun getDaysSince(from: Instant): List<ReadingDay>

    suspend fun getTotalsSince(from: Instant): ReadingTotals

    suspend fun getByMangaId(mangaId: Long): List<ReadingSession>

    suspend fun getByMangaIds(mangaIds: List<Long>): List<ReadingSession>

    /**
     * Moves the sessions of [fromMangaId] to [toMangaId]. Those of a chapter in [toChapterIds] move onto the chapter
     * it maps to; the rest keep their old chapter.
     */
    suspend fun moveToManga(fromMangaId: Long, toMangaId: Long, toChapterIds: Map<Long, Long>)

    suspend fun deleteByChapterId(chapterId: Long)

    suspend fun deleteByMangaId(mangaId: Long)

    suspend fun deleteAll()
}
