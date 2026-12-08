package eu.kanade.tachiyomi.ui.reader.viewer.navigation

import androidx.compose.ui.geometry.Rect
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences.TappingInvertMode
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation

/**
 * Visualization of default state without any inversion
 * +---+---+---+
 * | N | N | N |   P: Previous
 * +---+---+---+
 * | N | M | N |   M: Menu
 * +---+---+---+
 * | N | P | N |   N: Next
 * +---+---+---+
*/
class EdgeNavigation(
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
            type = NavigationRegion.NEXT,
        ),
        Region(
            // TNK -->
            rect = Rect(regionStart, regionEnd, regionEnd, 1f),
            // TNK <--
            type = NavigationRegion.PREV,
        ),
        Region(
            // TNK -->
            rect = Rect(regionEnd, 0f, 1f, 1f),
            // TNK <--
            type = NavigationRegion.NEXT,
        ),
    )
}
