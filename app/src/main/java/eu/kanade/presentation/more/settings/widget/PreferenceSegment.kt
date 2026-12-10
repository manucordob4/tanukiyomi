package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Tanukiyomi-specific file
 * Draws a preference as one segment of its group's card: the group's first and last rows round the card's outer
 * corners and the rows between join with small corners, as in Material 3 Expressive lists.
 */
@Composable
fun Modifier.preferenceSegment(index: Int, count: Int): Modifier {
    if (index < 0 || count <= 0) return this
    val outer = 24.dp
    val inner = 6.dp
    val top = if (index == 0) outer else inner
    val bottom = if (index == count - 1) outer else inner
    val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    return this
        .padding(horizontal = SegmentHorizontalPadding)
        .padding(bottom = if (index == count - 1) 0.dp else SegmentGap)
        .clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainer)
}

/**
 * The place of each row in its group, for [preferenceSegment], where groups are the runs of rows between headers.
 */
fun <T> segmentsOf(items: List<T>, isHeader: (T) -> Boolean): Map<T, Pair<Int, Int>> = buildMap {
    val group = mutableListOf<T>()
    fun closeGroup() {
        group.forEachIndexed { index, item -> put(item, index to group.size) }
        group.clear()
    }
    items.forEach { if (isHeader(it)) closeGroup() else group += it }
    closeGroup()
}

/**
 * Container and icon colours for the icon of a card's row at [index]: green and sand in turn, both from the brand,
 * since every accent hue at once looked like a rainbow.
 */
@Composable
fun cardIconColors(index: Int): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return if (index % 2 == 0) {
        colors.primaryContainer to colors.onPrimaryContainer
    } else {
        colors.secondaryContainer to colors.onSecondaryContainer
    }
}

internal val SegmentHorizontalPadding = 16.dp
private val SegmentGap = 2.dp
