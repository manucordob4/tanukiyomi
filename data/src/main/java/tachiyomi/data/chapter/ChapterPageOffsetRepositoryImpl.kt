package tachiyomi.data.chapter

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.data.Database
import tachiyomi.domain.chapter.repository.ChapterPageOffsetRepository

/**
 * Tanukiyomi-specific file
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class ChapterPageOffsetRepositoryImpl(
    private val database: Database,
) : ChapterPageOffsetRepository {

    override suspend fun get(chapterId: Long): Double {
        return database.chapterQueries.getLastPageOffset(chapterId).awaitAsOneOrNull() ?: 0.0
    }

    override suspend fun set(chapterId: Long, offset: Double) {
        database.chapterQueries.setLastPageOffset(offset = offset, chapterId = chapterId)
    }

    override suspend fun getByMangaIds(mangaIds: List<Long>): Map<Long, Map<String, Double>> {
        return database.chapterQueries
            .getLastPageOffsetsByMangaIds(mangaIds)
            .awaitAsList()
            .groupBy({ it.manga_id }, { it.remote_url to it.user_last_page_offset })
            .mapValues { (_, offsets) -> offsets.toMap() }
    }
}
