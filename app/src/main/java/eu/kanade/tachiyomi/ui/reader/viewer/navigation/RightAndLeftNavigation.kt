package eu.kanade.tachiyomi.ui.reader.viewer.navigation

import androidx.compose.ui.geometry.Rect
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences.TappingInvertMode
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation

/**
 * Visualization of default state without any inversion
 * +---+---+---+
 * | N | M | P |   P: Move Right
 * +---+---+---+
 * | N | M | P |   M: Menu
 * +---+---+---+
 * | N | M | P |   N: Move Left
 * +---+---+---+
 */
class RightAndLeftNavigation(
    invertMode: TappingInvertMode,
    isReversed: Boolean,
    // TNK -->
    smallerTapZone: Boolean,
    // TNK <--
) : ViewerNavigation(invertMode, isReversed, /* TNK --> */ smallerTapZone /* TNK <-- */) {

    override val regionList: List<Region> = listOf(
        Region(
            // TNK -->
            rect = Rect(0f, 0f, regionStart, 1f),
            // TNK <--
            type = NavigationRegion.LEFT,
        ),
        Region(
            // TNK -->
            rect = Rect(regionEnd, 0f, 1f, 1f),
            // TNK <--
            type = NavigationRegion.RIGHT,
        ),
    )
}
