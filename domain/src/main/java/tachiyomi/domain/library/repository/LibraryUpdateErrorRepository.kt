package tachiyomi.domain.library.repository

import kotlinx.coroutines.flow.Flow

/**
 * Tanukiyomi-specific file
 * The error each entry's last library update failed with.
 */
interface LibraryUpdateErrorRepository {
    /** Error messages by manga id. */
    fun subscribeAll(): Flow<Map<Long, String>>

    suspend fun upsert(mangaId: Long, message: String)

    suspend fun delete(mangaId: Long)
}
