package eu.kanade.presentation.library.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.tachiyomi.ui.library.LibraryItem
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.DragHandle
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen

/**
 * Tanukiyomi-specific file
 *
 * The whole library as one scrolling list, with a header per category that folds it away, instead of a tab per
 * category.
 */
@Composable
internal fun LibraryCategoryList(
    categories: List<Category>,
    getItemsForCategory: (Category) -> List<LibraryItem>,
    displayMode: LibraryDisplayMode,
    columns: Int,
    contentPadding: PaddingValues,
    selection: Set<Long>,
    searchQuery: String?,
    hasActiveFilters: Boolean,
    collapsedCategoryIds: Set<Long>,
    onToggleCollapsed: (Category) -> Unit,
    getReorderAction: (Category) -> (() -> Unit)?,
    getSortAction: (Category) -> (() -> Unit)?,
    getRenameAction: (Category) -> (() -> Unit)?,
    onClickManga: (Category, LibraryManga) -> Unit,
    onLongClickManga: (Category, LibraryManga) -> Unit,
    onClickContinueReading: ((LibraryManga) -> Unit)?,
    onGlobalSearchClicked: () -> Unit,
) {
    val isFiltering = !searchQuery.isNullOrEmpty() || hasActiveFilters
    // While searching or filtering, folded categories would hide matches and empty ones only add noise
    val sections = categories
        .map { it to getItemsForCategory(it) }
        .filter { (_, items) -> !isFiltering || items.isNotEmpty() }

    if (sections.isEmpty()) {
        EmptyScreen(
            stringRes = when {
                !searchQuery.isNullOrEmpty() -> MR.strings.no_results_found
                hasActiveFilters -> MR.strings.error_no_match
                else -> MR.strings.information_empty_library
            },
            modifier = Modifier.padding(contentPadding),
        )
        return
    }

    // List mode uses one column so every display mode shares one grid and its fast scroller
    val gridColumns = if (displayMode == LibraryDisplayMode.List) 1 else columns
    LazyLibraryGrid(
        modifier = Modifier.fillMaxSize(),
        columns = gridColumns,
        contentPadding = contentPadding,
    ) {
        globalSearchItem(searchQuery, onGlobalSearchClicked)

        sections.forEach { (category, items) ->
            val isCollapsed = !isFiltering && category.id in collapsedCategoryIds
            categoryHeader(
                category = category,
                count = items.size,
                isCollapsed = isCollapsed,
                onToggleCollapsed = { onToggleCollapsed(category) },
                onClickReorder = getReorderAction(category),
                onClickSort = getSortAction(category),
                onClickRename = getRenameAction(category),
            )
            if (!isCollapsed) {
                categoryItems(
                    category = category,
                    items = items,
                    displayMode = displayMode,
                    selection = selection,
                    onClickManga = onClickManga,
                    onLongClickManga = onLongClickManga,
                    onClickContinueReading = onClickContinueReading,
                )
            }
        }
    }
}

private fun LazyGridScope.categoryHeader(
    category: Category,
    count: Int,
    isCollapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    onClickReorder: (() -> Unit)?,
    onClickSort: (() -> Unit)?,
    onClickRename: (() -> Unit)?,
) {
    // Stays at the top while its entries scroll under it, so the category in view is always named
    stickyHeader(
        key = "header-${category.id}",
        contentType = "library_category_header",
    ) {
        // Sorting and renaming open on a long press, so the header doesn't repeat the toolbar's overflow menu
        var menuExpanded by remember { mutableStateOf(false) }
        val haptic = LocalHapticFeedback.current
        val hasMenu = onClickSort != null || onClickRename != null
        val arrowRotation by animateFloatAsState(
            targetValue = if (isCollapsed) 180f else 0f,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "foldArrow",
        )
        val foldLabel = stringResource(
            if (isCollapsed) TNKMR.strings.action_expand_category else TNKMR.strings.action_collapse_category,
        )
        // Headers below a folding category slide up and down with it
        Box(Modifier.animateItem()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .combinedClickable(
                        onClickLabel = foldLabel,
                        onClick = onToggleCollapsed,
                        onLongClickLabel = if (hasMenu) stringResource(MR.strings.action_menu) else null,
                        onLongClick = if (hasMenu) {
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuExpanded = true
                            }
                        } else {
                            null
                        },
                    )
                    .padding(start = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = category.visualName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row {
                    if (onClickReorder != null && !isCollapsed) {
                        IconButton(onClick = onClickReorder) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.DragHandle,
                                contentDescription = stringResource(TNKMR.strings.action_reorder),
                            )
                        }
                    }
                    IconButton(onClick = onToggleCollapsed) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.KeyboardArrowUp,
                            contentDescription = foldLabel,
                            modifier = Modifier.rotate(arrowRotation),
                        )
                    }
                }
            }
            CategoryHeaderMenu(
                expanded = menuExpanded,
                onDismiss = { menuExpanded = false },
                onClickSort = onClickSort,
                onClickRename = onClickRename,
            )
        }
    }
}

@Composable
private fun CategoryHeaderMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onClickSort: (() -> Unit)?,
    onClickRename: (() -> Unit)?,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (onClickSort != null) {
            DropdownMenuItem(
                text = { Text(stringResource(MR.strings.action_sort)) },
                onClick = {
                    onDismiss()
                    onClickSort()
                },
            )
        }
        if (onClickRename != null) {
            DropdownMenuItem(
                text = { Text(stringResource(MR.strings.action_rename_category)) },
                onClick = {
                    onDismiss()
                    onClickRename()
                },
            )
        }
    }
}

private fun LazyGridScope.categoryItems(
    category: Category,
    items: List<LibraryItem>,
    displayMode: LibraryDisplayMode,
    selection: Set<Long>,
    onClickManga: (Category, LibraryManga) -> Unit,
    onLongClickManga: (Category, LibraryManga) -> Unit,
    onClickContinueReading: ((LibraryManga) -> Unit)?,
) {
    val onClick: (LibraryManga) -> Unit = { onClickManga(category, it) }
    val onLongClick: (LibraryManga) -> Unit = { onLongClickManga(category, it) }
    items(
        items = items,
        // An entry can sit in several categories, so its id alone isn't unique in the list
        key = { "${category.id}-${it.id}" },
        contentType = { "library_category_list_item" },
    ) { libraryItem ->
        // Entries fade in and out as their category folds, and move as filters and sorting change
        Box(Modifier.animateItem()) {
            when (displayMode) {
                LibraryDisplayMode.List -> LibraryListItem(
                    libraryItem = libraryItem,
                    selection = selection,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onClickContinueReading = onClickContinueReading,
                )
                LibraryDisplayMode.CompactGrid, LibraryDisplayMode.CoverOnlyGrid -> LibraryCompactGridItem(
                    libraryItem = libraryItem,
                    selection = selection,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onClickContinueReading = onClickContinueReading,
                    showTitle = displayMode is LibraryDisplayMode.CompactGrid,
                )
                LibraryDisplayMode.ComfortableGrid, LibraryDisplayMode.ComfortableGridPanorama -> LibraryComfortableGridItem(
                    libraryItem = libraryItem,
                    selection = selection,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onClickContinueReading = onClickContinueReading,
                    usePanoramaCover = displayMode is LibraryDisplayMode.ComfortableGridPanorama,
                )
            }
        }
    }
}
