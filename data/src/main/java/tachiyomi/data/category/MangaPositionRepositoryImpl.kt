package tachiyomi.data.category

import app.cash.sqldelight.async.coroutines.awaitAsList
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.data.Database
import tachiyomi.data.subscribeToList
import tachiyomi.domain.category.repository.MangaPositionRepository

/**
 * Tanukiyomi-specific file
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class MangaPositionRepositoryImpl(
    private val database: Database,
) : MangaPositionRepository {

    override fun getAllAsFlow(): Flow<Map<Long, Map<Long, Long>>> {
        return database.manga_categoryQueries
            .getPositions()
            .subscribeToList()
            .map { rows ->
                rows.groupBy({ it.category_id }, { it.manga_id to it.position })
                    .mapValues { (_, positions) -> positions.toMap() }
            }
    }

    override suspend fun getByMangaIds(mangaIds: List<Long>): Map<Long, Map<Long, Long>> {
        return database.manga_categoryQueries
            .getPositionsByMangaIds(mangaIds)
            .awaitAsList()
            .groupBy({ it.manga_id }, { it.category_id to it.position })
            .mapValues { (_, positions) -> positions.toMap() }
    }

    override suspend fun reorder(categoryId: Long, orderedMangaIds: List<Long>) {
        database.transaction {
            orderedMangaIds.forEachIndexed { index, mangaId ->
                database.manga_categoryQueries.setPosition(
                    position = index.toLong(),
                    mangaId = mangaId,
                    categoryId = categoryId,
                )
            }
        }
    }
}
