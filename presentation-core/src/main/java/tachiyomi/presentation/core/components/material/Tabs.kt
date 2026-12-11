package tachiyomi.presentation.core.components.material

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TabIndicatorScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import tachiyomi.presentation.core.components.Pill

@Composable
fun TabText(text: String, badgeCount: Int? = null) {
    val pillAlpha = if (isSystemInDarkTheme()) 0.12f else 0.08f
    // TNK -->
    val tabTextStyle = MaterialTheme.typography.titleSmall
    // TNK <--

    Layout(
        content = {
            Text(
                text = text,
                // TNK -->
                // A long title, such as "Filtro personalizado", shrinks to fit its tab before it is cut off
                autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = tabTextStyle.fontSize),
                // TNK <--
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (badgeCount != null) {
                Pill(
                    text = "$badgeCount",
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = pillAlpha),
                    fontSize = 10.sp,
                )
            }
        },
    ) { measurables, constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val badge = measurables.getOrNull(1)?.measure(looseConstraints)
        val badgeWidth = badge?.width ?: 0
        // The label gets what the badge leaves, unlike with Modifier.weight even in scrollable rows' unbounded tabs
        val label = measurables[0].measure(looseConstraints.offset(horizontal = -badgeWidth))
        val height = maxOf(label.height, badge?.height ?: 0)
        layout(label.width + badgeWidth, height) {
            label.placeRelative(0, (height - label.height) / 2)
            badge?.placeRelative(label.width, (height - badge.height) / 2)
        }
    }
}

// TNK -->

/**
 * Expressive pill behind the selected tab. Pair it with `divider = {}` on the row and
 * `selectedContentColor = onSecondaryContainer` on the tabs.
 */
@Composable
fun TabIndicatorScope.PillTabIndicator(selectedTabIndex: Int) {
    Box(
        modifier = Modifier
            .tabIndicatorOffset(selectedTabIndex)
            // Tab rows place the indicator after the tabs, so it would cover their labels
            .zIndex(-1f)
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
    )
}
// TNK <--
