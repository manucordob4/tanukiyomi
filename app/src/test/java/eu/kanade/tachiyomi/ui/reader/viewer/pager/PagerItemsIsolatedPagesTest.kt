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
class PagerItemsIsolatedPagesTest {

    private fun config(firstPageAlone: Boolean) = PagerConfig(
        SimplePagedSettings(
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
        ),
        ReaderPreferences.ReaderTheme.WHITE,
    )

    private fun pairs(
        isolate: Set<Int>,
        firstPageAlone: Boolean = false,
        shift: Boolean = false,
        wide: Set<Int> = emptySet(),
    ): List<Pair<Int, Int?>> {
        val chapter = ReaderChapter(Chapter.create().copy(id = 1, chapterNumber = 1.0))
        val pages = (0..5).map { index ->
            ReaderPage(index).apply {
                this.chapter = chapter
                fullPage = index in wide
            }
        }
        chapter.state = ReaderChapter.State.Loaded(pages)

        val config = config(firstPageAlone)
        config.shiftDoublePage = shift
        val items = PagerItems(isReversed = false, config = config)
        items.pagesToIsolate += pages.filter { it.index in isolate }
        items.setChapters(ViewerChapters(chapter, null, null), forceTransition = false, currentPosition = 0)

        return items.joinedItems
            .filter { it.first is ReaderPage }
            .map { (it.first as ReaderPage).index to (it.second as? ReaderPage)?.index }
    }

    @Test
    fun `isolated page at an even index stands alone`() {
        pairs(isolate = setOf(2)) shouldBe listOf(0 to 1, 2 to null, 3 to 4, 5 to null)
    }

    @Test
    fun `isolated page at an odd index leaves the page before it alone too`() {
        pairs(isolate = setOf(1)) shouldBe listOf(0 to null, 1 to null, 2 to 3, 4 to 5)
    }

    @Test
    fun `isolated page after the first page alone`() {
        pairs(isolate = setOf(2), firstPageAlone = true) shouldBe
            listOf(0 to null, 1 to null, 2 to null, 3 to 4, 5 to null)
    }

    @Test
    fun `isolated page after a wide page`() {
        pairs(isolate = setOf(3), wide = setOf(1)) shouldBe
            listOf(0 to null, 1 to null, 2 to null, 3 to null, 4 to 5)
    }

    @Test
    fun `isolated page with shifted pages`() {
        pairs(isolate = setOf(2), shift = true) shouldBe listOf(0 to null, 1 to null, 2 to null, 3 to 4, 5 to null)
    }

    @Test
    fun `isolated wide page is left as a wide page`() {
        pairs(isolate = setOf(3), wide = setOf(3)) shouldBe listOf(0 to 1, 2 to null, 3 to null, 4 to 5)
    }

    @Test
    fun `isolated pages of an unloaded chapter are dropped`() {
        val chapter = ReaderChapter(Chapter.create().copy(id = 1, chapterNumber = 1.0))
        val other = ReaderChapter(Chapter.create().copy(id = 2, chapterNumber = 2.0))
        chapter.state = ReaderChapter.State.Loaded(listOf(ReaderPage(0).apply { this.chapter = chapter }))
        val stale = ReaderPage(0).apply { this.chapter = other }
        val config = config(firstPageAlone = false)
        val items = PagerItems(isReversed = false, config = config)
        items.pagesToIsolate += stale
        items.setChapters(ViewerChapters(chapter, null, null), forceTransition = false, currentPosition = 0)

        items.pagesToIsolate shouldBe emptySet()
    }

    @Test
    fun `wide page of the previous chapter keeps the pager on it`() {
        val previous = ReaderChapter(Chapter.create().copy(id = 1, chapterNumber = 1.0))
        val current = ReaderChapter(Chapter.create().copy(id = 2, chapterNumber = 2.0))
        listOf(previous, current).forEach { chapter ->
            chapter.state = ReaderChapter.State.Loaded((0..3).map { ReaderPage(it).apply { this.chapter = chapter } })
        }
        val items = PagerItems(isReversed = false, config = config(firstPageAlone = false))
        items.setChapters(ViewerChapters(current, previous, null), forceTransition = false, currentPosition = 0)
        val lastOfPrevious = previous.pages!!.last()
        val shown = items.joinedItems.indexOfFirst { it.second == lastOfPrevious }

        lastOfPrevious.fullPage = true
        val position = items.splitDoublePages(lastOfPrevious, shown)

        items.joinedItems[position!!].first shouldBe lastOfPrevious
    }

    @Test
    fun `wide page found before the shown pair leaves that pair together`() {
        val chapter = ReaderChapter(Chapter.create().copy(id = 1, chapterNumber = 1.0))
        val pages = (0..7).map { ReaderPage(it).apply { this.chapter = chapter } }
        chapter.state = ReaderChapter.State.Loaded(pages)
        val items = PagerItems(isReversed = false, config = config(firstPageAlone = false))
        items.setChapters(ViewerChapters(chapter, null, null), forceTransition = false, currentPosition = 0)
        val shown = items.joinedItems.indexOfFirst { it.first == pages[4] }

        pages[0].fullPage = true
        val position = items.splitDoublePages(pages[0], shown)

        items.joinedItems[position!!] shouldBe (pages[4] to pages[5])
        items.joinedItems.filter { it.first is ReaderPage }
            .map { (it.first as ReaderPage).index to (it.second as? ReaderPage)?.index } shouldBe
            listOf(0 to null, 1 to null, 2 to 3, 4 to 5, 6 to 7)
    }
}
