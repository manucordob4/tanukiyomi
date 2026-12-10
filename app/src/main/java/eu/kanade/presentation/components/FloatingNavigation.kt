package eu.kanade.presentation.components

import android.os.Build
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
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
import tachiyomi.presentation.core.components.material.LocalFloatingBarPadding

/**
 * Tanukiyomi-specific file
 * Material 3 Expressive's floating navigation: a translucent capsule over the bottom of the content, which scrolls on
 * under it, blurred.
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
    compact: Boolean,
    barVisible: Boolean,
    alwaysShowLabel: Boolean,
    items: List<FloatingNavItem>,
    content: @Composable () -> Unit,
) {
    // Lists scroll on under the capsule, and keep room to bring their last row above it
    val barSpace by animateDpAsState(
        targetValue = if (barVisible) BarHeight + BarMargin * 2 else 0.dp,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "barSpace",
    )
    val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.blurBehindBar(barVisible, BarHeight + BarMargin * 2 + navigationBarBottom)) {
            CompositionLocalProvider(LocalFloatingBarPadding provides barSpace) {
                content()
            }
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
            FloatingNavBar(compact = compact, alwaysShowLabel = alwaysShowLabel, items = items)
        }
    }
}

/** Blurs the strip of content under the capsule, more towards the bottom, so the capsule reads over covers. */
private fun Modifier.blurBehindBar(enabled: Boolean, height: Dp): Modifier {
    // RenderEffect blur exists from Android 12 on
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    return blur {
        edgeTreatment = BlurredEdgeTreatment.Rectangle
        val fullHeight = size.height.toPx()
        if (fullHeight <= 0f) return@blur
        val stripStart = (1f - height.toPx() / fullHeight).coerceIn(0f, 1f)
        blurRadiusSpec = BlurRadiusSpec.verticalGradient(
            listOf(
                BlurStop(0f, 0.dp),
                BlurStop(stripStart, 0.dp),
                BlurStop(1f, BarBlurRadius),
            ),
        )
    }
}

@Composable
private fun FloatingNavBar(
    compact: Boolean,
    alwaysShowLabel: Boolean,
    items: List<FloatingNavItem>,
) {
    Surface(
        shape = CircleShape,
        // Translucent, so the blurred covers show through
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f),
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
                FloatingNavItemView(it, stacked = alwaysShowLabel, itemWidth = if (compact) 68.dp else 96.dp)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingNavItemView(item: FloatingNavItem, stacked: Boolean, itemWidth: Dp) {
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
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp),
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
private val BarBlurRadius = 20.dp
