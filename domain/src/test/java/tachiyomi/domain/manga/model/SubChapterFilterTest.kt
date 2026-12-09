// Adapted from https://github.com/mihonapp/mihon/pull/3034
// Copyright SecretX33, Apache-2.0
package tachiyomi.domain.manga.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.chapter.model.Chapter

/**
 * Tanukiyomi-specific file
 */
class SubChapterFilterTest {

    private fun chapter(number: Double) = Chapter.create().copy(chapterNumber = number)

    private fun manga(flags: Long) = Manga.create().copy(chapterFlags = flags)

    @Nested
    inner class IsSubChapterPredicate {

        @Test
        fun `Whole chapter numbers are not sub-chapters`() {
            chapter(0.0).isSubChapter shouldBe false
            chapter(1.0).isSubChapter shouldBe false
            chapter(100.0).isSubChapter shouldBe false
        }

        @Test
        fun `Fractional chapter numbers are sub-chapters`() {
            chapter(0.5).isSubChapter shouldBe true
            chapter(1.1).isSubChapter shouldBe true
            chapter(1.001).isSubChapter shouldBe true
            chapter(999.5).isSubChapter shouldBe true
        }

        @Test
        fun `Unrecognized chapters are never sub-chapters`() {
            chapter(-1.0).isSubChapter shouldBe false
            chapter(-0.5).isSubChapter shouldBe false
        }
    }

    @Nested
    inner class Flags {

        @Test
        fun `Sub-chapter mask overlaps no other chapter flag`() {
            val otherMasks = listOf(
                Manga.CHAPTER_SORT_DIR_MASK,
                Manga.CHAPTER_UNREAD_MASK,
                Manga.CHAPTER_DOWNLOADED_MASK,
                Manga.CHAPTER_BOOKMARKED_MASK,
                Manga.CHAPTER_SORTING_MASK,
                Manga.CHAPTER_DISPLAY_MASK,
            )
            otherMasks.forEach { (it and Manga.CHAPTER_SUB_CHAPTER_MASK) shouldBe 0L }
        }

        @Test
        fun `Volume grouping mask overlaps no other chapter flag`() {
            val otherMasks = listOf(
                Manga.CHAPTER_SORT_DIR_MASK,
                Manga.CHAPTER_UNREAD_MASK,
                Manga.CHAPTER_DOWNLOADED_MASK,
                Manga.CHAPTER_BOOKMARKED_MASK,
                Manga.CHAPTER_SUB_CHAPTER_MASK,
                Manga.CHAPTER_SORTING_MASK,
                Manga.CHAPTER_DISPLAY_MASK,
            )
            otherMasks.forEach { (it and Manga.CHAPTER_GROUPING_MASK) shouldBe 0L }
            manga(Manga.CHAPTER_GROUP_BY_VOLUME or Manga.CHAPTER_SHOW_UNREAD).chapterGrouping shouldBe
                Manga.CHAPTER_GROUP_BY_VOLUME
        }

        @Test
        fun `Flags map to the filter state`() {
            manga(0L).subChapterFilter shouldBe TriState.DISABLED
            manga(Manga.CHAPTER_SHOW_SUB_CHAPTER).subChapterFilter shouldBe TriState.ENABLED_IS
            manga(Manga.CHAPTER_SHOW_NOT_SUB_CHAPTER).subChapterFilter shouldBe TriState.ENABLED_NOT
        }

        @Test
        fun `Raw value ignores other flags`() {
            val flags = Manga.CHAPTER_SHOW_NOT_SUB_CHAPTER or
                Manga.CHAPTER_SHOW_UNREAD or
                Manga.CHAPTER_SHOW_BOOKMARKED or
                Manga.CHAPTER_SORTING_NUMBER
            manga(flags).subChapterFilterRaw shouldBe Manga.CHAPTER_SHOW_NOT_SUB_CHAPTER
            manga(flags).unreadFilter shouldBe TriState.ENABLED_IS
        }
    }

    @Nested
    inner class ApplyFilterIntegration {

        private val chapters = listOf(chapter(-1.0), chapter(1.0), chapter(1.5), chapter(2.0), chapter(5.99))

        private fun filtered(state: TriState) =
            chapters.filter { applyFilter(state) { it.isSubChapter } }.map { it.chapterNumber }

        @Test
        fun `DISABLED shows all chapters`() {
            filtered(TriState.DISABLED) shouldBe listOf(-1.0, 1.0, 1.5, 2.0, 5.99)
        }

        @Test
        fun `ENABLED_IS shows only sub-chapters`() {
            filtered(TriState.ENABLED_IS) shouldBe listOf(1.5, 5.99)
        }

        @Test
        fun `ENABLED_NOT hides sub-chapters and keeps unrecognized ones`() {
            filtered(TriState.ENABLED_NOT) shouldBe listOf(-1.0, 1.0, 2.0)
        }
    }
}
