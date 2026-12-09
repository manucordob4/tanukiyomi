package tachiyomi.domain.hiddenmanga.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.hiddenmanga.model.HiddenManga

/**
 * Tanukiyomi-specific file
 */
interface HiddenMangaRepository {
    fun subscribeAll(): Flow<List<HiddenManga>>

    suspend fun getAll(): List<HiddenManga>

    /** Every entry, including those shown again, for backups and sync. */
    suspend fun getAllWithDeleted(): List<HiddenManga>

    suspend fun insert(hidden: List<HiddenManga>)

    suspend fun delete(source: Long, url: String)

    /** Takes each entry of [entries] that is newer than the local one, see [tachiyomi.domain.hiddenmanga.model.hiddenMangaNewerThanLocal]. */
    suspend fun apply(entries: List<HiddenManga>)
}
