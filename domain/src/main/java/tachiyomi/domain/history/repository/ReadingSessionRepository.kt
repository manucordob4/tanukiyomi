package tachiyomi.domain.history.repository

import tachiyomi.domain.history.model.ReadingSession
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 */
interface ReadingSessionRepository {

    suspend fun insert(chapterId: Long, startedAt: Instant, duration: Long)

    /** Sessions started from [from] up to, but not at, [until], oldest first. */
    suspend fun getBetween(from: Instant, until: Instant): List<ReadingSession>

    suspend fun getByMangaId(mangaId: Long): List<ReadingSession>

    suspend fun getByMangaIds(mangaIds: List<Long>): List<ReadingSession>

    suspend fun deleteByChapterId(chapterId: Long)

    suspend fun deleteByMangaId(mangaId: Long)

    suspend fun deleteAll()
}
