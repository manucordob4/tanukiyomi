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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tachiyomi.presentation.core.components.material.LocalFloatingBarPadding

/**
 * Tanukiyomi-specific file
 * Material 3 Expressive's floating navigation: a capsule over the bottom of the content, which scrolls on under it.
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
    val onLongClickLabel: String?,
)

@Composable
fun FloatingNavigationLayout(
    compact: Boolean,
    barVisible: Boolean,
    alwaysShowLabel: Boolean,
    iconsOnly: Boolean,
    items: List<FloatingNavItem>,
    content: @Composable () -> Unit,
) {
    // Lists scroll on under the capsule, and keep room to bring their last row above it
    val barSpace = animateDpAsState(
        targetValue = if (barVisible) BarHeight + BarMargin * 2 else 0.dp,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "barSpace",
    )
    Box(modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalFloatingBarPadding provides barSpace) {
            content()
        }
        AnimatedVisibility(
            visible = barVisible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = BarMargin, end = BarMargin, bottom = BarMargin),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            FloatingNavBar(compact = compact, alwaysShowLabel = alwaysShowLabel, iconsOnly = iconsOnly, items = items)
        }
    }
}

@Composable
private fun FloatingNavBar(
    compact: Boolean,
    alwaysShowLabel: Boolean,
    iconsOnly: Boolean,
    items: List<FloatingNavItem>,
) {
    Surface(
        shape = CircleShape,
        // Opaque: list text scrolling under a translucent bar mixed with the tab labels
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .height(BarHeight)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach {
                FloatingNavItemView(
                    it,
                    stacked = alwaysShowLabel,
                    iconsOnly = iconsOnly,
                    itemWidth = if (compact) 68.dp else 96.dp,
                    // Items narrow to share a screen too small for all of them, rather than pushing the last ones off
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingNavItemView(
    item: FloatingNavItem,
    stacked: Boolean,
    iconsOnly: Boolean,
    itemWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val showsTitleBeside = !stacked && item.selected && !iconsOnly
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
    // A full pill would round off the ends of a label that fills the item's width
    val clickShape = if (stacked) RoundedCornerShape(12.dp) else CircleShape
    val clickModifier = modifier
        .clip(clickShape)
        .combinedClickable(
            role = Role.Tab,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                item.onClick()
            },
            onLongClickLabel = item.onLongClickLabel,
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
            // Where the title is written next to it, the icon would only repeat it
            val iconLabel = if (stacked || showsTitleBeside) null else item.title
            Icon(painter = item.icon, contentDescription = iconLabel, tint = contentColor)
        }
    }

    if (stacked) {
        Column(
            modifier = clickModifier.width(itemWidth),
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
            val labelStyle = MaterialTheme.typography.labelMedium
            Text(
                text = item.title,
                style = labelStyle,
                color = contentColor,
                // Long titles, such as "Actualizaciones", shrink to fit the item instead of being cut off
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = labelStyle.fontSize),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp),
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
                visible = showsTitleBeside,
                enter = expandHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeIn(),
                exit = shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

private val BarHeight = 64.dp
private val BarMargin = 12.dp
