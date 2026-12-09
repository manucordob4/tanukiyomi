// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, Jobobby04, Apache-2.0
package tachiyomi.data.library

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.data.Database
import tachiyomi.data.subscribeToList
import tachiyomi.domain.library.repository.LibraryUpdateErrorRepository

/**
 * Tanukiyomi-specific file
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class LibraryUpdateErrorRepositoryImpl(
    private val database: Database,
) : LibraryUpdateErrorRepository {

    override fun subscribeAll(): Flow<Map<Long, String>> {
        return database.library_update_errorQueries
            .getAll { mangaId, message -> mangaId to message }
            .subscribeToList()
            .map { it.toMap() }
    }

    override suspend fun upsert(mangaId: Long, message: String) {
        database.library_update_errorQueries.upsert(mangaId = mangaId, message = message)
    }

    override suspend fun delete(mangaId: Long) {
        database.library_update_errorQueries.delete(mangaId = mangaId)
    }
}
