package eu.kanade.tachiyomi.ui.reader.viewer.navigation

import androidx.compose.ui.geometry.Rect
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences.TappingInvertMode
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation

/**
 * Visualization of default state without any inversion
 * +---+---+---+
 * | P | P | P |   P: Previous
 * +---+---+---+
 * | P | M | N |   M: Menu
 * +---+---+---+
 * | N | N | N |   N: Next
 * +---+---+---+
 */
open class LNavigation(
    invertMode: TappingInvertMode,
    isReversed: Boolean,
    // TNK -->
    smallerTapZone: Boolean,
    // TNK <--
) : ViewerNavigation(invertMode, isReversed, /* TNK --> */ smallerTapZone /* TNK <-- */) {

    override val regionList: List<Region> = listOf(
        Region(
            // TNK -->
            rect = Rect(0f, regionStart, regionStart, regionEnd),
            // TNK <--
            type = NavigationRegion.PREV,
        ),
        Region(
            // TNK -->
            rect = Rect(0f, 0f, 1f, regionStart),
            // TNK <--
            type = NavigationRegion.PREV,
        ),
        Region(
            // TNK -->
            rect = Rect(regionEnd, regionStart, 1f, regionEnd),
            // TNK <--
            type = NavigationRegion.NEXT,
        ),
        Region(
            // TNK -->
            rect = Rect(0f, regionEnd, 1f, 1f),
            // TNK <--
            type = NavigationRegion.NEXT,
        ),
    )
}
