package eu.kanade.tachiyomi.ui.reader.viewer.pager

import android.content.Context
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidColorFilter
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.children
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.viewpager.widget.ViewPager
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.setting.GeneralSettings
import eu.kanade.tachiyomi.ui.reader.viewer.LocalPageColorFilter
import eu.kanade.tachiyomi.ui.reader.viewer.PagedSettings
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPageImageView.ZoomStartPosition
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.collectChanges
import eu.kanade.tachiyomi.ui.reader.viewer.mouseWheelInput
import eu.kanade.tachiyomi.ui.reader.viewer.position
import eu.kanade.tachiyomi.util.system.readerBackgroundColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.app.di.appGraph
import tachiyomi.core.common.util.system.logcat
import tachiyomi.core.common.util.system.representativeColor
import kotlin.math.min

/**
 * Implementation of a [Viewer] to display pages with a [ViewPager].
 */
@Suppress("LeakingThis")
abstract class PagerViewer(val activity: ReaderActivity) : Viewer {

    val graph by lazy { activity.appGraph }
    val downloadManager by lazy { graph.downloadManager }

    val scope = MainScope()

    /**
     * View pager used by this viewer. It's abstract to implement L2R, R2L and vertical pagers on
     * top of this class.
     */
    val pager = createPager()

    private val settingsViewModel = activity.settingsViewModel

    /**
     * Settings every paged viewer uses, like scale mode on images or tap zones.
     */
    val paged: PagedSettings
        get() = settingsViewModel.paged.value

    /**
     * Settings only the pager viewers use, like splitting double pages.
     */
    val simplePaged: SimplePagedSettings
        get() = settingsViewModel.simplePaged.value

    /**
     * Settings shared by every viewer, like allow taps or page transitions.
     */
    val general: GeneralSettings
        get() = settingsViewModel.general.value

    // SY -->
    val config = PagerConfig(simplePaged, general.theme)
    // SY <--

    val imageZoomType: ZoomStartPosition
        get() = paged.page.zoomStart.position(
            auto = /* TNK --> */ autoZoomStart /* TNK <-- */,
        )

    // TNK -->
    private val autoZoomStart: ZoomStartPosition
        get() = when (this) {
            is L2RPagerViewer -> ZoomStartPosition.LEFT
            is R2LPagerViewer -> ZoomStartPosition.RIGHT
            else -> ZoomStartPosition.CENTER
        }

    /** Where two pages shown together and wide pages start zoomed. */
    val spreadZoomType: ZoomStartPosition
        get() = simplePaged.doublePageZoomStart?.position(autoZoomStart) ?: imageZoomType
    // TNK <--

    private val pagerItems = PagerItems(isReversed = this is R2LPagerViewer, /* SY --> */ config /* SY <-- */)

    /**
     * Adapter of the pager.
     */
    private val adapter = PagerViewerAdapter(this, pagerItems)

    // TNK -->

    /**
     * Page whose panel cursor should be reset once the pager settles, so it doesn't visibly snap
     * back to full view while sliding out.
     */
    private var pendingPanelReset: ReaderPage? = null

    /**
     * Page to open on its last panel when it becomes active, set when moving backwards turns the page.
     */
    private var pendingEnterLastPanel: ReaderPage? = null

    /** Draws the book page turn's curl over horizontal pagers. */
    private val pageCurl = if (this !is VerticalPagerViewer) PageCurlView(activity) else null
    // TNK <--

    private val tracker = PagerPageTracker(activity, pagerItems, ::setChaptersInternal) { page, forward ->
        // TNK -->
        val holder = getPageHolder(page)
        holder?.onPageSelected(forward)
        if (pendingEnterLastPanel == page) {
            holder?.enterAtLastPanel()
        }
        pendingEnterLastPanel = null
        // TNK <--
    }

    // SY -->

    /**
     * Currently active item. It can be a chapter page or a chapter transition.
     */
    val currentPage: Any?
        get() = tracker.currentPage
    // SY <--

