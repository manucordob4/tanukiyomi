package eu.kanade.tachiyomi.ui.reader.viewer.pager

import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter

/**
 * Tanukiyomi-specific file
 */
class PagerItemsFirstPageAloneTest {

    private fun pairs(firstPageAlone: Boolean, shift: Boolean = false): List<Pair<Int, Int?>> {
        val chapter = ReaderChapter(Chapter.create().copy(id = 1, chapterNumber = 1.0))
        val pages = (0..4).map { ReaderPage(it).apply { this.chapter = chapter } }
        chapter.state = ReaderChapter.State.Loaded(pages)

        val settings = SimplePagedSettings(
            dualPageSplit = false,
            dualPageInvert = false,
            dualPageRotateToFit = false,
            dualPageRotateToFitInvert = false,
            usePageTransitions = false,
            pageLayout = PagerConfig.PageLayout.DOUBLE_PAGES,
            invertDoublePages = false,
            centerMarginType = PagerConfig.CenterMarginType.NONE,
            disableZoomIn = false,
            doubleTapZoom = true,
            firstPageAlone = firstPageAlone,
            longPressZoom = false,
            detectSplitSpreads = false,
            doublePageScaleType = null,
            doublePageZoomStart = null,
            verticalInset = 0,
        )
        val config = PagerConfig(settings, ReaderPreferences.ReaderTheme.WHITE)
        config.shiftDoublePage = shift
        val items = PagerItems(isReversed = false, config = config)
        items.setChapters(ViewerChapters(chapter, null, null), forceTransition = false, currentPosition = 0)

        return items.joinedItems
            .filter { it.first is ReaderPage }
            .map { (it.first as ReaderPage).index to (it.second as? ReaderPage)?.index }
    }

    @Test
    fun `pages pair from the first one by default`() {
        pairs(firstPageAlone = false) shouldBe listOf(0 to 1, 2 to 3, 4 to null)
    }

    @Test
    fun `first page alone pairs from the second one`() {
        pairs(firstPageAlone = true) shouldBe listOf(0 to null, 1 to 2, 3 to 4)
    }

    @Test
    fun `shifting with the first page alone pairs it again`() {
        pairs(firstPageAlone = true, shift = true) shouldBe listOf(0 to 1, 2 to 3, 4 to null)
    }
}
