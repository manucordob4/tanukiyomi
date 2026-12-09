package tachiyomi.data.readinglist

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import tachiyomi.data.Database
import tachiyomi.data.manga.MangaMapper
import tachiyomi.data.subscribeToList
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.readinglist.model.ReadingList
import tachiyomi.domain.readinglist.model.ReadingListEntryKey
import tachiyomi.domain.readinglist.model.ReadingListSnapshot
import tachiyomi.domain.readinglist.model.newerThanLocal
import tachiyomi.domain.readinglist.repository.ReadingListRepository
import kotlin.random.Random
import kotlin.time.Clock

/**
 * Tanukiyomi-specific file
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class ReadingListRepositoryImpl(
    private val database: Database,
) : ReadingListRepository {

    override fun subscribeLists(): Flow<List<ReadingList>> {
        return database.reading_listQueries.getLists(::ReadingList).subscribeToList()
    }

    override fun subscribeEntries(listId: Long): Flow<List<Manga>> {
        return database.reading_listQueries.getEntries(listId, MangaMapper::mapManga).subscribeToList()
    }

    override suspend fun create(name: String): Long {
        return database.reading_listQueries
            .insertList(uid = newUid(), name = name, lastModifiedAt = now(), deleted = 0)
            .awaitAsOne()
    }

    override suspend fun rename(listId: Long, name: String) {
        database.reading_listQueries.updateList(name = name, lastModifiedAt = now(), deleted = null, id = listId)
    }

    override suspend fun delete(listId: Long) {
        database.transaction {
            database.reading_listQueries.deleteEntries(listId)
            database.reading_listQueries.updateList(name = null, lastModifiedAt = now(), deleted = 1, id = listId)
        }
    }

    override suspend fun add(listId: Long, mangaIds: List<Long>) {
        database.transaction {
            mangaIds.forEach { database.reading_listQueries.insertEntry(listId = listId, mangaId = it) }
            touch(listId)
        }
    }

    override suspend fun remove(listId: Long, mangaId: Long) {
        database.transaction {
            database.reading_listQueries.deleteEntry(listId = listId, mangaId = mangaId)
            touch(listId)
        }
    }

    override suspend fun reorder(listId: Long, orderedMangaIds: List<Long>) {
        database.transaction {
            orderedMangaIds.forEachIndexed { index, mangaId ->
                database.reading_listQueries.setEntryPosition(position = index.toLong(), listId = listId, mangaId = mangaId)
            }
            touch(listId)
        }
    }

    override suspend fun getSnapshots(): List<ReadingListSnapshot> {
        val entriesByListId = database.reading_listQueries
            .getEntryKeys { listId, source, url -> listId to ReadingListEntryKey(source, url) }
            .awaitAsList()
            .groupBy({ it.first }, { it.second })
        return database.reading_listQueries.getAllLists().awaitAsList().map { list ->
            ReadingListSnapshot(
                uid = list.uid,
                name = list.name,
                lastModifiedAt = list.last_modified_at,
                deleted = list.deleted != 0L,
                entries = entriesByListId[list.id].orEmpty(),
            )
        }
    }

    override suspend fun apply(snapshots: List<ReadingListSnapshot>) {
        val newer = newerThanLocal(getSnapshots(), snapshots)
        if (newer.isEmpty()) return
        database.transaction {
            newer.forEach { snapshot ->
                val deleted = if (snapshot.deleted) 1L else 0L
                val localId = database.reading_listQueries.getListByUid(snapshot.uid).awaitAsOneOrNull()?.id
                val listId = if (localId == null) {
                    database.reading_listQueries
                        .insertList(snapshot.uid, snapshot.name, snapshot.lastModifiedAt, deleted)
                        .awaitAsOne()
                } else {
                    database.reading_listQueries.updateList(snapshot.name, snapshot.lastModifiedAt, deleted, localId)
                    database.reading_listQueries.deleteEntries(localId)
                    localId
                }
                snapshot.entries.forEach { entry ->
                    val manga = database.mangaQueries.getMangaByUrlAndSource(entry.source, entry.url).awaitAsOneOrNull()
                        ?: return@forEach
                    database.reading_listQueries.insertEntry(listId = listId, mangaId = manga.id)
                }
            }
        }
    }

    private suspend fun touch(listId: Long) {
        database.reading_listQueries.updateList(name = null, lastModifiedAt = now(), deleted = null, id = listId)
    }

    private fun now() = Clock.System.now().toEpochMilliseconds()

    private fun newUid() = Random.nextLong(1, Long.MAX_VALUE)
}