    private val pagerListener = object : ViewPager.SimpleOnPageChangeListener() {
        override fun onPageSelected(position: Int) {
            // SY -->
            if (pager.isRestoring) return
            // SY <--
            if (!activity.isScrollingThroughPages) {
                activity.hideMenu()
            }
            /* TNK --> */ onPageChange(position) /* TNK <-- */
        }

        override fun onPageScrollStateChanged(state: Int) {
            tracker.isIdle = state == ViewPager.SCROLL_STATE_IDLE
            // TNK -->
            if (tracker.isIdle) resetPendingPanelCursor()
            if (tracker.isIdle) pageCurl?.stop()
            // TNK <--
        }
    }

    init {
        pager.isVisible = false // Don't layout the pager yet
        pager.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        pager.isFocusable = false
        pager.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        pager.offscreenPageLimit = 1
        pager.id = R.id.reader_pager
        pager.adapter = adapter
        pager.addOnPageChangeListener(pagerListener)
        pager.tapListener = { event ->
            val viewPosition = IntArray(2)
            pager.getLocationOnScreen(viewPosition)
            val viewPositionRelativeToWindow = IntArray(2)
            pager.getLocationInWindow(viewPositionRelativeToWindow)
            val pos = Offset(
                (event.rawX - viewPosition[0] + viewPositionRelativeToWindow[0]) / pager.width,
                (event.rawY - viewPosition[1] + viewPositionRelativeToWindow[1]) / pager.height,
            )
            activity.onViewerTap(pos)
        }
        pager.longTapListener = f@{ /* TNK --> */ event /* TNK <-- */ ->
            // TNK -->
            // The page actions stay a long tap away while the menu shows
            if (simplePaged.longPressZoom && !activity.viewModel.state.value.menuVisible) {
                val holder = (tracker.currentPage as? ReaderPage)?.let(::getPageHolder)
                val x = event.x + pager.scrollX - (holder?.left ?: 0)
                val y = event.y + pager.scrollY - (holder?.top ?: 0)
                if (holder != null && holder.holdZoom(x, y)) {
                    pager.liftListener = holder::releaseHoldZoom
                    return@f true
                }
            }
            // TNK <--
            if (activity.viewModel.state.value.menuVisible || general.longTapEnabled) {
                // SY -->
                val item = pagerItems.joinedItems.getOrNull(pager.currentItem)
                val firstPage = item?.first as? ReaderPage
                val secondPage = item?.second as? ReaderPage
                if (firstPage is ReaderPage) {
                    activity.onPageLongTap(firstPage, secondPage)
                    return@f true
                }
                // SY <--
            }
            false
        }

        settingsViewModel.general.collectChanges(scope) { old, new ->
            // SY -->
            config.applyTheme(new.theme)
            // SY <--
            if (
                old != null &&
                (
                    old.theme != new.theme /* TNK --> */ ||
                        old.backgroundStyle != new.backgroundStyle ||
                        old.dimPaperAtNight != new.dimPaperAtNight /* TNK <-- */
                    )
            ) {
                refreshAdapter()
                // SY -->
                activity.reloadChapters(config.doublePages)
                // SY <--
            }
        }
        settingsViewModel.simplePaged.collectChanges(scope) { old, new ->
            // SY -->
            config.applySettings(new)
            // Split and double pages exclude each other, so toggling split rejoins the pages like a layout change
            if (
                old != null &&
                (
                    old.pageLayout != new.pageLayout ||
                        old.dualPageSplit != new.dualPageSplit /* TNK --> */ ||
                        old.firstPageAlone != new.firstPageAlone /* TNK <-- */
                    )
            ) {
                activity.reloadChapters(config.doublePages)
            }
            // SY <--
            if (old != null) {
                refreshAdapter()
            }
            if (old?.dualPageSplit != new.dualPageSplit && !new.dualPageSplit) {
                cleanupPageSplit()
            }
        }
        // TNK -->
        settingsViewModel.preferences.pageTransitionDuration.changes()
            .onEach(pager::setScrollDuration)
            .launchIn(scope)
        if (this !is VerticalPagerViewer) {
            settingsViewModel.preferences.bookPageTurn.changes()
                .onEach { bookTurn ->
                    // Pages before the shown one turn over a left spine, so they're drawn on top
                    val spineOnLeft = this !is R2LPagerViewer
                    val transformer = if (bookTurn) {
                        BookPageTransformer(
                            spineOnLeft,
                            // The colour a page without its own background shows at rest, like a chapter transition
                            {
                                pageBackgroundColor.value?.takeIf { general.automaticBackground }
                                    ?: activity.baseContext.readerBackgroundColor(general.theme)
                            },
                            pageCurl,
                        )
                    } else {
                        null
                    }
                    pager.setPageTransformer(spineOnLeft, transformer)
                    if (bookTurn) {
                        pageCurl?.prepare()
                    } else {
                        pageCurl?.stop()
                        pager.children.forEach { it.resetBookTurn() }
                    }
                }
                .launchIn(scope)
        }
        // TNK <--
        settingsViewModel.paged.collectChanges(scope) { old, new ->
            if (old != null && old.page != new.page) {
                refreshAdapter()
            }
        }
    }

