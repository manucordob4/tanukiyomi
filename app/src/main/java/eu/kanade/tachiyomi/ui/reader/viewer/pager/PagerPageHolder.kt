package eu.kanade.tachiyomi.ui.reader.viewer.pager

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import ca.mpreg.imagedecoder.ImageDecoder
import com.davemorrissey.labs.subscaleview.CropBorders
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPageErrorView
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPageImageView
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderProgressIndicator
import eu.kanade.tachiyomi.util.system.dpToPx
import eu.kanade.tachiyomi.util.system.readerBackgroundColor
import eu.kanade.tachiyomi.util.view.isVisibleOnScreen
import eu.kanade.tachiyomi.widget.ViewPagerAdapter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okio.Buffer
import okio.BufferedSource
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import tachiyomi.core.common.util.system.panel.ContourPanelDetector
import tachiyomi.core.common.util.system.panel.PanelOrder
import tachiyomi.core.common.util.system.panel.PanelRect
import kotlin.math.max

/**
 * View of the ViewPager that contains a page of a chapter.
 */
@SuppressLint("ViewConstructor")
class PagerPageHolder(
    readerThemedContext: Context,
    val viewer: PagerViewer,
    val page: ReaderPage,
    // SY -->
    private var extraPage: ReaderPage? = null,
    // SY <--
) : ReaderPageImageView(readerThemedContext), ViewPagerAdapter.PositionableView {

    /**
     * Item that identifies this view. Needed by the adapter to not recreate views.
     */
    override val item
        get() = /* SY --> */page to extraPage/* SY <-- */

    /**
     * Loading progress bar to indicate the current progress.
     */
    private var progressIndicator: ReaderProgressIndicator? = null // = ReaderProgressIndicator(readerThemedContext)

    /**
     * Error layout to show when the image fails to load.
     */
    private var errorLayout: ReaderPageErrorView? = null

    private val scope = MainScope()

    /**
     * Job for loading the page and processing changes to the page's status.
     */
    private var loadJob: Job? = null

    // SY -->

    /**
     * Job for loading the page.
     */
    private var extraLoadJob: Job? = null
    // SY <--

    // TNK -->

    /**
     * Detected panels of the displayed image in reading order, normalised to 0..1 of the image as
     * shown (after split, merge and crop). Empty when panel navigation is off, detection hasn't
     * finished, failed, or found fewer than 2 panels.
     */
    private var panels: List<PanelRect> = emptyList()

    /** Whether panel navigation has at least two panels to step through on this page. */
    val hasPanels: Boolean
        get() = panels.size >= 2

    /**
     * Index into [panels] of the panel currently zoomed to, or -1 for the full page.
     */
    private var panelIndex = -1

    /**
     * Job running panel detection for the current image, off the main thread.
     */
    private var detectJob: Job? = null

    /**
     * Whether the displayed image was rotated to fit. Rotated pages skip panel detection.
     */
    private var rotated = false

    /**
     * True once detection has completed for the current image (with or without panels found).
     */
    private var detectionFinished = false
    // TNK <--

    init {
        pageColorFilter = viewer.pageColorFilter
        // TNK -->
        val verticalInset = viewer.simplePaged.verticalInset.dpToPx
        setPadding(0, verticalInset, 0, verticalInset)
        // A page seen before shows its background straight away, not after its image loads again
        if (viewer.general.automaticBackground) {
            viewer.cachedBackground(page, extraPage)?.let {
                pageBackground = it
                background = it
            }
        }
        // TNK <--
        // SY -->
        loadJob = scope.launch { loadPageAndProcessStatus(1) }
        extraLoadJob = scope.launch { loadPageAndProcessStatus(2) }
        // SY <--
    }

    /**
     * Called when this view is detached from the window. Unsubscribes any active subscription.
     */
    @SuppressLint("ClickableViewAccessibility")
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        loadJob?.cancel()
        loadJob = null
        // SY -->
        extraLoadJob?.cancel()
        extraLoadJob = null
        // SY <--
        // TNK -->
        detectJob?.cancel()
        detectJob = null
        // Also stops the progress and split launches; the scope itself stays usable if the view comes back.
        scope.coroutineContext.cancelChildren()
        // TNK <--
    }

    private fun initProgressIndicator() {
        if (progressIndicator == null) {
            progressIndicator = ReaderProgressIndicator(context)
            addView(progressIndicator)
        }
    }

    /**
     * Loads the page and processes changes to the page's status.
     *
     * Returns immediately if the page has no PageLoader.
     * Otherwise, this function does not return. It will continue to process status changes until
     * the Job is cancelled.
     */
    private suspend fun loadPageAndProcessStatus(/* SY --> */pageIndex: Int/* SY <-- */) {
        // SY -->
        val page = if (pageIndex == 1) page else extraPage
        page ?: return
        // SY <--
        val loader = page.chapter.pageLoader ?: return
        supervisorScope {
            launch(Dispatchers.IO) {
                loader.loadPage(page)
            }
            page.statusFlow.collectLatest { state ->
                when (state) {
                    Page.State.Queue -> setQueued()
                    Page.State.LoadPage -> setLoading()
                    Page.State.DownloadImage -> {
                        setDownloading()
                        page.progressFlow.collectLatest { value ->
                            progressIndicator?.setProgress(value)
                        }
                    }
                    Page.State.Ready -> setImage()
                    is Page.State.Error -> setError(state.error)
                }
            }
        }
    }

    /**
     * Called when the page is queued.
     */
    private fun setQueued() {
        /* TNK --> */ shownStreams = null /* TNK <-- */
        initProgressIndicator()
        progressIndicator?.show()
        removeErrorLayout()
    }

    /**
     * Called when the page is loading.
     */
    private fun setLoading() {
        /* TNK --> */ shownStreams = null /* TNK <-- */
        initProgressIndicator()
        progressIndicator?.show()
        removeErrorLayout()
    }

    /**
     * Called when the page is downloading.
     */
    private fun setDownloading() {
        /* TNK --> */ shownStreams = null /* TNK <-- */
        initProgressIndicator()
        progressIndicator?.show()
        removeErrorLayout()
    }

    /**
     * Called when the page is ready.
     */
    private suspend fun setImage() {
        // TNK -->
        // Shown before its pair loads, the first page would jump from alone to paired; the pair's own load shows both
        val pairedPage = extraPage
        if (pairedPage != null && pairedPage.status != Page.State.Ready && pairedPage.status !is Page.State.Error) return
        // Both pages of a pair already loaded report ready at once; the pair is decoded and merged only once
        val streams = page.stream to extraPage?.stream
        imageLock.withLock {
            if (streams == shownStreams) return
            showImage()
            shownStreams = streams
        }
    }

    /** The page streams [showImage] last showed, forgotten when a page loads again. */
    private var shownStreams: Pair<Any?, Any?>? = null
    private val imageLock = Mutex()

    private suspend fun showImage() {
        // TNK <--
        // SY -->
        if (extraPage == null) {
            progressIndicator?.setProgress(0)
        } else {
            progressIndicator?.setProgress(95)
        }
        // SY <--
        // TNK -->
        detectJob?.cancel()
        detectJob = null
        panels = emptyList()
        panelIndex = -1
        detectionFinished = false
        rotated = false
        updatePanelMask()
        // TNK <--

        val streamFn = page.stream ?: return
        // SY -->
        val streamFn2 = extraPage?.stream
        // SY <--

        try {
            // SY -->
            val (buffer, buffer2) = withContext(Dispatchers.IO) {
                val buffer = streamFn().use { Buffer().readFrom(it) }
                val buffer2 = if (extraPage != null) streamFn2?.invoke()?.use { Buffer().readFrom(it) } else null
                buffer to buffer2
            }
            // SY <--
            // TNK -->
            val readerViewModel = viewer.activity.viewModel
            if (
                readerViewModel.shouldDetectStripPages() &&
                withContext(Dispatchers.Default) { ImageUtil.isStripImage(buffer) }
            ) {
                readerViewModel.onStripPageDetected()
                return
            }
            var isSpread = false
            // TNK <--
            // Splitting, merging and sampling the background decode the image, which is CPU work
            val (source, isAnimated, background, /* TNK --> */ analysisSource /* TNK <-- */) = withContext(
                Dispatchers.Default,
            ) {
                // SY -->
                // A single page can still need rotating when it's wide
                val source = if (viewer.simplePaged.dualPageSplit || (viewer.simplePaged.dualPageRotateToFit && buffer2 == null)) {
                    // TNK -->
                    // Rotated pages skip panel detection
                    rotated = viewer.simplePaged.dualPageRotateToFit && ImageUtil.isWideImage(buffer)
                    // TNK <--
                    process(item.first, buffer)
                } else {
                    mergePages(buffer, buffer2)
                }
                // SY <--
                val isAnimated = ImageUtil.isAnimatedAndSupported(source)
                // TNK -->
                // Two merged pages come out wide too
                isSpread = viewer.config.doublePages && !isAnimated && ImageUtil.isWideImage(source)
                // TNK <--
                val background = if (!isAnimated && viewer.general.automaticBackground) {
                    /* TNK --> */ viewer.cachedBackground(page, extraPage) ?: /* TNK <-- */ ImageUtil.chooseBackground(
                        context,
                        source.peek().inputStream(),
                        /* TNK --> */ viewer.general.backgroundStyle,
                        viewer.general.dimPaperAtNight, /* TNK <-- */
                    )/* TNK --> */.let { viewer.stabilizedBackground(page, it) } /* TNK <-- */
                } else {
                    null
                }
                // TNK -->
                // Independent in-memory copy for panel detection; decoding happens later off the IO path.
                val analysisSource = if (viewer.paged.page.panelNavigation && !isAnimated && !rotated) {
                    Buffer().also { source.peek().readAll(it) }
                } else {
                    null
                }
                LoadedImage(source, isAnimated, background, analysisSource)
                // TNK <--
            }
            withContext(Dispatchers.Main) {
                setImage(
                    source,
                    isAnimated,
                    Config(
                        zoomDuration = viewer.general.doubleTapAnimDuration,
                        minimumScaleType = /* TNK --> */ viewer.simplePaged.doublePageScaleType
                            ?.takeIf { isSpread }
                            ?.value
                            ?: /* TNK <-- */ viewer.paged.page.imageScaleType.value,
                        cropBorders = viewer.paged.page.cropBorders,
                        zoomStartPosition = /* TNK --> */ if (isSpread) viewer.spreadZoomType else /* TNK <-- */ viewer.imageZoomType,
                        landscapeZoom = viewer.paged.page.landscapeZoom /* TNK --> */ &&
                            !viewer.paged.page.panelNavigation /* TNK <-- */,
                        // TNK -->
                        disableZoomIn = viewer.simplePaged.disableZoomIn,
                        doubleTapZoom = viewer.simplePaged.doubleTapZoom,
                        // TNK <--
                    ),
                )
                if (!isAnimated) {
                    pageBackground = background
                    // TNK -->
                    background?.let { viewer.onPageBackground(page, extraPage, it) }
                    // TNK <--
                }
                removeErrorLayout()
            }
            // TNK -->
            if (analysisSource != null) {
                // On double pages both halves finishing call this; only the last one's detection runs.
                detectJob?.cancel()
                detectJob = scope.launch(Dispatchers.Default) { detectPanels(analysisSource) }
            }
            // TNK <--
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e)
            withContext(Dispatchers.Main) {
                setError(e)
            }
        }
    }

    // TNK -->

    /**
     * Runs panel detection on [analysisSource] (the processed image) and publishes the result to
     * [panels]. Falls back to landscape zoom when fewer than 2 panels are found.
     */
    private suspend fun detectPanels(analysisSource: BufferedSource) {
        try {
            // One page at a time: the pages kept around the current one would otherwise decode and detect together.
            val ordered = panelAnalysisSemaphore.withPermit {
                val gray = ImageUtil.decodeGrayForAnalysis(
                    analysisSource,
                    findCrop = if (viewer.paged.page.cropBorders) {
                        { px, w, h -> CropBorders.findCropBorders(px, w, h) }
                    } else {
                        null
                    },
                )
                if (gray != null) {
                    val found = ContourPanelDetector().detect(gray)
                    PanelOrder.sort(found, rightToLeft = viewer is R2LPagerViewer, isSpread = gray.width > gray.height)
                } else {
                    emptyList()
                }
            }
            withContext(Dispatchers.Main) {
                panels = if (ordered.size >= 2) ordered else emptyList()
                detectionFinished = true
                if (panels.isEmpty() && viewer.paged.page.landscapeZoom && isVisibleOnScreen()) {
                    applyLandscapeZoom()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // panels stays empty (reset in setImage), so navigation falls back to page turns.
            logcat(LogPriority.ERROR, e) { "Panel detection failed" }
        }
    }

    override fun onPageSelected(forward: Boolean) {
        super.onPageSelected(forward)
        if (viewer.paged.page.panelNavigation && viewer.paged.page.landscapeZoom && detectionFinished &&
            panels.isEmpty()
        ) {
            applyLandscapeZoom(forward)
        }
    }

    /**
     * Panel cursor API: [panelIndex] -1 means the full page. Each function returns true only if it
     * consumed the navigation and the zoom was applied; the index never moves unless the zoom
     * succeeded, so callers fall through to a normal page turn on false.
     */
    fun stepPanelForward(): Boolean {
        if (panels.size < 2 || panelIndex == panels.lastIndex) return false
        if (!zoomToRegion(panels[panelIndex + 1])) return false
        panelIndex++
        updatePanelMask()
        return true
    }

    fun stepPanelBackward(): Boolean {
        if (panelIndex > 0) {
            if (!zoomToRegion(panels[panelIndex - 1])) return false
            panelIndex--
            updatePanelMask()
            return true
        }
        if (panelIndex == 0) {
            if (!zoomToFullPage()) return false
            panelIndex = -1
            updatePanelMask()
            return true
        }
        return false
    }

    fun enterAtLastPanel(): Boolean {
        if (panels.size < 2 || !zoomToRegion(panels.last(), animate = false)) return false
        panelIndex = panels.lastIndex
        updatePanelMask()
        return true
    }

    fun resetPanelCursor() {
        if (panelIndex != -1) {
            panelIndex = -1
            zoomToFullPage(animate = false)
            updatePanelMask()
        }
    }

    /** A pinch or double tap leaves the panel, so the mask and the cursor go back to the full page. */
    override fun onUserZoomed() {
        super.onUserZoomed()
        if (panelIndex == -1) return
        panelIndex = -1
        updatePanelMask()
    }

    /** Masks everything outside the current panel when panel isolation is on; clears it otherwise. */
    private fun updatePanelMask() {
        val region = if (viewer.paged.page.panelIsolation && panelIndex >= 0) panels.getOrNull(panelIndex) else null
        setPanelMask(region, context.readerBackgroundColor(viewer.general.theme))
    }

    private data class LoadedImage(
        val source: BufferedSource,
        val isAnimated: Boolean,
        val background: Drawable?,
        val analysisSource: Buffer?,
    )

    private companion object {
        val panelAnalysisSemaphore = Semaphore(1)
    }
    // TNK <--

    private fun process(page: ReaderPage, imageSource: BufferedSource): BufferedSource {
        if (viewer.simplePaged.dualPageRotateToFit) {
            return rotateDualPage(imageSource)
        }

        if (!viewer.simplePaged.dualPageSplit) {
            return imageSource
        }

        if (page is InsertPage) {
            return splitInHalf(imageSource)
        }

        val isDoublePage = ImageUtil.isWideImage(imageSource)
        if (!isDoublePage) {
            return imageSource
        }

        onPageSplit(page)

        return splitInHalf(imageSource)
    }

    private fun rotateDualPage(imageSource: BufferedSource): BufferedSource {
        val isDoublePage = ImageUtil.isWideImage(imageSource)
        return if (isDoublePage) {
            val rotation = if (viewer.simplePaged.dualPageRotateToFitInvert) -90f else 90f
            ImageUtil.rotateImage(imageSource, rotation)
        } else {
            imageSource
        }
    }

    // SY -->
    private fun mergePages(imageSource: BufferedSource, imageSource2: BufferedSource?): BufferedSource {
        // Handle adding a center margin to wide images if requested
        if (imageSource2 == null) {
            return handleWideImage(imageSource)
        }

        if (page.fullPage) return imageSource
        if (ImageUtil.isAnimatedAndSupported(imageSource)) {
            page.fullPage = true
            splitDoublePages()
            return imageSource
        } else if (ImageUtil.isAnimatedAndSupported(imageSource2)) {
            page.isolatedPage = true
            extraPage?.fullPage = true
            splitDoublePages()
            return imageSource
        }

        val imageBitmap = decodeImage(imageSource)
        if (imageBitmap == null) {
            imageSource2.close()
            page.fullPage = true
            splitDoublePages()
            logcat(LogPriority.ERROR) { "Cannot combine pages" }
            return imageSource
        }

        scope.launch { progressIndicator?.setProgress(96) }
        if (imageBitmap.height < imageBitmap.width) {
            imageSource2.close()
            page.fullPage = true
            splitDoublePages()
            return imageSource
        }

        val imageBitmap2 = decodeImage(imageSource2)
        if (imageBitmap2 == null) {
            imageSource2.close()
            extraPage?.fullPage = true
            page.isolatedPage = true
            splitDoublePages()
            logcat(LogPriority.ERROR) { "Cannot combine pages" }
            return imageSource
        }

        scope.launch { progressIndicator?.setProgress(97) }
        if (imageBitmap2.height < imageBitmap2.width) {
            imageSource2.close()
            extraPage?.fullPage = true
            page.isolatedPage = true
            splitDoublePages()
            return imageSource
        }

        val isLTR = (viewer !is R2LPagerViewer) xor viewer.config.invertDoublePages
        val centerMargin = calculateCenterMargin(imageBitmap.height, imageBitmap2.height)

        imageSource.close()
        imageSource2.close()

        return ImageUtil.mergeBitmaps(imageBitmap, imageBitmap2, isLTR, centerMargin, viewer.config.pageCanvasColor) {
            updateProgress(it)
        }
    }

    private fun handleWideImage(imageSource: BufferedSource): BufferedSource {
        return if (
            !ImageUtil.isAnimatedAndSupported(imageSource) &&
            ImageUtil.isWideImage(imageSource) &&
            viewer.config.centerMarginType and PagerConfig.CenterMarginType.WIDE_PAGE_CENTER_MARGIN > 0 &&
            !viewer.paged.page.cropBorders
        ) {
            ImageUtil.addHorizontalCenterMargin(imageSource.inputStream(), height, context)
        } else {
            imageSource
        }
    }

    private fun decodeImage(imageSource: BufferedSource): ImageDecoder.Frame? {
        return try {
            ImageDecoder.open(imageSource.inputStream()).use { it.decodeNext() }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Cannot decode image" }
            null
        }
    }

    private fun calculateCenterMargin(height: Int, height2: Int): Int {
        return if (viewer.config.centerMarginType and PagerConfig.CenterMarginType.DOUBLE_PAGE_CENTER_MARGIN > 0 &&
            !viewer.paged.page.cropBorders
        ) {
            96 / (this.height.coerceAtLeast(1) / max(height, height2).coerceAtLeast(1)).coerceAtLeast(1)
        } else {
            0
        }
    }

    private fun updateProgress(progress: Int) {
        scope.launch {
            if (progress == 100) {
                progressIndicator?.hide()
            } else {
                progressIndicator?.setProgress(progress)
            }
        }
    }

    private fun splitDoublePages() {
        scope.launch {
            delay(100)
            viewer.splitDoublePages(page)
            if (extraPage?.fullPage == true || page.fullPage) {
                extraPage = null
            }
        }
    }
    // SY <--

    private fun splitInHalf(imageSource: BufferedSource): BufferedSource {
        var side = when {
            viewer is L2RPagerViewer && page is InsertPage -> ImageUtil.Side.RIGHT
            viewer !is L2RPagerViewer && page is InsertPage -> ImageUtil.Side.LEFT
            viewer is L2RPagerViewer && page !is InsertPage -> ImageUtil.Side.LEFT
            viewer !is L2RPagerViewer && page !is InsertPage -> ImageUtil.Side.RIGHT
            else -> error("We should choose a side!")
        }

        if (viewer.simplePaged.dualPageInvert) {
            side = when (side) {
                ImageUtil.Side.RIGHT -> ImageUtil.Side.LEFT
                ImageUtil.Side.LEFT -> ImageUtil.Side.RIGHT
            }
        }

        // SY -->
        val sideMargin = if ((viewer.config.centerMarginType and PagerConfig.CenterMarginType.DOUBLE_PAGE_CENTER_MARGIN) >
            0 &&
            viewer.config.doublePages &&
            !viewer.paged.page.cropBorders
        ) {
            48
        } else {
            0
        }
        // SY <--

        return ImageUtil.splitInHalf(imageSource, side, /* SY --> */sideMargin/* SY <-- */)
    }

    private fun onPageSplit(page: ReaderPage) {
        val newPage = InsertPage(page)
        viewer.onPageSplit(page, newPage)
    }

    /**
     * Called when the page has an error.
     */
    private fun setError(error: Throwable?) {
        /* TNK --> */ shownStreams = null /* TNK <-- */
        progressIndicator?.hide()
        showErrorLayout(error)
    }

    override fun onImageLoaded() {
        super.onImageLoaded()
        progressIndicator?.hide()
    }

    /**
     * Called when an image fails to decode.
     */
    override fun onImageLoadError(error: Throwable?) {
        super.onImageLoadError(error)
        setError(error)
    }

    /**
     * Called when an image is zoomed in/out.
     */
    override fun onScaleChanged(newScale: Float) {
        super.onScaleChanged(newScale)
        viewer.activity.hideMenu()
    }

    private fun showErrorLayout(error: Throwable?) {
        val errorLayout = errorLayout ?: ReaderPageErrorView(context).also {
            addView(it, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            errorLayout = it
        }
        errorLayout.bind(
            page = page,
            error = error,
            sourceId = viewer.activity.viewModel.manga?.source,
            onButtonPressChange = { pressed -> viewer.pager.setGestureDetectorEnabled(!pressed) },
        )
    }

    /**
     * Removes the decode error layout from the holder, if found.
     */
    private fun removeErrorLayout() {
        errorLayout?.let(::removeView)
        errorLayout = null
    }
}
