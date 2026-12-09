package tachiyomi.data.readinglist

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.data.InMemoryDatabase
import tachiyomi.data.backup.RestoreRepositoryImpl
import tachiyomi.data.chapter.ChapterRepositoryImpl
import tachiyomi.data.manga.MangaMergeRepositoryImpl
import tachiyomi.data.manga.MangaRepositoryImpl
import tachiyomi.data.track.TrackRepositoryImpl
import tachiyomi.domain.backup.model.RestoredManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.readinglist.model.ReadingListEntryKey
import tachiyomi.domain.readinglist.model.ReadingListSnapshot

/**
 * Tanukiyomi-specific file
 */
class ReadingListRepositoryTest {

    private val db = InMemoryDatabase()
    private val mangaRepository = MangaRepositoryImpl(db.database, db.driver)
    private val repository = ReadingListRepositoryImpl(db.database)
    private val restoreRepository = RestoreRepositoryImpl(
        database = db.database,
        mangaRepository = mangaRepository,
        chapterRepository = ChapterRepositoryImpl(db.database),
        trackRepository = TrackRepositoryImpl(db.database),
        mangaMergeRepository = MangaMergeRepositoryImpl(db.database),
    )

    @BeforeEach
    fun create() = runTest {
        db.create()
    }

    @AfterEach
    fun close() {
        db.close()
    }

    @Test
    fun `entries keep the order they were added and dragged into`() = runTest {
        val first = manga("/1")
        val second = manga("/2")
        val third = manga("/3")
        val listId = repository.create("List")

        repository.add(listId, listOf(first, second))
        repository.add(listId, listOf(third, first))
        titles(listId) shouldBe listOf("/1", "/2", "/3")

        repository.reorder(listId, listOf(third, first, second))
        titles(listId) shouldBe listOf("/3", "/1", "/2")

        repository.remove(listId, first)
        titles(listId) shouldBe listOf("/3", "/2")
    }

    @Test
    fun `a deleted list is hidden but kept for sync`() = runTest {
        val listId = repository.create("List")
        repository.add(listId, listOf(manga("/1")))

        repository.delete(listId)

        repository.subscribeLists().first().shouldBeEmpty()
        val snapshot = repository.getSnapshots().single()
        snapshot.deleted shouldBe true
        snapshot.entries.shouldBeEmpty()
    }

    @Test
    fun `a newer snapshot from another device replaces the list and its order`() = runTest {
        manga("/1")
        manga("/2")
        val listId = repository.create("List")
        val local = repository.getSnapshots().single()

        repository.apply(
            listOf(
                local.copy(
                    name = "Renamed",
                    lastModifiedAt = local.lastModifiedAt + 1,
                    entries = listOf(
                        ReadingListEntryKey(SOURCE, "/2"),
                        ReadingListEntryKey(SOURCE, "/missing"),
                        ReadingListEntryKey(SOURCE, "/1"),
                    ),
                ),
            ),
        )

        repository.subscribeLists().first().single().name shouldBe "Renamed"
        titles(listId) shouldBe listOf("/2", "/1")
    }

    @Test
    fun `a list from a backup is added with its entries`() = runTest {
        manga("/1")

        repository.apply(
            listOf(
                ReadingListSnapshot(
                    uid = 42,
                    name = "Backed up",
                    lastModifiedAt = 1,
                    deleted = false,
                    entries = listOf(ReadingListEntryKey(SOURCE, "/1")),
                ),
            ),
        )

        val list = repository.subscribeLists().first().single()
        list.name shouldBe "Backed up"
        titles(list.id) shouldBe listOf("/1")
    }

    private suspend fun titles(listId: Long) = repository.subscribeEntries(listId).first().map { it.url }

    private suspend fun manga(url: String): Long {
        val entry = RestoredManga(
            manga = Manga.create().copy(source = SOURCE, url = url, ogTitle = url),
            chapters = emptyList(),
            categoryIds = emptyList(),
            history = emptyList(),
            tracks = emptyList(),
            excludedScanlators = emptyList(),
        )
        restoreRepository.restoreManga(listOf(entry), isSync = false) { MangaUpdate(it.id) {} }
        return requireNotNull(mangaRepository.getMangaByUrlAndSourceId(url, SOURCE)).id
    }

    private companion object {
        const val SOURCE = 1L
    }
}