    override fun destroy() {
        super.destroy()
        scope.cancel()
        // TNK -->
        pageCurl?.release()
        // TNK <--
    }

    /**
     * Creates a new ViewPager.
     */
    abstract fun createPager(): Pager

    /** The page images' colours, for holders made later - see [LocalPageColorFilter]. */
    var pageColorFilter: ColorFilter? = null
        private set

    @Composable
    override fun Content(modifier: Modifier) {
        val filter = LocalPageColorFilter.current
        val pageFilter = remember(filter) { filter?.asAndroidColorFilter() }
        SideEffect {
            pageColorFilter = pageFilter
            // The pager keeps every page it holds as a child.
            pager.children.filterIsInstance<PagerPageHolder>().forEach { it.pageColorFilter = pageFilter }
        }
        AndroidView(
            factory = { context ->
                DisallowInterceptBarrier(context).apply {
                    addView(pager)
                    // TNK -->
                    pageCurl?.let(::addView)
                    // TNK <--
                }
            },
            modifier = modifier.mouseWheelInput(this),
        )
    }

    override fun zoomBy(factor: Float, focus: Offset) {
        val holder = (tracker.currentPage as? ReaderPage)?.let(::getPageHolder) ?: return
        holder.zoomBy(
            factor = factor,
            x = focus.x + pager.scrollX - holder.left,
            y = focus.y + pager.scrollY - holder.top,
        )
    }

    /**
     * Returns the PagerPageHolder for the provided page
     */
    private fun getPageHolder(page: ReaderPage): PagerPageHolder? =
        pager.children
            // SY -->
            .filterIsInstance<PagerPageHolder>()
            .firstOrNull { it.item.first == page || it.item.second == page }
    // SY <--

    // SY -->
    fun onPageChange(position: Int) {
        // TNK -->
        // Queues the panel cursor of the page the pager leaves to reset
        val previous = tracker.currentPage
        val page = adapter.items.getOrNull(position)
        // The colour around a chapter transition stays the page's before it
        val extraPage = pagerItems.joinedItems.getOrNull(position)?.second as? ReaderPage
        (page as? ReaderPage)?.let { cachedBackground(it, extraPage) }
            ?.let { pageBackgroundColor.value = it.representativeColor() }
        if (page != null && page != previous) {
            (previous as? ReaderPage)?.let { pendingPanelReset = it }
            // Without a page transition the pager never leaves idle, so reset straight away
            if (tracker.isIdle) resetPendingPanelCursor()
        }
        // TNK <--
        tracker.onPageChange(position)
        // TNK -->
        checkSpreadPairing(position)
        // TNK <--
    }
    // SY <--

    // TNK -->

    /** Chapters already re-paired for a spread, so differing spreads in one chapter can't flip it back and forth. */
    private val spreadPairedChapterIds = mutableSetOf<Long>()

    /** The check for the pair shown and the next one, replaced when another pair is shown. */
    private var spreadCheckJob: Job? = null

    /**
     * Shifts the double pages once per chapter when a pair's second page is the first half of a spread whose
     * other half sits in the next pair. Checks the pair after the shown one too, so that pair is fixed before
     * it's reached rather than changing in front of the reader.
     */
    private fun checkSpreadPairing(position: Int) {
        spreadCheckJob?.cancel()
        if (!config.doublePages || !config.detectSplitSpreads) return
        val isR2L = (this is R2LPagerViewer) xor config.invertDoublePages
        spreadCheckJob = scope.launch {
            // R2L keeps its pairs in reverse, so the next pair read sits before the shown one
            for (candidate in listOf(position, position + readingStep)) {
                if (isolateIfSplitSpreadFollows(candidate, isR2L)) break
            }
        }
    }

