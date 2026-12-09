package eu.kanade.tachiyomi.ui.reader.viewer.webtoon

import android.animation.AnimatorSet
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Resources
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.animation.DecelerateInterpolator
import androidx.core.animation.doOnEnd
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import eu.kanade.tachiyomi.ui.reader.viewer.GestureDetectorWithLongTap
import kotlin.math.abs

/**
 * Implementation of a [RecyclerView] used by the webtoon reader.
 */
class WebtoonRecyclerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0,
) : RecyclerView(context, attrs, defStyle) {

    private var isZooming = false
    private var atLastPosition = false
    private var atFirstPosition = false
    private var halfWidth = 0
    private var halfHeight = 0
    var originalHeight = 0
        private set
    private var firstVisibleItemPosition = 0
    private var lastVisibleItemPosition = 0
    private var currentScale = DEFAULT_RATE
    var zoomOutDisabled = false
        set(value) {
            field = value
            if (value && currentScale < /* TNK --> */ minRate /* TNK <-- */) {
                zoom(currentScale, /* TNK --> */ minRate /* TNK <-- */, x, 0f, y, 0f)
            }
        }

    // TNK -->

    /** The scale smart scale rests the strip at, which zooming out may go below the usual limit to reach. */
    private var smartScale = DEFAULT_RATE

    /** Width over height of the screen the strip narrows to on a wider one, or 0 to fill the width. */
    var smartScaleRatio = 0f
        set(value) {
            field = value
            updateSmartScale()
        }
    // TNK <--

    private val minRate: Float
        get() {
            val zoomOutRate = if (zoomOutDisabled) DEFAULT_RATE else MIN_RATE
            return /* TNK --> */ minOf(zoomOutRate, smartScale) /* TNK <-- */
        }

    private val listener = GestureListener()
    private val detector = Detector()

    var sidePaddingPercent = 0
        set(value) {
            field = value
            x = getPositionX(x)
        }

    val sidePaddingPixels: Int
        get() = (Resources.getSystem().displayMetrics.widthPixels * (sidePaddingPercent / 100f)).toInt()

    var doubleTapZoom = true

    var tapListener: ((MotionEvent) -> Unit)? = null
    var longTapListener: ((MotionEvent) -> Boolean)? = null

    // SY -->
    var autoScrollTogglePauseListener: (() -> Unit)? = null
    var autoScrollActivateListener: (() -> Unit)? = null
    var autoScrollStopListener: (() -> Unit)? = null
    var autoScrollSpeedChangeListener: ((Int) -> Unit)? = null
    var autoScrollGestureModeEnabled = false
        set(value) {
            field = value
            if (!value) {
                detector.resetAutoScrollGestureState()
            }
        }
    var autoScrollActivationGestureEnabled = false
        set(value) {
            field = value
            if (!value) {
                detector.resetAutoScrollActivationGestureState()
            }
        }
    // SY <--

    private var isManuallyScrolling = false
    private var tapDuringManualScroll = false

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        halfWidth = MeasureSpec.getSize(widthSpec) / 2
        halfHeight = MeasureSpec.getSize(heightSpec) / 2
        // While zoomed out the height is set by zooming, not by the window
        if (layoutParams?.height == MATCH_PARENT) {
            originalHeight = MeasureSpec.getSize(heightSpec)
        }
        super.onMeasure(widthSpec, heightSpec)
        x = getPositionX(x)
    }

    // TNK -->
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Heights change with zooming too; only a new width needs another resting scale. Posted, as it lays out again.
        if (w != oldw) post { updateSmartScale() }
    }
    // TNK <--

    override fun onTouchEvent(e: MotionEvent): Boolean {
        // SY -->
        if (autoScrollGestureModeEnabled && detector.handleAutoScrollTouchEvent(e)) {
            return true
        }

        if (autoScrollActivationGestureEnabled) {
            detector.trackAutoScrollActivationTouchEvent(e)
        }
        // SY <--

        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            tapDuringManualScroll = isManuallyScrolling
        }

        detector.onTouchEvent(e)
        return super.onTouchEvent(e)
    }

    // SY -->
    fun isAutoScrollGestureModeEnabled(): Boolean {
        return autoScrollGestureModeEnabled
    }

    fun isAutoScrollGestureInProgress(): Boolean {
        return autoScrollGestureModeEnabled && detector.isAutoScrollGestureInProgress()
    }
    // SY <--

    override fun onScrolled(dx: Int, dy: Int) {
        super.onScrolled(dx, dy)
        val layoutManager = layoutManager
        lastVisibleItemPosition =
            (layoutManager as LinearLayoutManager).findLastVisibleItemPosition()
        firstVisibleItemPosition = layoutManager.findFirstVisibleItemPosition()
    }

    override fun onScrollStateChanged(state: Int) {
        super.onScrollStateChanged(state)
        val layoutManager = layoutManager
        val visibleItemCount = layoutManager?.childCount ?: 0
        val totalItemCount = layoutManager?.itemCount ?: 0
        atLastPosition = visibleItemCount > 0 && lastVisibleItemPosition == totalItemCount - 1
        atFirstPosition = firstVisibleItemPosition == 0

        if (state == SCROLL_STATE_IDLE) {
            isManuallyScrolling = false
        }
    }

    private fun getPositionX(positionX: Float): Float {
        if (currentScale < 1) {
            return 0f
        }
        // TNK -->
        // A negative padding's overflow is clipped to the strip, so it can't be panned into view
        val visiblePadding = sidePaddingPixels.coerceAtLeast(0)
        // TNK <--
        val maxPositionX = ((halfWidth - /* TNK --> */ visiblePadding /* TNK <-- */) * currentScale - halfWidth)
            .coerceAtLeast(0f)
        return positionX.coerceIn(-maxPositionX, maxPositionX)
    }

    private fun getPositionY(positionY: Float): Float {
        if (currentScale < 1) {
            return (originalHeight / 2 - halfHeight).toFloat()
        }
        val maxPositionY = halfHeight * (currentScale - 1)
        return positionY.coerceIn(-maxPositionY, maxPositionY)
    }

    private fun zoom(
        fromRate: Float,
        toRate: Float,
        fromX: Float,
        toX: Float,
        fromY: Float,
        toY: Float,
    ) {
        isZooming = true
        val animatorSet = AnimatorSet()
        val translationXAnimator = ValueAnimator.ofFloat(fromX, toX)
        translationXAnimator.addUpdateListener { animation -> x = getPositionX(animation.animatedValue as Float) }

        val translationYAnimator = ValueAnimator.ofFloat(fromY, toY)
        translationYAnimator.addUpdateListener { animation -> y = animation.animatedValue as Float }

        val scaleAnimator = ValueAnimator.ofFloat(fromRate, toRate)
        scaleAnimator.addUpdateListener { animation ->
            currentScale = animation.animatedValue as Float
            setScaleRate(currentScale)
        }
        animatorSet.playTogether(translationXAnimator, translationYAnimator, scaleAnimator)
        animatorSet.duration = ANIMATOR_DURATION_TIME.toLong()
        animatorSet.interpolator = DecelerateInterpolator()
        animatorSet.start()
        animatorSet.doOnEnd {
            isZooming = false
            currentScale = toRate
            // TNK -->
            // Below 1 the strip is made taller to fill the screen, which the animation doesn't do
            if (currentScale < DEFAULT_RATE || layoutParams.height != MATCH_PARENT) onScale(DEFAULT_RATE)
            // TNK <--
        }
    }

    fun zoomFling(velocityX: Int, velocityY: Int): Boolean {
        if (currentScale <= 1f) return false

        val distanceTimeFactor = 0.4f
        val animatorSet = AnimatorSet()

        if (velocityX != 0) {
            val dx = (distanceTimeFactor * velocityX / 2)
            val newX = getPositionX(x + dx)
            val translationXAnimator = ValueAnimator.ofFloat(x, newX)
            translationXAnimator.addUpdateListener { animation -> x = getPositionX(animation.animatedValue as Float) }
            animatorSet.play(translationXAnimator)
        }
        if (velocityY != 0 && (atFirstPosition || atLastPosition)) {
            val dy = (distanceTimeFactor * velocityY / 2)
            val newY = getPositionY(y + dy)
            val translationYAnimator = ValueAnimator.ofFloat(y, newY)
            translationYAnimator.addUpdateListener { animation -> y = getPositionY(animation.animatedValue as Float) }
            animatorSet.play(translationYAnimator)
        }

        animatorSet.duration = 400
        animatorSet.interpolator = DecelerateInterpolator()
        animatorSet.start()

        return true
    }

    private fun zoomScrollBy(dx: Int, dy: Int) {
        if (dx != 0) {
            x = getPositionX(x + dx)
        }
        if (dy != 0) {
            y = getPositionY(y + dy)
        }
    }

    private fun setScaleRate(rate: Float) {
        scaleX = rate
        scaleY = rate
        x = getPositionX(x)
    }

    fun onScale(scaleFactor: Float) {
        currentScale *= scaleFactor
        currentScale = currentScale.coerceIn(
            minRate,
            MAX_SCALE_RATE,
        )

        setScaleRate(currentScale)

        if (currentScale < 1) {
            layoutParams.height = (originalHeight / currentScale).toInt()
            halfHeight = layoutParams.height / 2
        } else {
            layoutParams.height = MATCH_PARENT
            halfHeight = originalHeight / 2
        }

        if (currentScale != DEFAULT_RATE) {
            x = getPositionX(x)
            y = getPositionY(y)
        } else {
            x = 0f
            y = 0f
        }

        requestLayout()
    }

    // TNK -->

    /** Rests the strip at [scale], below 1 to narrow it on a screen wider than the reading width wanted. */
    private fun setSmartScale(scale: Float) {
        smartScale = scale.coerceAtMost(DEFAULT_RATE)
        onScale(smartScale / currentScale)
    }

    private fun updateSmartScale() {
        if (width <= 0 || originalHeight <= 0) return
        val desiredWidth = originalHeight * smartScaleRatio
        val scale = if (desiredWidth > 0f && desiredWidth < width) desiredWidth / width else DEFAULT_RATE
        if (scale != smartScale) setSmartScale(scale)
    }
    // TNK <--

    fun onScaleBegin() {
        if (detector.isDoubleTapping) {
            detector.isQuickScaling = true
        }
    }

    fun onScaleEnd() {
        if (scaleX < minRate) {
            zoom(currentScale, minRate, x, 0f, y, 0f)
        }
    }

    fun onManualScroll() {
        isManuallyScrolling = true
    }

    inner class GestureListener : GestureDetectorWithLongTap.Listener() {

        override fun onSingleTapConfirmed(ev: MotionEvent): Boolean {
            // A tap is confirmed after a delay, by when the reader can be gone, and scrolling a detached list
            // lays out pages that can't compose
            if (!tapDuringManualScroll && isAttachedToWindow) {
                tapListener?.invoke(ev)
            }
            return false
        }

        override fun onDoubleTap(ev: MotionEvent): Boolean {
            detector.isDoubleTapping = true
            return false
        }

        fun onDoubleTapConfirmed(ev: MotionEvent) {
            if (!isZooming && doubleTapZoom) {
                // TNK -->
                // Toggles between the resting scale and twice it
                if (abs(scaleX - smartScale) >= SMART_SCALE_TOLERANCE) {
                    zoom(currentScale, smartScale, x, 0f, y, 0f)
                    if (smartScale == DEFAULT_RATE) {
                        // TNK <--
                        layoutParams.height = MATCH_PARENT
                        halfHeight = originalHeight / 2
                        requestLayout()
                        // TNK -->
                    }
                    // TNK <--
                } else {
                    val toScale = /* TNK --> */ 2f * smartScale /* TNK <-- */
                    val toX = (halfWidth - ev.x) * (toScale - 1)
                    val toY = (halfHeight - ev.y) * (toScale - 1)
                    zoom(/* TNK --> */ currentScale, toScale, x, toX, y, toY /* TNK <-- */)
                }
            }
        }

        override fun onLongTapConfirmed(ev: MotionEvent) {
            if (longTapListener?.invoke(ev) == true) {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
        }
    }

    inner class Detector : GestureDetectorWithLongTap(context, listener) {

        private var scrollPointerId = 0
        private var downX = 0
        private var downY = 0
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        private var isZoomDragging = false
        var isDoubleTapping = false
        var isQuickScaling = false

        // SY -->
        private val tapTimeout = ViewConfiguration.getLongPressTimeout().toLong()
        private val autoScrollSpeedStep = resources.displayMetrics.density * 24f
        private val autoScrollStopThreshold = touchSlop * 4

        private var autoScrollPointerActive = false
        private var autoScrollStartX = 0f
        private var autoScrollStartY = 0f
        private var autoScrollLastY = 0f
        private var autoScrollSpeedAccumulator = 0f
        private var autoScrollTwoFingerLastY = 0f
        private var autoScrollTwoFingerRemainder = 0f
        private var autoScrollDownTime = 0L
        private var autoScrollMoved = false
        private var autoScrollStopTriggered = false
        private var autoScrollMode = AutoScrollGestureMode.NONE
        private var autoScrollActivationTracking = false
        private var autoScrollActivationStartX = 0f
        private var autoScrollActivationStartY = 0f
        private var autoScrollActivationMultiTouch = false

        fun isAutoScrollGestureInProgress(): Boolean {
            return autoScrollPointerActive
        }

        fun resetAutoScrollGestureState() {
            autoScrollPointerActive = false
            autoScrollSpeedAccumulator = 0f
            autoScrollTwoFingerRemainder = 0f
            autoScrollMoved = false
            autoScrollStopTriggered = false
            autoScrollMode = AutoScrollGestureMode.NONE
        }

        fun resetAutoScrollActivationGestureState() {
            autoScrollActivationTracking = false
            autoScrollActivationMultiTouch = false
        }

        fun trackAutoScrollActivationTouchEvent(ev: MotionEvent) {
            if (!autoScrollActivationGestureEnabled || autoScrollGestureModeEnabled) return

            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    resetAutoScrollActivationGestureState()
                    autoScrollActivationTracking = true
                    autoScrollActivationStartX = ev.x
                    autoScrollActivationStartY = ev.y
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    autoScrollActivationMultiTouch = true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (ev.pointerCount > 1) {
                        autoScrollActivationMultiTouch = true
                    }
                }
                MotionEvent.ACTION_UP -> {
                    val dx = ev.x - autoScrollActivationStartX
                    val dy = ev.y - autoScrollActivationStartY
                    val shouldActivate =
                        autoScrollActivationTracking &&
                            !autoScrollActivationMultiTouch &&
                            /* TNK --> */ abs(currentScale - smartScale) < SMART_SCALE_TOLERANCE /* TNK <-- */ &&
                            abs(dx) >= autoScrollStopThreshold &&
                            abs(dx) > abs(dy)

                    resetAutoScrollActivationGestureState()
                    if (shouldActivate) {
                        autoScrollActivateListener?.invoke()
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    resetAutoScrollActivationGestureState()
                }
            }
        }

        fun handleAutoScrollTouchEvent(ev: MotionEvent): Boolean {
            if (!autoScrollGestureModeEnabled) return false

            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    resetAutoScrollGestureState()
                    autoScrollPointerActive = true
                    autoScrollStartX = ev.x
                    autoScrollStartY = ev.y
                    autoScrollLastY = ev.y
                    autoScrollDownTime = ev.eventTime
                    return true
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    autoScrollPointerActive = true
                    autoScrollMode = AutoScrollGestureMode.MOVE
                    autoScrollMoved = true
                    autoScrollTwoFingerLastY = averageY(ev)
                    autoScrollTwoFingerRemainder = 0f
                    stopScroll()
                    onManualScroll()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (ev.pointerCount >= 2 || autoScrollMode == AutoScrollGestureMode.MOVE) {
                        val currentY = averageY(ev)
                        val deltaY = currentY - autoScrollTwoFingerLastY
                        autoScrollTwoFingerLastY = currentY

                        autoScrollMode = AutoScrollGestureMode.MOVE
                        autoScrollMoved = true
                        autoScrollTwoFingerRemainder += -deltaY

                        val scrollDelta = autoScrollTwoFingerRemainder.toInt()
                        if (scrollDelta != 0) {
                            autoScrollTwoFingerRemainder -= scrollDelta
                            stopScroll()
                            onManualScroll()
                            scrollBy(0, scrollDelta)
                        }
                        return true
                    }

                    val dx = ev.x - autoScrollStartX
                    val dy = ev.y - autoScrollStartY
                    if (autoScrollMode == AutoScrollGestureMode.NONE) {
                        if (abs(dy) > touchSlop && abs(dy) >= abs(dx)) {
                            autoScrollMode = AutoScrollGestureMode.SPEED
                            autoScrollMoved = true
                            autoScrollLastY = ev.y
                            autoScrollSpeedAccumulator = 0f
                            stopScroll()
                            return true
                        }
                        if (abs(dx) > touchSlop && abs(dx) > abs(dy)) {
                            autoScrollMode = AutoScrollGestureMode.STOP
                            autoScrollMoved = true
                            stopScroll()
                        }
                    }

                    when (autoScrollMode) {
                        AutoScrollGestureMode.SPEED -> {
                            autoScrollSpeedAccumulator += autoScrollLastY - ev.y
                            val steps = (autoScrollSpeedAccumulator / autoScrollSpeedStep).toInt()
                            if (steps != 0) {
                                autoScrollSpeedAccumulator -= steps * autoScrollSpeedStep
                                autoScrollSpeedChangeListener?.invoke(steps)
                            }
                            autoScrollLastY = ev.y
                        }
                        AutoScrollGestureMode.STOP -> {
                            if (!autoScrollStopTriggered && abs(dx) >= autoScrollStopThreshold) {
                                autoScrollStopTriggered = true
                                autoScrollStopListener?.invoke()
                            }
                        }
                        else -> Unit
                    }
                    return true
                }
                MotionEvent.ACTION_POINTER_UP -> {
                    if (autoScrollMode == AutoScrollGestureMode.MOVE && ev.pointerCount - 1 < 2) {
                        autoScrollMode = AutoScrollGestureMode.NONE
                        autoScrollTwoFingerRemainder = 0f
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val shouldTogglePause =
                        !autoScrollMoved &&
                            !autoScrollStopTriggered &&
                            autoScrollMode != AutoScrollGestureMode.MOVE &&
                            ev.eventTime - autoScrollDownTime <= tapTimeout
                    resetAutoScrollGestureState()
                    if (shouldTogglePause) {
                        autoScrollTogglePauseListener?.invoke()
                    }
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    resetAutoScrollGestureState()
                    return true
                }
            }

            return true
        }
        // SY <--

        override fun onTouchEvent(ev: MotionEvent): Boolean {
            val action = ev.actionMasked
            val actionIndex = ev.actionIndex

            when (action) {
                MotionEvent.ACTION_DOWN -> {
                    scrollPointerId = ev.getPointerId(0)
                    downX = (ev.x + 0.5f).toInt()
                    downY = (ev.y + 0.5f).toInt()
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    scrollPointerId = ev.getPointerId(actionIndex)
                    downX = (ev.getX(actionIndex) + 0.5f).toInt()
                    downY = (ev.getY(actionIndex) + 0.5f).toInt()
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isDoubleTapping && isQuickScaling) {
                        return true
                    }

                    val index = ev.findPointerIndex(scrollPointerId)
                    if (index < 0) {
                        return false
                    }

                    val x = (ev.getX(index) + 0.5f).toInt()
                    val y = (ev.getY(index) + 0.5f).toInt()
                    var dx = x - downX
                    var dy = if (atFirstPosition || atLastPosition) y - downY else 0

                    if (!isZoomDragging && currentScale > 1f) {
                        var startScroll = false

                        if (abs(dx) > touchSlop) {
                            if (dx < 0) {
                                dx += touchSlop
                            } else {
                                dx -= touchSlop
                            }
                            startScroll = true
                        }
                        if (abs(dy) > touchSlop) {
                            if (dy < 0) {
                                dy += touchSlop
                            } else {
                                dy -= touchSlop
                            }
                            startScroll = true
                        }

                        if (startScroll) {
                            isZoomDragging = true
                        }
                    }

                    if (isZoomDragging) {
                        zoomScrollBy(dx, dy)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (isDoubleTapping && !isQuickScaling) {
                        listener.onDoubleTapConfirmed(ev)
                    }
                    isZoomDragging = false
                    isDoubleTapping = false
                    isQuickScaling = false
                }
                MotionEvent.ACTION_CANCEL -> {
                    isZoomDragging = false
                    isDoubleTapping = false
                    isQuickScaling = false
                }
            }
            return super.onTouchEvent(ev)
        }

        // SY -->
        private fun averageY(event: MotionEvent): Float {
            var total = 0f
            for (index in 0 until event.pointerCount) {
                total += event.getY(index)
            }
            return total / event.pointerCount
        }
        // SY <--
    }
}

// SY -->
private enum class AutoScrollGestureMode {
    NONE,
    SPEED,
    MOVE,
    STOP,
}
// SY <--

private const val ANIMATOR_DURATION_TIME = 200
private const val MIN_RATE = 0.5f
private const val DEFAULT_RATE = 1f

// TNK -->
// How close the scale has to be to the resting scale to count as resting there, past rounding
private const val SMART_SCALE_TOLERANCE = 0.01f

// TNK <--
private const val MAX_SCALE_RATE = 3f
