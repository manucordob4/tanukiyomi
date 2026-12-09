package tachiyomi.domain.readinglist.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.readinglist.model.ReadingList
import tachiyomi.domain.readinglist.model.ReadingListSnapshot

/**
 * Tanukiyomi-specific file
 */
interface ReadingListRepository {

    fun subscribeLists(): Flow<List<ReadingList>>

    /** The entries of [listId] in their order. */
    fun subscribeEntries(listId: Long): Flow<List<Manga>>

    suspend fun create(name: String): Long

    suspend fun rename(listId: Long, name: String)

    suspend fun delete(listId: Long)

    /** Adds the entries not in the list yet at its end. */
    suspend fun add(listId: Long, mangaIds: List<Long>)

    suspend fun remove(listId: Long, mangaId: Long)

    suspend fun reorder(listId: Long, orderedMangaIds: List<Long>)

    /** Every list, deleted ones included, for backups and sync. */
    suspend fun getSnapshots(): List<ReadingListSnapshot>

    /** Takes the snapshots newer than the local lists; entries this device doesn't have are left out. */
    suspend fun apply(snapshots: List<ReadingListSnapshot>)
}
