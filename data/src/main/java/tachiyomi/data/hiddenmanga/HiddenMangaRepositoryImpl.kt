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
import tachiyomi.domain.hiddenmanga.model.hiddenMangaNewerThanLocal
import tachiyomi.domain.hiddenmanga.repository.HiddenMangaRepository
import kotlin.time.Clock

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

    override suspend fun getAllWithDeleted(): List<HiddenManga> {
        return database.hidden_mangaQueries.getAllWithDeleted(::HiddenManga).awaitAsList()
    }

    override suspend fun insert(hidden: List<HiddenManga>) {
        val now = now()
        database.transaction {
            hidden.forEach { upsert(it.copy(lastModifiedAt = now, deleted = false)) }
        }
    }

    override suspend fun delete(source: Long, url: String) {
        database.hidden_mangaQueries.markDeleted(source = source, url = url, lastModifiedAt = now())
    }

    override suspend fun apply(entries: List<HiddenManga>) {
        if (entries.isEmpty()) return
        database.transaction {
            val newer = hiddenMangaNewerThanLocal(getAllWithDeleted(), entries)
            newer.forEach { upsert(it) }
        }
    }

    private suspend fun upsert(entry: HiddenManga) {
        database.hidden_mangaQueries.upsert(
            source = entry.source,
            url = entry.url,
            title = entry.title,
            lastModifiedAt = entry.lastModifiedAt,
            deleted = entry.deleted,
        )
    }

    private fun now() = Clock.System.now().toEpochMilliseconds()
}
