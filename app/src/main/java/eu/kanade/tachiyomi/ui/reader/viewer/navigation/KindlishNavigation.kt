package eu.kanade.tachiyomi.ui.reader.viewer.navigation

import androidx.compose.ui.geometry.Rect
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences.TappingInvertMode
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation

/**
 * Visualization of default state without any inversion
 * +---+---+---+
 * | M | M | M |   P: Previous
 * +---+---+---+
 * | P | N | N |   M: Menu
 * +---+---+---+
 * | P | N | N |   N: Next
 * +---+---+---+
*/
class KindlishNavigation(
    invertMode: TappingInvertMode,
    isReversed: Boolean,
    // TNK -->
    smallerTapZone: Boolean,
    // TNK <--
) : ViewerNavigation(invertMode, isReversed, /* TNK --> */ smallerTapZone /* TNK <-- */) {

    override val regionList: List<Region> = listOf(
        Region(
            // TNK -->
            rect = Rect(regionStart, regionStart, 1f, 1f),
            // TNK <--
            type = NavigationRegion.NEXT,
        ),
        Region(
            // TNK -->
            rect = Rect(0f, regionStart, regionStart, 1f),
            // TNK <--
            type = NavigationRegion.PREV,
        ),
    )
}
