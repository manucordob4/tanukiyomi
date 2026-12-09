package tachiyomi.data.chapter

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.data.InMemoryDatabase
import tachiyomi.data.backup.RestoreRepositoryImpl
import tachiyomi.data.manga.MangaMergeRepositoryImpl
import tachiyomi.data.manga.MangaRepositoryImpl
import tachiyomi.data.track.TrackRepositoryImpl
import tachiyomi.domain.backup.model.RestoredManga
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate

/**
 * Tanukiyomi-specific file
 */
class ChapterPageOffsetRepositoryTest {

    private val db = InMemoryDatabase()
    private val mangaRepository = MangaRepositoryImpl(db.database, db.driver)
    private val chapterRepository = ChapterRepositoryImpl(db.database)
    private val offsetRepository = ChapterPageOffsetRepositoryImpl(db.database)
    private val restoreRepository = RestoreRepositoryImpl(
        database = db.database,
        mangaRepository = mangaRepository,
        chapterRepository = chapterRepository,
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
    fun `a saved offset is a change sync picks up`() = runTest {
        restore(isSync = false, lastPageRead = 3, offset = 0.0)
        val chapter = localChapter()

        offsetRepository.set(chapter.id, 0.4)

        offsetRepository.get(chapter.id) shouldBe 0.4
        localChapter().version shouldBe chapter.version + 1
    }

    @Test
    fun `moving the last page read drops the offset into the old page`() = runTest {
        restore(isSync = false, lastPageRead = 3, offset = 0.4)
        val chapter = localChapter()

        db.database.chapterQueries.update(
            userRead = null,
            userBookmark = null,
            userLastPageRead = 4,
            stateDateFetch = null,
            id = chapter.id,
        )

        offsetRepository.get(chapter.id) shouldBe 0.0
        localChapter().version shouldBe chapter.version + 1
    }

    @Test
    fun `a restore brings the offset with a new chapter`() = runTest {
        restore(isSync = false, lastPageRead = 3, offset = 0.4)

        offsetRepository.getByMangaIds(listOf(localManga().id)) shouldBe mapOf(localManga().id to mapOf(URL to 0.4))
    }

    @Test
    fun `a file restore keeps the local offset unless the backup is further on`() = runTest {
        restore(isSync = false, lastPageRead = 3, offset = 0.4)

        restore(isSync = false, lastPageRead = 3, offset = 0.9, read = true)
        offsetRepository.get(localChapter().id) shouldBe 0.4

        restore(isSync = false, lastPageRead = 5, offset = 0.2)
        offsetRepository.get(localChapter().id) shouldBe 0.2
    }

    @Test
    fun `a sync restore takes the offset with the page`() = runTest {
        restore(isSync = false, lastPageRead = 5, offset = 0.4)

        restore(isSync = true, lastPageRead = 2, offset = 0.7, version = localChapter().version + 1)

        localChapter().lastPageRead shouldBe 2
        offsetRepository.get(localChapter().id) shouldBe 0.7
    }

    private suspend fun restore(isSync: Boolean, lastPageRead: Int, offset: Double, read: Boolean = false, version: Long = 0) {
        val chapter = Chapter.create().copy(url = URL, name = "c1", read = read, lastPageRead = lastPageRead, version = version)
        val entry = RestoredManga(
            manga = Manga.create().copy(source = SOURCE, url = "/m", ogTitle = "m"),
            chapters = listOf(chapter),
            categoryIds = emptyList(),
            history = emptyList(),
            tracks = emptyList(),
            excludedScanlators = emptyList(),
            chapterPageOffsets = mapOf(URL to offset),
        )
        restoreRepository.restoreManga(listOf(entry), isSync) { MangaUpdate(it.id) {} }
        mangaRepository.resetIsSyncing()
        chapterRepository.resetIsSyncing()
    }

    private suspend fun localManga(): Manga = requireNotNull(mangaRepository.getMangaByUrlAndSourceId("/m", SOURCE))

    private suspend fun localChapter(): Chapter = chapterRepository.getChapterByMangaId(localManga().id).single()

    private companion object {
        const val SOURCE = 1L
        const val URL = "/c1"
    }
}
