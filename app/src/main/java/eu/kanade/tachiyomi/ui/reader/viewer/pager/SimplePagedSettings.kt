package eu.kanade.tachiyomi.ui.reader.viewer.pager

import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.viewer.DualPageSettings

/**
 * Settings only the pager viewers use, all of them part of what the pages are made with.
 */
data class SimplePagedSettings(
    override val dualPageSplit: Boolean,
    override val dualPageInvert: Boolean,
    override val dualPageRotateToFit: Boolean,
    override val dualPageRotateToFitInvert: Boolean,
    // SY -->
    val usePageTransitions: Boolean,
    val pageLayout: Int,
    val invertDoublePages: Boolean,
    val centerMarginType: Int,
    // SY <--
    // TNK -->
    val disableZoomIn: Boolean,
    val doubleTapZoom: Boolean,
    val firstPageAlone: Boolean,
    val detectSplitSpreads: Boolean,
    val longPressZoom: Boolean,
    /** Null to scale spreads like single pages. */
    val doublePageScaleType: ReaderPreferences.ScaleType?,
    /** Null to start spreads where single pages start. */
    val doublePageZoomStart: ReaderPreferences.ZoomStartType?,
    /** In dp. */
    val verticalInset: Int,
    // TNK <--
) : DualPageSettings
