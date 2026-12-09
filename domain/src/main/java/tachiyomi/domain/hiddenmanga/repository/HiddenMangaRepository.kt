package tachiyomi.domain.hiddenmanga.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.hiddenmanga.model.HiddenManga

/**
 * Tanukiyomi-specific file
 */
interface HiddenMangaRepository {
    fun subscribeAll(): Flow<List<HiddenManga>>

    suspend fun getAll(): List<HiddenManga>

    suspend fun insert(hidden: List<HiddenManga>)

    suspend fun delete(source: Long, url: String)
}
