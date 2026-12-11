package eu.kanade.presentation.history.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.more.settings.widget.SegmentHorizontalPadding
import eu.kanade.presentation.util.formatChapterNumber
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.ListGroupHeader
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

private val ItemWidth = 140.dp

/**
 * Tanukiyomi-specific file
 * Covers of the entries being read, tapped to resume them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContinueReadingCarousel(
    items: List<HistoryWithRelations>,
    onClickResume: (HistoryWithRelations) -> Unit,
    onLongClick: (HistoryWithRelations) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(bottom = MaterialTheme.padding.small)) {
        ListGroupHeader(
            text = stringResource(TNKMR.strings.label_continue_reading),
            modifier = Modifier.padding(horizontal = SegmentHorizontalPadding),
        )
        HorizontalMultiBrowseCarousel(
            state = rememberCarouselState { items.size },
            preferredItemWidth = ItemWidth,
            itemSpacing = MaterialTheme.padding.small,
            contentPadding = PaddingValues(horizontal = SegmentHorizontalPadding),
            // A cover's height, so the widest item shows it whole
            modifier = Modifier.height(ItemWidth * 3 / 2),
        ) { index ->
            val item = items[index]
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .maskClip(MaterialTheme.shapes.large)
                    .combinedClickable(
                        onClick = { onClickResume(item) },
                        onLongClick = { onLongClick(item) },
                    ),
            ) {
                MangaCover.Book(
                    data = item.coverData,
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxHeight(),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                        .padding(MaterialTheme.padding.small),
                ) {
                    Text(
                        text = item.title,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // Sources report an unknown chapter number as -1
                    if (item.chapterNumber >= 0) {
                        Text(
                            text = stringResource(MR.strings.display_mode_chapter, formatChapterNumber(item.chapterNumber)),
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