    private val readingStep get() = if (isReversed) -1 else 1

    /** Whether the first page of the pair at [position] was shown alone because its partner starts a split spread. */
    private suspend fun isolateIfSplitSpreadFollows(position: Int, isR2L: Boolean): Boolean {
        val (firstItem, secondItem) = pagerItems.joinedItems.getOrNull(position) ?: return false
        val first = firstItem as? ReaderPage ?: return false
        val second = secondItem as? ReaderPage ?: return false
        if (first is InsertPage || second is InsertPage) return false
        val chapterId = first.chapter.chapter.id ?: return false
        if (chapterId in spreadPairedChapterIds) return false
        val next = first.chapter.pages?.getOrNull(second.index + 1) ?: return false
        // Pages still loading are checked once they're ready, as long as the pair is shown
        combine(first.statusFlow, second.statusFlow, next.statusFlow) { statuses -> statuses }
            .first { statuses -> statuses.all { it == Page.State.Ready } }
        val misPaired = withContext(Dispatchers.Default) {
            try {
                PageSpreadDetector.isSpread(second, next, isR2L) &&
                    !PageSpreadDetector.isSpread(first, second, isR2L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A guess that can't be made leaves the pairs as they are rather than closing the reader
                logcat(LogPriority.ERROR, e) { "Spread check failed" }
                false
            }
        }
        val shown = pager.currentItem
        val stillNear = listOf(shown, shown + readingStep).any { pagerItems.joinedItems.getOrNull(it)?.first == first }
        val chapters = activity.viewModel.state.value.viewerChapters
        if (!misPaired || !stillNear || chapters == null || !spreadPairedChapterIds.add(chapterId)) return false
        // Rather than shifting every pair, that first page stands alone: nothing is skipped or shown twice, the
        // spread comes right after it and other chapters keep their pairs
        pagerItems.pagesToIsolate += first
        // Through the tracker, so a pager still settling isn't reset under a page turn
        setChapters(chapters)
        return true
    }
    // TNK <--

    /**
     * Tells this viewer to set the given [chapters] as active. If the pager is currently idle,
     * it sets the chapters immediately, otherwise they are saved and set when it becomes idle.
     */
    override fun setChapters(chapters: ViewerChapters) {
        tracker.setChapters(chapters)
    }

    /**
     * Sets the active [chapters] on this pager.
     */
    private fun setChaptersInternal(chapters: ViewerChapters) {
        // TNK -->
        // The pages are rebuilt, so a turn in progress would freeze on a captured page that no longer exists
        pageCurl?.stop()
        // TNK <--
        // Remove listener so the change in item doesn't trigger it
        pager.removeOnPageChangeListener(pagerListener)

        // SY -->
        val forceTransition =
            general.alwaysShowChapterTransition ||
                adapter.items.getOrNull(pager.currentItem) is ChapterTransition
        // SY <--
        adapter.setChapters(chapters, forceTransition)

        // Layout the pager once a chapter is being set
        if (pager.isGone) {
            logcat { "Pager first layout" }
            val pages = chapters.currChapter.pages ?: return
            moveToPage(pages[min(chapters.currChapter.requestedPage, pages.lastIndex)])
            pager.isVisible = true
        }

        pager.addOnPageChangeListener(pagerListener)
        // Manually call onPageChange to update the UI
        /* TNK --> */ onPageChange(pager.currentItem) /* TNK <-- */
    }

    /**
     * Tells this viewer to move to the given [page].
     */
    override fun moveToPage(page: ReaderPage) {
        val position = /* SY --> */pagerItems.joinedItems.indexOfFirst { it.first == page || it.second == page } /* SY <-- */
        if (position != -1) {
            val currentPosition = pager.currentItem
            pager.setCurrentItem(position, true)
            // manually call onPageChange since ViewPager listener is not triggered in this case
            if (currentPosition == position) {
                /* TNK --> */ onPageChange(position) /* TNK <-- */
            } /* SY --> */else {
                // Call this since with double shift onPageChange wont get called (it shouldn't)
                // Instead just update the page count in ui
                val joinedItem = pagerItems.joinedItems.firstOrNull { it.first == page || it.second == page }
                activity.onPageSelected(
                    joinedItem?.first as? ReaderPage ?: page,
                    joinedItem?.second != null,
                )
            }
            /* SY <-- */
        } else {
            logcat { "Page $page not found in adapter" }
        }
    }

    /**
     * Whether pages run right to left, so moving forward goes left.
     */
    protected open val isReversed = false

    override fun moveForward() = if (isReversed) moveLeft() else moveRight()

    override fun moveBackward() = if (isReversed) moveRight() else moveLeft()

    /**
     * Moves to the page at the right.
     */
    private fun moveRight() {
        val holder = (tracker.currentPage as? ReaderPage)?.let(::getPageHolder)
        // TNK -->
        if (stepPanel(holder, forward = !isReversed)) return
        // TNK <--
        if (pager.currentItem != adapter.count - 1) {
            if (holder != null && /* TNK --> */ canNavigateToPan(holder) /* TNK <-- */ && holder.canPanRight()) {
                holder.panRight()
            } else {
                /* TNK --> */ turnPage(pager.currentItem + 1, forward = !isReversed) /* TNK <-- */
            }
        }
    }

    /**
     * Moves to the page at the left.
     */
    private fun moveLeft() {
        val holder = (tracker.currentPage as? ReaderPage)?.let(::getPageHolder)
        // TNK -->
        if (stepPanel(holder, forward = isReversed)) return
        // TNK <--
        if (pager.currentItem != 0) {
            if (holder != null && /* TNK --> */ canNavigateToPan(holder) /* TNK <-- */ && holder.canPanLeft()) {
                holder.panLeft()
            } else {
                /* TNK --> */ turnPage(pager.currentItem - 1, forward = isReversed) /* TNK <-- */
            }
        }
    }

    // TNK -->

    /**
     * Steps the panel cursor of [holder] when panel navigation is enabled. Returns true if the
     * move was consumed and the page must not turn.
     */
    private fun stepPanel(holder: PagerPageHolder?, forward: Boolean): Boolean {
        if (holder == null || !paged.page.panelNavigation) return false
        return if (forward) holder.stepPanelForward() else holder.stepPanelBackward()
    }

    /**
     * Panning would otherwise take over the page turn after the last panel.
     */
    private fun canNavigateToPan(holder: PagerPageHolder): Boolean =
        paged.navigateToPan && !(paged.page.panelNavigation && holder.hasPanels)

    private fun turnPage(position: Int, forward: Boolean) {
        if (paged.page.panelNavigation && !forward) {
            pendingEnterLastPanel = adapter.items.getOrNull(position) as? ReaderPage
        }
        pager.setCurrentItem(position, simplePaged.usePageTransitions)
    }

    private fun resetPendingPanelCursor() {
        pendingPanelReset?.let { getPageHolder(it)?.resetPanelCursor() }
        pendingPanelReset = null
    }
    // TNK <--

    // TNK -->

    /**
     * Automatic backgrounds already worked out, so a page coming back into view shows its own at once. A page shown
     * with another has the pair's background, so pairs are kept apart from the page alone.
     */
    private val pageBackgrounds = object : LinkedHashMap<Pair<ReaderPage, ReaderPage?>, Drawable>(0, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<ReaderPage, ReaderPage?>, Drawable>?) =
            size > MAX_CACHED_BACKGROUNDS
    }

