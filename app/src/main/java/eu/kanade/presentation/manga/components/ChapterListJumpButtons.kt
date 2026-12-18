package eu.kanade.presentation.manga.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.manga.ChapterList
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.ArrowUpward
import mihon.icons.materialsymbols.rounded.Book
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tanukiyomi-specific file
 *
 * Small buttons over the read button: one back to the top of the entry, one to the next unread chapter when it's
 * off screen. Side by side, so they cover fewer chapter rows than stacked.
 */
@Composable
fun ChapterListJumpButtons(
    listState: LazyListState,
    visibleListItems: List<ChapterList>,
    nextUnreadChapterId: Long?,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val nextUnreadIndex = remember(visibleListItems, nextUnreadChapterId) {
        visibleListItems.indexOfFirst { it is ChapterList.Item && it.chapter.id == nextUnreadChapterId }
    }
    val isScrolledDown by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    val isNextUnreadOffScreen by remember(nextUnreadIndex, visibleListItems.size, listState) {
        derivedStateOf {
            if (nextUnreadIndex == -1) return@derivedStateOf false
            val listIndex = listState.layoutInfo.totalItemsCount - visibleListItems.size + nextUnreadIndex
            listState.layoutInfo.visibleItemsInfo.none { it.index == listIndex }
        }
    }

    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimatedVisibility(visible = isScrolledDown, enter = fadeIn(), exit = fadeOut()) {
            SmallFloatingActionButton(
                onClick = { scope.launch { listState.animateScrollToItem(0) } },
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.ArrowUpward,
                    contentDescription = stringResource(MR.strings.action_move_to_top),
                )
            }
        }
        AnimatedVisibility(visible = isNextUnreadOffScreen, enter = fadeIn(), exit = fadeOut()) {
            SmallFloatingActionButton(
                shape = CircleShape,
                onClick = {
                    // A third of the way down, clear of the top bar the list draws under
                    val offset = -listState.layoutInfo.viewportSize.height / 3
                    scope.launch { listState.scrollToChapter(visibleListItems, nextUnreadIndex, offset) }
                },
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Book,
                    contentDescription = stringResource(TNKMR.strings.action_jump_to_next_unread),
                )
            }
        }
    }
}
