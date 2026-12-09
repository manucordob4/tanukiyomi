package tachiyomi.data.category

import io.kotest.matchers.shouldBe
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
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 */
class MangaPositionRepositoryTest {

    private val db = InMemoryDatabase()
    private val mangaRepository = MangaRepositoryImpl(db.database, db.driver)
    private val positionRepository = MangaPositionRepositoryImpl(db.database)
    private val restoreRepository = RestoreRepositoryImpl(
        database = db.database,
        mangaRepository = mangaRepository,
        chapterRepository = ChapterRepositoryImpl(db.database),
        trackRepository = TrackRepositoryImpl(db.database),
        mangaMergeRepository = MangaMergeRepositoryImpl(db.database),
    )
    private val categoryId = 1L
    private val otherCategoryId = 2L

    @BeforeEach
    fun create() = runTest {
        db.create()
        db.database.categoryQueries.insert(name = "a", flags = 0)
        db.database.categoryQueries.insert(name = "b", flags = 0)
    }

    @AfterEach
    fun close() {
        db.close()
    }

    @Test
    fun `a new entry goes to the end of the category`() = runTest {
        val first = add("/1")
        val second = add("/2")

        positionsInCategory() shouldBe mapOf(first to 0L, second to 1L)
    }

    @Test
    fun `reordering puts the entries in the given order`() = runTest {
        val first = add("/1")
        val second = add("/2")
        val third = add("/3")

        positionRepository.reorder(categoryId, listOf(third, first, second))

        positionsInCategory() shouldBe mapOf(third to 0L, first to 1L, second to 2L)
    }

    @Test
    fun `an entry keeps its position when it is added to another category`() = runTest {
        val first = add("/1")
        val second = add("/2")
        positionRepository.reorder(categoryId, listOf(second, first))

        mangaRepository.setMangaCategories(second, listOf(categoryId, otherCategoryId))

        positionsInCategory() shouldBe mapOf(second to 0L, first to 1L)
    }

    @Test
    fun `an entry taken out of every category leaves them`() = runTest {
        val first = add("/1")

        mangaRepository.setMangaCategories(first, emptyList())

        positionRepository.getByMangaIds(listOf(first)) shouldBe emptyMap()
    }

    @Test
    fun `reordering is a change sync picks up`() = runTest {
        val first = add("/1")
        val second = add("/2")
        val versionBefore = mangaRepository.getMangaById(first).version

        positionRepository.reorder(categoryId, listOf(second, first))

        mangaRepository.getMangaById(first).version shouldBe versionBefore + 1
    }

    @Test
    fun `a restore puts the entry at its backed up position`() = runTest {
        add("/1")
        val restored = add("/2", positions = mapOf(categoryId to -1L))

        positionsInCategory()[restored] shouldBe -1L
    }

    private suspend fun positionsInCategory() = positionRepository.getByMangaIds(listOf(1L, 2L, 3L))
        .mapNotNull { (mangaId, positions) -> positions[categoryId]?.let { mangaId to it } }
        .toMap()

    private suspend fun add(url: String, positions: Map<Long, Long> = emptyMap()): Long {
        val entry = RestoredManga(
            manga = Manga.create().copy(source = 1L, url = url, ogTitle = url, favoriteAt = Instant.fromEpochSeconds(1)),
            chapters = emptyList(),
            categoryIds = listOf(categoryId),
            history = emptyList(),
            tracks = emptyList(),
            excludedScanlators = emptyList(),
            categoryPositions = positions,
        )
        restoreRepository.restoreManga(listOf(entry), isSync = false) { MangaUpdate(it.id) {} }
        return requireNotNull(mangaRepository.getMangaByUrlAndSourceId(url, 1L)).id
    }
}
