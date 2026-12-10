package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import eu.kanade.tachiyomi.ui.library.LibraryItem
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaCover

@Composable
internal fun LibraryComfortableGrid(
    items: List<LibraryItem>,
    columns: Int,
    contentPadding: PaddingValues,
    selection: Set<Long>,
    onClick: (LibraryManga) -> Unit,
    onLongClick: (LibraryManga) -> Unit,
    onClickContinueReading: ((LibraryManga) -> Unit)?,
    searchQuery: String?,
    onGlobalSearchClicked: () -> Unit,
    // TNK -->
    usePanoramaCover: Boolean = false,
    // TNK <--
) {
    LazyLibraryGrid(
        modifier = Modifier.fillMaxSize(),
        columns = columns,
        contentPadding = contentPadding,
    ) {
        globalSearchItem(searchQuery, onGlobalSearchClicked)

        items(
            items = items,
            contentType = { "library_comfortable_grid_item" },
            /* TNK --> */ key = { it.libraryManga.id }, /* TNK <-- */
        ) { libraryItem ->
            // TNK -->
            // Covers move into place as filters and sorting change the list
            Box(Modifier.animateItem()) {
                LibraryComfortableGridItem(
                    libraryItem = libraryItem,
                    selection = selection,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onClickContinueReading = onClickContinueReading,
                    usePanoramaCover = usePanoramaCover,
                )
            }
            // TNK <--
        }
    }
}

// TNK -->

/**
 * One entry of the library, shared by the category pager and the collapsible category list.
 */
@Composable
internal fun LibraryComfortableGridItem(
    libraryItem: LibraryItem,
    selection: Set<Long>,
    onClick: (LibraryManga) -> Unit,
    onLongClick: (LibraryManga) -> Unit,
    onClickContinueReading: ((LibraryManga) -> Unit)?,
    usePanoramaCover: Boolean,
) {
    val manga = libraryItem.libraryManga.manga
    MangaComfortableGridItem(
        isSelected = manga.id in selection,
        title = manga.title,
        coverData = MangaCover(
            mangaId = manga.id,
            sourceId = manga.source,
            isMangaFavorite = manga.favorite,
            /* SY --> */ ogUrl /* SY <-- */ = manga.thumbnailUrl,
            lastModified = manga.coverLastModified,
        ),
        coverBadgeStart = {
            DownloadsBadge(count = libraryItem.badges.downloadCount)
            UnreadBadge(
                count = libraryItem.badges.unreadCount,
                // TNK -->
                asDot = libraryItem.badges.unreadAsDot,
                // TNK <--
            )
        },
        coverBadgeEnd = {
            LanguageBadge(
                isLocal = libraryItem.badges.isLocal,
                sourceLanguage = libraryItem.badges.sourceLanguage,
                // TNK -->
                useLangIcon = libraryItem.badges.useLangIcon,
                // TNK <--
            )
            // TNK -->
            SourceIconBadge(source = libraryItem.badges.source)
            // TNK <--
        },
        onLongClick = { onLongClick(libraryItem.libraryManga) },
        onClick = { onClick(libraryItem.libraryManga) },
        onClickContinueReading = if (onClickContinueReading != null && libraryItem.unreadCount > 0) {
            { onClickContinueReading(libraryItem.libraryManga) }
        } else {
            null
        },
        // TNK -->
        usePanoramaCover = usePanoramaCover,
        // TNK <--
    )
}
// TNK <--