    /** The solid backgrounds of each chapter's pages so far, to keep a chapter on one colour. */
    private val chapterColors = mutableMapOf<Long, MutableList<Int>>()

    /** The colour standing for the shown page's automatic background, painted behind the pages and system bars. */
    override val pageBackgroundColor = MutableStateFlow<Int?>(null)

    fun cachedBackground(page: ReaderPage, extraPage: ReaderPage?): Drawable? =
        synchronized(pageBackgrounds) { pageBackgrounds[page to extraPage] }

    /**
     * [background], unless it is a grey close to the colour most of [page]'s chapter has, such as a scan's grey
     * border on a chapter of white pages; then that colour, so the background doesn't change for nothing.
     */
    fun stabilizedBackground(page: ReaderPage, background: Drawable): Drawable {
        val color = (background as? ColorDrawable)?.color ?: return background
        val chapterId = page.chapter.chapter.id ?: return background
        val usual = synchronized(chapterColors) {
            val seen = chapterColors.getOrPut(chapterId) { mutableListOf() }
            val usual = seen.groupingBy { it }.eachCount().maxByOrNull { it.value }
                ?.takeIf { it.value >= MIN_PAGES_FOR_USUAL_COLOR && it.value * 10 >= seen.size * 6 }
                ?.key
            seen += color
            usual
        }
        return if (usual != null && usual != color && color.isGreyNear(usual)) ColorDrawable(usual) else background
    }

