package eu.kanade.tachiyomi.ui.reader.viewer.webtoon

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidColorFilter
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.view.children
import androidx.core.view.doOnLayout
import androidx.core.view.doOnNextLayout
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.WebtoonLayoutManager
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.setting.GeneralSettings
import eu.kanade.tachiyomi.ui.reader.viewer.LocalPageColorFilter
import eu.kanade.tachiyomi.ui.reader.viewer.LongStripSettings
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPageImageView
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.collectChanges
import eu.kanade.tachiyomi.ui.reader.viewer.mouseWheelInput
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import mihon.app.di.appGraph
import tachiyomi.core.common.util.system.logcat
import tachiyomi.core.common.util.system.representativeColor
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Implementation of a [Viewer] to display pages with a [RecyclerView].
 */
class WebtoonViewer(
    val activity: ReaderActivity,
    val isContinuous: Boolean = true,
    // SY -->
    private val tapByPage: Boolean = false,
    // SY <--
) : Viewer {

    val graph by lazy { activity.appGraph }
    val downloadManager by lazy { graph.downloadManager }
    val readerPreferences by lazy { graph.readerPreferences }

    private val scope = MainScope()

    /**
     * Recycler view used by this viewer.
     */
    val recycler = WebtoonRecyclerView(activity)

    /**
     * Frame containing the recycler view.
     */
    private val frame = WebtoonFrame(activity)

    /**
     * Distance to scroll when the user taps on one side of the recycler view.
     */
    private val scrollDistance /* TNK --> */
        get() = activity.resources.displayMetrics.heightPixels *
            activity.settingsViewModel.preferences.webtoonScrollDistance.get() / 100
    /* TNK <-- */

    /**
     * Layout manager of the recycler view.
     */
    private val layoutManager = WebtoonLayoutManager(activity, /* TNK --> */ activity.resources.displayMetrics.heightPixels * 3 / 4 /* TNK <-- */)

    private val settingsViewModel = activity.settingsViewModel

    /**
     * Settings every long strip viewer uses, like crop image borders.
     */
    val longStrip: LongStripSettings
        get() = settingsViewModel.longStrip.value

    /**
     * Settings only the webtoon viewers use, like side padding or tap zones.
     */
    val simpleLongStrip: SimpleLongStripSettings
        get() = settingsViewModel.simpleLongStrip.value

    /**
     * Settings shared by every viewer, like allow taps or page transitions.
     */
    val general: GeneralSettings
        get() = settingsViewModel.general.value

    private val webtoonItems = WebtoonItems()

    /**
     * Adapter of the recycler view.
     */
    private val adapter = WebtoonAdapter(this, webtoonItems)

    private val tracker = WebtoonPageTracker(
        activity,
        webtoonItems,
        readerPreferences.readerHideThreshold.get().threshold,
    )

    // SY -->

    /**
     * Currently active item. It can be a chapter page or a chapter transition.
     */
    val currentPage: Any?
        get() = tracker.currentPage
    // SY <--

    init {
        recycler.sidePaddingPercent = simpleLongStrip.page.sidePadding
        recycler.setItemViewCacheSize(RECYCLER_VIEW_CACHE_SIZE)
        recycler.isVisible = false // Don't let the recycler layout yet
        recycler.layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        recycler.isFocusable = false
        recycler.itemAnimator = null
        recycler.layoutManager = layoutManager
        recycler.adapter = adapter
        // TNK -->
        // Drawn under the rows so it also fills the side padding outside each page view
        recycler.addItemDecoration(
            object : RecyclerView.ItemDecoration() {
                override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
                    parent.children.forEach { child ->
                        val holder = parent.getChildViewHolder(child) as? WebtoonPageHolder
                        val background = holder?.automaticBackground ?: return@forEach
                        // Through the gap left under a page outside continuous mode too
                        val gap = (child.layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin ?: 0
                        background.setBounds(0, child.top, parent.width, child.bottom + gap)
                        background.draw(c)
                    }
                }
            },
        )
        // TNK <--
        recycler.addOnScrollListener(
            object : RecyclerView.OnScrollListener() {
                // TNK -->
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    // The reader moved on before the page to scroll into was shown. Not on any scroll, as pages
                    // laid out above it while loading scroll the list too.
                    if (newState == RecyclerView.SCROLL_STATE_DRAGGING) pendingPageOffset = null
                }
                // TNK <--

                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    onScrolled()
                    // TNK -->
                    refreshPageBackgroundColor()
                    // TNK <--
                    tracker.onScrolledBy(
                        dy = dy.toFloat(),
                        firstVisible = layoutManager.findFirstVisibleItemPosition(),
                        lastEndVisible = layoutManager.findLastEndVisibleItemPosition(),
                    )
                }
            },
        )
        recycler.tapListener = { event ->
            val viewPosition = IntArray(2)
            recycler.getLocationOnScreen(viewPosition)
            val viewPositionRelativeToWindow = IntArray(2)
            recycler.getLocationInWindow(viewPositionRelativeToWindow)
            val pos = Offset(
                (event.rawX - viewPosition[0] + viewPositionRelativeToWindow[0]) / recycler.width,
                (event.rawY - viewPosition[1] + viewPositionRelativeToWindow[1]) / recycler.originalHeight,
            )
            activity.onViewerTap(pos)
        }
        recycler.longTapListener = f@{ event ->
            if (activity.viewModel.state.value.menuVisible || general.longTapEnabled) {
                val child = recycler.findChildViewUnder(event.x, event.y)
                if (child != null) {
                    val position = recycler.getChildAdapterPosition(child)
                    val item = adapter.items.getOrNull(position)
                    if (item is ReaderPage) {
                        activity.onPageLongTap(item)
                        return@f true
                    }
                }
            }
            false
        }
        // SY -->
        recycler.autoScrollTogglePauseListener = activity::toggleAutoScrollPause
        recycler.autoScrollActivateListener = activity::startAutoScrollFromGesture
        recycler.autoScrollStopListener = activity::stopAutoScrollFromGesture
        recycler.autoScrollSpeedChangeListener = activity::changeAutoScrollSpeed
        // SY <--

        settingsViewModel.general.collectChanges(scope) { old, new ->
            if (old != null && old.theme != new.theme) {
                ActivityCompat.recreate(activity)
            }
            // TNK -->
            if (
                old != null &&
                (old.backgroundStyle != new.backgroundStyle || old.dimPaperAtNight != new.dimPaperAtNight)
            ) {
                refreshAdapter()
            }
            // TNK <--
        }
        settingsViewModel.longStrip.collectChanges(scope) { old, new ->
            if (old != null && old.cropBorders != new.cropBorders) {
                refreshAdapter()
            }
            if (old?.zoomOutDisabled != new.zoomOutDisabled) {
                frame.zoomOutDisabled = new.zoomOutDisabled
            }
        }
        settingsViewModel.simpleLongStrip.collectChanges(scope) { old, new ->
            if (old != null && old.page != new.page) {
                recycler.sidePaddingPercent = new.page.sidePadding
                refreshAdapter()
            }
            if (old?.doubleTapZoom != new.doubleTapZoom) {
                frame.doubleTapZoom = new.doubleTapZoom
            }
            // TNK -->
            if (old?.scaleType != new.scaleType) {
                recycler.smartScaleRatio = new.scaleType.ratio
            }
            // TNK <--
        }

        frame.layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        frame.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        frame.addView(recycler)
    }

    /** The page images' colours, for pages bound later - see [LocalPageColorFilter]. */
    var pageColorFilter: ColorFilter? = null
        private set

    /** Every page view made, as the recycler's cached ones are neither children nor always bound again. */
    private val pageViews = Collections.newSetFromMap(WeakHashMap<ReaderPageImageView, Boolean>())

    fun onPageViewCreated(view: ReaderPageImageView) {
        pageViews += view
    }

    @Composable
    override fun Content(modifier: Modifier) {
        val filter = LocalPageColorFilter.current
        val pageFilter = remember(filter) { filter?.asAndroidColorFilter() }
        SideEffect {
            pageColorFilter = pageFilter
            pageViews.forEach { it.pageColorFilter = pageFilter }
        }
        AndroidView(
            factory = { frame },
            modifier = modifier.mouseWheelInput(this),
        )
    }

    // The pinch's own step, which zooms around the centre rather than the focus
    override fun zoomBy(factor: Float, focus: Offset) = recycler.onScale(factor)

    override val isScrollable = true

    /** The fraction of a pixel [scrollBy] couldn't scroll yet, as the recycler only scrolls whole ones. */
    private var scrollRemainder = 0f

    override fun scrollBy(distance: Float) {
        scrollRemainder += distance
        val pixels = scrollRemainder.toInt()
        scrollRemainder -= pixels
        recycler.scrollBy(0, pixels)
    }

    /**
     * Destroys this viewer. Called when leaving the reader or swapping viewers.
     */
    override fun destroy() {
        super.destroy()
        scope.cancel()
    }

    // SY -->

    /**
     * Turns on the auto scroll gestures that are [active] while auto scrolling, and the one that starts it if
     * [startable].
     */
    fun setAutoScrollGestures(active: Boolean, startable: Boolean) {
        recycler.autoScrollGestureModeEnabled = active
        recycler.autoScrollActivationGestureEnabled = startable
    }

    val isAutoScrollGestureInProgress: Boolean
        get() = recycler.isAutoScrollGestureInProgress()
    // SY <--

    /**
     * Tells this viewer to set the given [chapters] as active.
     */
    override fun setChapters(chapters: ViewerChapters) {
        val forceTransition = general.alwaysShowChapterTransition || tracker.currentPage is ChapterTransition
        adapter.setChapters(chapters, forceTransition)

        if (recycler.isGone) {
            logcat { "Recycler first layout" }
            val pages = chapters.currChapter.pages ?: return
            // TNK -->
            val page = pages[min(chapters.currChapter.requestedPage, pages.lastIndex)]
            moveToPage(page)
            restorePageOffset(chapters.currChapter)
            // TNK <--
            recycler.isVisible = true
        }
    }

    /**
     * Tells this viewer to move to the given [page].
     */
    override fun moveToPage(page: ReaderPage) {
        val position = adapter.items.indexOf(page)
        if (position != -1) {
            // TNK -->
            tracker.forgetCurrentPage()
            // TNK <--
            layoutManager.scrollToPositionWithOffset(position, 0)
            if (layoutManager.findLastEndVisibleItemPosition() == -1) {
                onScrolled(pos = position)
            }
            // TNK -->
            // The list reports no scroll when the visible items stay the same, which would leave no page active
            recycler.doOnNextLayout {
                if (tracker.currentPage == null) onScrolled(pos = position)
            }
            // TNK <--
        } else {
            logcat { "Page $page not found in adapter" }
        }
    }

    // TNK -->

    /**
     * The page to scroll into once its image is shown, by a fraction of its height, since its height is only known
     * then.
     */
    private var pendingPageOffset: Pair<ReaderPage, Float>? = null

    /**
     * Scrolls into the page [chapter] was left on by the offset saved for it, once that page's image is shown.
     */
    fun restorePageOffset(chapter: ReaderChapter) {
        val pages = chapter.pages ?: return
        val page = pages.getOrNull(min(chapter.requestedPage, pages.lastIndex)) ?: return
        val offset = chapter.requestedPageOffset
        if (offset != 0f && page.index == chapter.chapter.lastPageRead) {
            pendingPageOffset = page to offset
        }
    }

    /**
     * Called by the holder of [page] once its image is shown.
     */
    fun onPageImageShown(page: ReaderPage) {
        val (pendingPage, offset) = pendingPageOffset ?: return
        if (pendingPage != page) return
        val position = adapter.items.indexOf(page)
        val view = layoutManager.findViewByPosition(position) ?: return
        view.doOnLayout {
            // Posted, as a scroll asked for during the recycler's layout would wait for the next one
            recycler.post {
                if (pendingPageOffset?.first != page) return@post
                pendingPageOffset = null
                layoutManager.scrollToPositionWithOffset(position, -(offset * view.height).roundToInt())
            }
        }
    }

    /**
     * How far into the current page the top of the screen is, as a fraction of the page's height, or null when
     * not on a page.
     */
    fun currentPageOffset(): Float? {
        val page = tracker.currentPage as? ReaderPage ?: return null
        val view = layoutManager.findViewByPosition(adapter.items.indexOf(page)) ?: return null
        if (view.height == 0) return null
        val pageTop = layoutManager.getDecoratedTop(view) - layoutManager.paddingTop
        // A page starting below the top of the screen is read from its start
        return (-pageTop.toFloat() / view.height).coerceIn(0f, 1f)
    }
    // TNK <--

    // TNK -->
    private fun transitionDuration(): Int {
        val duration = settingsViewModel.preferences.pageTransitionDuration.get()
        return if (duration > 0) duration else RecyclerView.UNDEFINED_DURATION
    }
    // TNK <--

    private fun onScrolled(pos: Int? = null) {
        tracker.onScrolled(pos ?: layoutManager.findLastEndVisibleItemPosition())
    }

    /**
     * Scrolls up by [scrollDistance].
     */
    override fun moveBackward() {
        if (simpleLongStrip.usePageTransitions) {
            recycler.smoothScrollBy(0, -scrollDistance /* TNK --> */, null, transitionDuration() /* TNK <-- */)
        } else {
            recycler.scrollBy(0, -scrollDistance)
        }
    }

    /**
     * Scrolls down by [scrollDistance].
     */
    override fun moveForward() {
        // SY -->
        if (!isContinuous && tapByPage) {
            val currentPage = currentPage
            if (currentPage is ReaderPage) {
                val position = adapter.items.indexOf(currentPage)
                val nextItem = adapter.items.getOrNull(position + 1)
                if (nextItem is ReaderPage) {
                    if (simpleLongStrip.usePageTransitions) {
                        recycler.smoothScrollToPosition(position + 1)
                    } else {
                        recycler.scrollToPosition(position + 1)
                    }
                    return
                }
            }
        }
        scrollDownBy()
    }

    private fun scrollDownBy() {
        // SY <--
        if (simpleLongStrip.usePageTransitions) {
            recycler.smoothScrollBy(0, scrollDistance /* TNK --> */, null, transitionDuration() /* TNK <-- */)
        } else {
            recycler.scrollBy(0, scrollDistance)
        }
    }

    /**
     * Notifies adapter of changes around the current page to trigger a relayout in the recycler.
     * Used when an image configuration is changed.
     */
    private fun refreshAdapter() {
        val position = layoutManager.findLastEndVisibleItemPosition()
        adapter.refresh()
        adapter.notifyItemRangeChanged(
            max(0, position - 3),
            min(position + 3, adapter.itemCount - 1),
        )
    }

    // TNK -->

    override val pageBackgroundColor = MutableStateFlow<Int?>(null)

    /**
     * Shows the colour of the page across the middle of the screen around the strip, where a strip narrowed on a
     * wide screen leaves room the pages' rows don't reach.
     */
    fun refreshPageBackgroundColor() {
        val middle = recycler.findChildViewUnder(recycler.width / 2f, recycler.height / 2f) ?: return
        val holder = recycler.getChildViewHolder(middle) as? WebtoonPageHolder ?: return
        val color = holder.automaticBackground?.representativeColor() ?: return
        pageBackgroundColor.value = color
    }
    // TNK <--
}

// Double the cache size to reduce rebinds/recycles incurred by the extra layout space on scroll direction changes
private const val RECYCLER_VIEW_CACHE_SIZE = 4
