package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import mihon.app.di.appGraph
import tachiyomi.presentation.core.components.FastScrollLazyVerticalGrid
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.plus

@Composable
internal fun LazyLibraryGrid(
    modifier: Modifier = Modifier,
    columns: Int,
    contentPadding: PaddingValues,
    content: LazyGridScope.() -> Unit,
) {
    // TNK -->
    val context = LocalContext.current
    val autoCoverSize by remember { context.appGraph.libraryPreferences.autoCoverSize }.collectAsState()
    val gridContentPadding = contentPadding + PaddingValues(8.dp)
    BoxWithConstraints(modifier = modifier) {
        val layoutDirection = LocalLayoutDirection.current
        val density = LocalDensity.current
        // The cell width LazyVerticalGrid gives each item, worked out the same way
        val badgeScale = with(density) {
            val spacing = CommonMangaItemDefaults.GridHorizontalSpacer.roundToPx()
            val availableWidth = constraints.maxWidth -
                gridContentPadding.calculateStartPadding(layoutDirection).roundToPx() -
                gridContentPadding.calculateEndPadding(layoutDirection).roundToPx()
            val columnCount = if (columns == 0) {
                ((availableWidth + spacing) / (autoCoverSize.dp.roundToPx() + spacing)).coerceAtLeast(1)
            } else {
                columns
            }
            gridBadgeScale((availableWidth - spacing * (columnCount - 1)) / columnCount)
        }
        CompositionLocalProvider(LocalGridBadgeScale provides badgeScale) {
            // TNK <--
            FastScrollLazyVerticalGrid(
                columns = if (columns == 0) GridCells.Adaptive(/* TNK --> */ autoCoverSize.dp /* TNK <-- */) else GridCells.Fixed(columns),
                modifier = /* TNK --> */ Modifier.fillMaxSize() /* TNK <-- */,
                contentPadding = /* TNK --> */ gridContentPadding /* TNK <-- */,
                verticalArrangement = Arrangement.spacedBy(CommonMangaItemDefaults.GridVerticalSpacer),
                horizontalArrangement = Arrangement.spacedBy(CommonMangaItemDefaults.GridHorizontalSpacer),
                content = content,
            )
            // TNK -->
        }
    }
    // TNK <--
}

internal fun LazyGridScope.globalSearchItem(
    searchQuery: String?,
    onGlobalSearchClicked: () -> Unit,
) {
    if (!searchQuery.isNullOrEmpty()) {
        item(
            span = { GridItemSpan(maxLineSpan) },
            contentType = { "library_global_search_item" },
        ) {
            GlobalSearchItem(
                searchQuery = searchQuery,
                onClick = onGlobalSearchClicked,
            )
        }
    }
}