    /** Keeps [background] for [page] and, when it's the page on screen, shows its colour around it. */
    fun onPageBackground(page: ReaderPage, extraPage: ReaderPage?, background: Drawable) {
        synchronized(pageBackgrounds) { pageBackgrounds[page to extraPage] = background }
        if (adapter.items.getOrNull(pager.currentItem) == page) {
            pageBackgroundColor.value = background.representativeColor()
        }
    }

    private fun Int.isGreyNear(other: Int): Boolean {
        fun Int.luminance() = (0.299f * Color.red(this) + 0.587f * Color.green(this) + 0.114f * Color.blue(this)) / 255f
        fun Int.saturation(): Float {
            val high = maxOf(Color.red(this), Color.green(this), Color.blue(this))
            val low = minOf(Color.red(this), Color.green(this), Color.blue(this))
            return if (high == 0) 0f else (high - low) / high.toFloat()
        }
        return saturation() < MAX_GREY_SATURATION &&
            other.saturation() < MAX_GREY_SATURATION &&
            kotlin.math.abs(luminance() - other.luminance()) < MAX_GREY_LUMINANCE_GAP
    }
    // TNK <--

    /**
     * Resets the adapter in order to recreate all the views. Used when a image configuration is
     * changed.
     */
    private fun refreshAdapter() {
        // TNK -->
        pageCurl?.stop()
        // A changed style or theme makes the backgrounds worked out so far stale
        synchronized(pageBackgrounds) { pageBackgrounds.clear() }
        synchronized(chapterColors) { chapterColors.clear() }
        pageBackgroundColor.value = null
        // TNK <--
        val currentItem = pager.currentItem
        adapter.refresh()
        pager.adapter = adapter
        pager.setCurrentItem(currentItem, false)
    }

    fun onPageSplit(currentPage: ReaderPage, newPage: InsertPage) {
        activity.runOnUiThread {
            // Need to insert on UI thread else images will go blank
            adapter.onPageSplit(currentPage, newPage)
        }
    }

    private fun cleanupPageSplit() {
        adapter.cleanupPageSplit()
    }

    // SY -->
    fun setChaptersDoubleShift(chapters: ViewerChapters) {
        setChaptersInternal(chapters)
    }

    fun updateShifting(page: ReaderPage? = null) {
        pagerItems.pageToShift = page ?: pagerItems.joinedItems.getOrNull(pager.currentItem)?.first as? ReaderPage
    }

    fun splitDoublePages(currentPage: ReaderPage) {
        adapter.splitDoublePages(currentPage)
    }

    // SY <--
}

/**
 * Keeps [requestDisallowInterceptTouchEvent] from reaching Compose. Its interop filter cancels the
 * gesture when a child re-allows intercepting mid-drag, which stops a zoomed page from handing the
 * drag to the pager at its edge.
 */
private class DisallowInterceptBarrier(context: Context) : FrameLayout(context) {
    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) = Unit
}

// TNK -->
private const val MAX_CACHED_BACKGROUNDS = 64
private const val MIN_PAGES_FOR_USUAL_COLOR = 3
private const val MAX_GREY_SATURATION = 0.15f
private const val MAX_GREY_LUMINANCE_GAP = 0.35f
// TNK <--
