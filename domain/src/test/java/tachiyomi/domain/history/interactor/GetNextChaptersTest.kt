package tachiyomi.domain.history.interactor

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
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

    private val getNextChapters = GetNextChapters(
        getChaptersByMangaId = mockk<GetChaptersByMangaId>().also {
            coEvery { it.await(1L, applyScanlatorFilter = true) } returns chapters
        },
        getMergedChaptersByMangaId = mockk(),
        getManga = mockk<GetManga>().also { coEvery { it.await(1L) } returns manga },
        historyRepository = mockk(),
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
}
