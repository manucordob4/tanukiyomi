package tachiyomi.domain.chapter.interactor

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.manga.interactor.GetMergeSettings
import tachiyomi.domain.manga.model.MergeSettings

/**
 * TNK-specific file
 */
class GetMergedChaptersByMangaIdTest {

    private fun chapter(id: Long, mangaId: Long, sourceOrder: Long) =
        Chapter.create().copy(id = id, mangaId = mangaId, sourceOrder = sourceOrder)

    @Test
    fun `Concatenate reads each entry to its end before the next one`() = runTest {
        // As the query returns them: grouped by entry priority, then by each entry's own order
        val firstEntry = listOf(chapter(1, 10, 0), chapter(2, 10, 1), chapter(3, 10, 2))
        val sequel = listOf(chapter(4, 20, 0), chapter(5, 20, 1))

        val chapterRepository = mockk<ChapterRepository>()
        coEvery {
            chapterRepository.getDedupedMergedChapters(1, MergeSettings.CHAPTER_SORT_NONE, false)
        } returns firstEntry + sequel
        val getMergeSettings = mockk<GetMergeSettings>()
        coEvery { getMergeSettings.await(1) } returns MergeSettings(1, MergeSettings.CHAPTER_SORT_CONCATENATE, null)

        val chapters = GetMergedChaptersByMangaId(chapterRepository, getMergeSettings).await(1)

        chapters.map { it.id } shouldBe listOf(4L, 5L, 1L, 2L, 3L)
        chapters.map { it.sourceOrder } shouldBe listOf(0L, 1L, 2L, 3L, 4L)
    }
}
