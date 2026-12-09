package tachiyomi.data.hiddenmanga

import app.cash.sqldelight.async.coroutines.awaitAsList
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import tachiyomi.data.Database
import tachiyomi.data.subscribeToList
import tachiyomi.domain.hiddenmanga.model.HiddenManga
import tachiyomi.domain.hiddenmanga.repository.HiddenMangaRepository

/**
 * Tanukiyomi-specific file
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class HiddenMangaRepositoryImpl(
    private val database: Database,
) : HiddenMangaRepository {

    override fun subscribeAll(): Flow<List<HiddenManga>> {
        return database.hidden_mangaQueries.getAll(::HiddenManga).subscribeToList()
    }

    override suspend fun getAll(): List<HiddenManga> {
        return database.hidden_mangaQueries.getAll(::HiddenManga).awaitAsList()
    }

    override suspend fun insert(hidden: List<HiddenManga>) {
        database.transaction {
            hidden.forEach { database.hidden_mangaQueries.insert(source = it.source, url = it.url, title = it.title) }
        }
    }

    override suspend fun delete(source: Long, url: String) {
        database.hidden_mangaQueries.delete(source = source, url = url)
    }
}
