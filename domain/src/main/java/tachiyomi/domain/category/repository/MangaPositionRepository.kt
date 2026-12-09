package tachiyomi.domain.category.repository

import kotlinx.coroutines.flow.Flow

/**
 * Tanukiyomi-specific file
 * Where each entry sits in the manual order of the categories it is in.
 */
interface MangaPositionRepository {

    /** Category id to the position of each of its entries. */
    fun getAllAsFlow(): Flow<Map<Long, Map<Long, Long>>>

    /** Manga id to its position in each of its categories. */
    suspend fun getByMangaIds(mangaIds: List<Long>): Map<Long, Map<Long, Long>>

    /** Puts the entries of [categoryId] in the order of [orderedMangaIds]. */
    suspend fun reorder(categoryId: Long, orderedMangaIds: List<Long>)
}
