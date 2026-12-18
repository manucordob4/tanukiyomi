package eu.kanade.presentation.manga.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Favorite
import mihon.icons.materialsymbols.rounded.HourglassEmpty
import mihon.icons.materialsymbols.rounded.Public
import mihon.icons.materialsymbols.rounded.Sync
import mihon.icons.materialsymbols.roundedfilled.Favorite
import mihon.icons.sy.materialsymbols.SYMaterialSymbols
import mihon.icons.sy.materialsymbols.automirroredrounded.CallMerge
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 * The entry's actions as pills: library, update interval, tracking, WebView and merge. They wrap onto
 * more lines, or scroll sideways when [scrollable].
 */
@Composable
fun MangaActionPills(
    favorite: Boolean,
    trackingCount: Int,
    nextUpdate: Instant?,
    isUserIntervalMode: Boolean,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,
    onEditIntervalClicked: (() -> Unit)?,
    onEditCategory: (() -> Unit)?,
    onMergeClicked: (() -> Unit)?,
    scrollable: Boolean,
    modifier: Modifier = Modifier,
) {
    val nextUpdateDays = remember(nextUpdate) {
        nextUpdate?.let { Clock.System.now().daysUntil(it, TimeZone.currentSystemDefault()).coerceAtLeast(0) }
    }
    val haptic = LocalHapticFeedback.current
    val pills = @Composable { pillModifier: Modifier ->
        ActionPill(
            modifier = pillModifier,
            text = stringResource(if (favorite) MR.strings.in_library else MR.strings.add_to_library),
            icon = if (favorite) MaterialSymbols.RoundedFilled.Favorite else MaterialSymbols.Rounded.Favorite,
            filled = favorite,
            onClick = {
                // Removing asks first, so only adding is confirmed here
                if (!favorite) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onAddToLibraryClicked()
            },
            onLongClick = onEditCategory,
        )
        ActionPill(
            modifier = pillModifier,
            text = if (trackingCount == 0) {
                stringResource(MR.strings.manga_tracking_tab)
            } else {
                pluralStringResource(MR.plurals.num_trackers, count = trackingCount, trackingCount)
            },
            icon = if (trackingCount == 0) MaterialSymbols.Rounded.Sync else MaterialSymbols.Rounded.Check,
            highlighted = trackingCount > 0,
            onClick = onTrackingClicked,
        )
        if (onWebViewClicked != null) {
            ActionPill(
                modifier = pillModifier,
                text = stringResource(MR.strings.action_web_view),
                icon = MaterialSymbols.Rounded.Public,
                onClick = onWebViewClicked,
                onLongClick = onWebViewLongClicked,
            )
        }
        ActionPill(
            modifier = pillModifier,
            text = when (nextUpdateDays) {
                null -> stringResource(MR.strings.not_applicable)
                0 -> stringResource(MR.strings.manga_interval_expected_update_soon)
                else -> pluralStringResource(MR.plurals.day, count = nextUpdateDays, nextUpdateDays)
            },
            icon = MaterialSymbols.Rounded.HourglassEmpty,
            highlighted = isUserIntervalMode,
            onClick = { onEditIntervalClicked?.invoke() },
        )
        if (onMergeClicked != null) {
            ActionPill(
                modifier = pillModifier,
                text = stringResource(SYMR.strings.merge),
                icon = SYMaterialSymbols.AutoMirroredRounded.CallMerge,
                onClick = onMergeClicked,
            )
        }
    }
    val spacing = Arrangement.spacedBy(8.dp)
    if (scrollable) {
        Row(
            modifier = modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = spacing,
        ) { pills(Modifier) }
    } else {
        // Rows of two pills of the same width, so the last one isn't left alone on a short row
        FlowRow(
            modifier = modifier,
            horizontalArrangement = spacing,
            verticalArrangement = spacing,
            maxItemsInEachRow = 2,
        ) { pills(Modifier.weight(1f)) }
    }
}

@Composable
private fun ActionPill(
    modifier: Modifier,
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    filled: Boolean = false,
    highlighted: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val contentColor = when {
        filled -> colors.onPrimary
        highlighted -> colors.primary
        else -> colors.onSurface
    }
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .then(
                if (filled) {
                    Modifier.background(colors.primary)
                } else {
                    Modifier.border(1.dp, colors.outline, CircleShape)
                },
            )
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
