package eu.kanade.tachiyomi.ui.reader.viewer.webgpu

import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences

/**
 * Settings only the paged WebGPU viewers use.
 */
data class WebGpuPagedSettings(
    val page: Page,
    val common: WebGpuSettings,
) {

    /**
     * What the pages are made with, so a change remakes them.
     */
    data class Page(
        val dualPageView: ReaderPreferences.DualPageView,
        // TNK -->
        /** Turns pages over a spine like the other paged readers' book turn, in place of the transitions. */
        val bookPageTurn: Boolean,
        val firstPageAlone: Boolean,
        val invertDoublePages: Boolean,
        val detectSplitSpreads: Boolean,
        /** Null to scale spreads like single pages. */
        val doublePageScaleType: ReaderPreferences.ScaleType?,
        /** Null to start spreads where single pages start. */
        val doublePageZoomStart: ReaderPreferences.ZoomStartType?,
        /** A [eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerConfig.CenterMarginType]. */
        val centerMarginType: Int,
        // TNK <--
        val transitionAnimation: ReaderPreferences.TransitionAnimation,
        val transitionAnimationDual: ReaderPreferences.TransitionAnimation,
        val cutoutMode: ReaderPreferences.CutoutMode,
        val cutoutModeDual: ReaderPreferences.CutoutMode,
        val cropInsteadOfZoom: Boolean,
    )
}
