package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.CommonMangaItemDefaults
import eu.kanade.presentation.library.components.MangaComfortableGridItem
import eu.kanade.presentation.util.formatChapterNumber
import tachiyomi.domain.chapter.model.ChapterSummary
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.Badge
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun GlobalSearchCardRow(
    titles: List<Manga>,
    getManga: @Composable (Manga) -> State<Manga>,
    onClick: (Manga) -> Unit,
    onLongClick: (Manga) -> Unit,
    // TNK -->
    selection: Set<Long> = emptySet(),
    getChapterInfo: (@Composable (Manga) -> State<ChapterSummary?>)? = null,
    // TNK <--
) {
    if (titles.isEmpty()) {
        EmptyResultItem()
        return
    }
    // TNK -->
    // Feeds and recommendations can repeat an entry, and a repeated key crashes the row.
    val uniqueTitles = remember(titles) { titles.distinctBy { it.key() } }
    // TNK <--

    LazyRow(
        contentPadding = PaddingValues(MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
    ) {
        items(/* TNK --> */ uniqueTitles, key = { it.key() } /* TNK <-- */) {
            val title by getManga(it)
            MangaItem(
                title = title.title,
                cover = title.asMangaCover(),
                isFavorite = title.favorite,
                onClick = { onClick(title) },
                onLongClick = { onLongClick(title) },
                // TNK -->
                isSelected = title.id in selection,
                chapterInfo = getChapterInfo?.invoke(title)?.value,
                // TNK <--
            )
        }
    }
}

// TNK -->
private fun Manga.key() = "$source:$url"
// TNK <--

@Composable
private fun MangaItem(
    title: String,
    cover: MangaCover,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    // TNK -->
    isSelected: Boolean,
    chapterInfo: ChapterSummary?,
    // TNK <--
) {
    Box(modifier = Modifier.width(96.dp)) {
        MangaComfortableGridItem(
            title = title,
            titleMaxLines = 3,
            coverData = cover,
            coverBadgeStart = {
                InLibraryBadge(enabled = isFavorite)
            },
            // TNK -->
            coverBadgeEnd = chapterInfo?.takeIf { it.chapterCount > 0 }?.let { info ->
                { ChapterInfoBadges(info) }
            },
            // TNK <--
            coverAlpha = if (isFavorite) CommonMangaItemDefaults.BrowseFavoriteCoverAlpha else 1f,
            onClick = onClick,
            onLongClick = onLongClick,
            // TNK -->
            isSelected = isSelected,
            // TNK <--
        )
    }
}

// TNK -->
@Composable
private fun ChapterInfoBadges(info: ChapterSummary) {
    // Sources report an unknown chapter number as -1
    info.latestChapterNumber?.takeIf { it >= 0 }?.let { latest ->
        Badge(text = stringResource(TNKMR.strings.badge_latest_chapter, formatChapterNumber(latest)))
    }
    Badge(
        text = info.chapterCount.toString(),
        color = MaterialTheme.colorScheme.tertiary,
        textColor = MaterialTheme.colorScheme.onTertiary,
    )
}
// TNK <--

@Composable
private fun EmptyResultItem() {
    Text(
        text = stringResource(MR.strings.no_results_found),
        modifier = Modifier
            .padding(
                horizontal = MaterialTheme.padding.medium,
                vertical = MaterialTheme.padding.small,
            ),
    )
}
