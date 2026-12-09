package tachiyomi.domain.history.interactor

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga

/**
 * Tanukiyomi-specific file
 */
class GetNextChaptersTest {

    private val manga = Manga.create().copy(id = 1L)

    // Source order 0 is the newest chapter, so ids 1..5 are in reading order.
    private val chapters = (1L..5L).map { id ->
        Chapter.create().copy(id = id, mangaId = 1L, sourceOrder = 5 - id, read = id <= 2)
    }

    private var resumeFromFurthestRead = false

    private val libraryPreferences = mockk<LibraryPreferences>().also {
        every { it.resumeFromFurthestRead } returns mockk<Preference<Boolean>>().also { pref ->
            every { pref.get() } answers { resumeFromFurthestRead }
        }
    }

    private val getNextChapters = GetNextChapters(
        getChaptersByMangaId = mockk<GetChaptersByMangaId>().also {
            coEvery { it.await(1L, applyScanlatorFilter = true) } returns chapters
        },
        getMergedChaptersByMangaId = mockk(),
        getManga = mockk<GetManga>().also { coEvery { it.await(1L) } returns manga },
        historyRepository = mockk(),
        libraryPreferences = libraryPreferences,
    )

    // Hides the descending-sorted odd ids, to check the result keeps reading order.
    private val hideOdd = ChapterViewFilter { _, list -> list.filter { it.id % 2 == 0L }.sortedByDescending { it.id } }

    @Test
    fun `skips chapters the filter hides and keeps reading order`() = runTest {
        getNextChapters.await(1L, fromChapterId = 2L, onlyUnread = false, chapterFilter = hideOdd)
            .map { it.id } shouldBe listOf(4L)
        getNextChapters.await(1L, chapterFilter = hideOdd).map { it.id } shouldBe listOf(4L)
    }

    @Test
    fun `falls back to every chapter when the filter hides all of them`() = runTest {
        val hideAll = ChapterViewFilter { _, _ -> emptyList() }
        getNextChapters.await(1L, fromChapterId = 2L, onlyUnread = false, chapterFilter = hideAll)
            .map { it.id } shouldBe listOf(3L, 4L, 5L)
    }

    @Test
    fun `without a filter nothing changes`() = runTest {
        getNextChapters.await(1L, fromChapterId = 2L, onlyUnread = false).map { it.id } shouldBe listOf(3L, 4L, 5L)
    }

    @Test
    fun `strips unread mask when onlyUnread is true so other filters still apply`() = runTest {
        val readFilteredManga = manga.copy(chapterFlags = Manga.CHAPTER_SHOW_READ or Manga.CHAPTER_SHOW_BOOKMARKED)
        val mockGetManga = mockk<GetManga>().also { coEvery { it.await(1L) } returns readFilteredManga }
        val interactor = GetNextChapters(
            getChaptersByMangaId = mockk<GetChaptersByMangaId>().also {
                coEvery { it.await(1L, applyScanlatorFilter = true) } returns chapters.map {
                    it.copy(bookmark = it.id == 4L)
                }
            },
            getMergedChaptersByMangaId = mockk(),
            getManga = mockGetManga,
            historyRepository = mockk(),
            libraryPreferences = libraryPreferences,
        )
        val filter = ChapterViewFilter { m, list ->
            val withUnread = if (m.unreadFilter != tachiyomi.core.common.preference.TriState.DISABLED) {
                emptyList()
            } else {
                list.filter { it.bookmark }
            }
            withUnread
        }
        interactor.await(1L, onlyUnread = true, chapterFilter = filter).map { it.id } shouldBe listOf(4L)
    }

    @Test
    fun `resumes after the furthest read chapter when enabled`() = runTest {
        // The last chapter read was 1, but 2 is the furthest read one.
        getNextChapters.await(1L, fromChapterId = 1L, onlyUnread = false).map { it.id } shouldBe listOf(2L, 3L, 4L, 5L)

        resumeFromFurthestRead = true
        getNextChapters.await(1L, fromChapterId = 1L, onlyUnread = false).map { it.id } shouldBe listOf(3L, 4L, 5L)
        getNextChapters.await(1L, fromChapterId = 1L, onlyUnread = false, chapterFilter = hideOdd)
            .map { it.id } shouldBe listOf(4L)
    }

    @Test
    fun `afterFurthestRead skips past a read chapter behind unread ones`() {
        val readOrder = chapters.map { it.copy(read = it.id == 3L) }
        readOrder.afterFurthestRead().map { it.id } shouldBe listOf(4L, 5L)
        readOrder.map { it.copy(read = false) }.afterFurthestRead().map { it.id } shouldBe listOf(1L, 2L, 3L, 4L, 5L)
        readOrder.map { it.copy(read = true) }.afterFurthestRead() shouldBe emptyList()
    }
}
