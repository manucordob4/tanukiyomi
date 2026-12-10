package eu.kanade.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Tanukiyomi-specific file
 * Material 3 Expressive's floating navigation: a capsule along the bottom on phones, and a vertical capsule at the
 * start on tablets, which keeps its own column so it never covers the content.
 */
@Immutable
data class FloatingNavItem(
    val key: Any,
    val title: String,
    val icon: Painter,
    val selected: Boolean,
    val badge: (@Composable () -> Unit)?,
    val onClick: () -> Unit,
    val onLongClick: (() -> Unit)?,
)

@Composable
fun FloatingNavigationLayout(
    vertical: Boolean,
    barVisible: Boolean,
    alwaysShowLabel: Boolean,
    items: List<FloatingNavItem>,
    content: @Composable () -> Unit,
) {
    if (vertical) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
                    .padding(start = 12.dp, end = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                FloatingNavBar(vertical = true, alwaysShowLabel = alwaysShowLabel, items = items)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .consumeWindowInsets(WindowInsets.systemBars.only(WindowInsetsSides.Start)),
            ) {
                content()
            }
        }
        return
    }

    val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // The content ends above the capsule, so nothing hides under it
    val barSpace by animateDpAsState(
        targetValue = if (barVisible) BarHeight + BarMargin * 2 + navigationBarBottom else 0.dp,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "barSpace",
    )
    // The expressive spring overshoots past zero, which padding can't take
    val contentBottom = barSpace.coerceAtLeast(0.dp)
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .padding(bottom = contentBottom)
                .consumeWindowInsets(PaddingValues(bottom = contentBottom)),
        ) {
            content()
        }
        AnimatedVisibility(
            visible = barVisible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = BarMargin),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            FloatingNavBar(vertical = false, alwaysShowLabel = alwaysShowLabel, items = items)
        }
    }
}

@Composable
private fun FloatingNavBar(
    vertical: Boolean,
    alwaysShowLabel: Boolean,
    items: List<FloatingNavItem>,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        val stacked = vertical || alwaysShowLabel
        if (vertical) {
            Column(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items.forEach { FloatingNavItemView(it, stacked = true) }
            }
        } else {
            Row(
                modifier = Modifier
                    .height(BarHeight)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { FloatingNavItemView(it, stacked = stacked) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingNavItemView(item: FloatingNavItem, stacked: Boolean) {
    val haptic = LocalHapticFeedback.current
    val indicatorColor by animateColorAsState(
        targetValue = if (item.selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "indicator",
    )
    val contentColor = if (item.selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val clickModifier = Modifier
        .clip(CircleShape)
        .combinedClickable(
            role = Role.Tab,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                item.onClick()
            },
            onLongClick = item.onLongClick?.let { longClick ->
                {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    longClick()
                }
            },
        )
        .semantics { selected = item.selected }

    val icon: @Composable () -> Unit = {
        BadgedBox(badge = { item.badge?.invoke() }) {
            Icon(painter = item.icon, contentDescription = item.title, tint = contentColor)
        }
    }

    if (stacked) {
        Column(
            modifier = clickModifier.width(StackedItemWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 56.dp, height = 32.dp)
                    .background(indicatorColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
            )
        }
    } else {
        Row(
            modifier = clickModifier
                .height(48.dp)
                .background(indicatorColor, CircleShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            AnimatedVisibility(
                visible = item.selected,
                enter = expandHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeIn(),
                exit = shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

private val BarHeight = 64.dp
private val BarMargin = 12.dp
private val StackedItemWidth = 88.dp
