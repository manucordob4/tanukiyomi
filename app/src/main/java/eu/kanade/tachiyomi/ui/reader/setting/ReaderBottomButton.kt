package eu.kanade.tachiyomi.ui.reader.setting

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR

/**
 * SY-specific file
 */
enum class ReaderBottomButton(val value: String, val stringRes: StringResource) {
    ViewChapters("vc", MR.strings.action_view_chapters),
    WebView("wb", MR.strings.action_open_in_web_view),
    Browser("br", MR.strings.action_open_in_browser),
    Share("sh", MR.strings.action_share),
    ReadingMode("rm", MR.strings.viewer),
    Rotation("rot", MR.strings.rotation_type),
    CropBordersPager("cbp", SYMR.strings.pref_crop_borders_pager),
    CropBordersContinuesVertical("cbc", SYMR.strings.pref_crop_borders_continuous_vertical),
    CropBordersWebtoon("cbw", SYMR.strings.pref_crop_borders_webtoon),
    PageLayout("pl", SYMR.strings.page_layout),

    // TNK -->
    Bookmark("bm", MR.strings.action_bookmark),
    PageGrid("pg", TNKMR.strings.action_page_grid),
    // TNK <--
    ;

    fun isIn(buttons: Collection<String>) = value in buttons

    companion object {
        val BUTTONS_DEFAULTS = setOf(
            ViewChapters,
            WebView,
            CropBordersPager,
            CropBordersContinuesVertical,
            PageLayout,
            // TNK -->
            PageGrid,
            // TNK <--
        ).map { it.value }.toSet()
    }
}
