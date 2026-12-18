package eu.kanade.presentation.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.components.SelectionCount
import eu.kanade.presentation.components.SelectionModeSwitch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.FlipToBack
import mihon.icons.materialsymbols.rounded.SelectAll
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import tachiyomi.presentation.core.components.Pill
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active

@Composable
fun LibraryToolbar(
    hasActiveFilters: Boolean,
    selectedCount: Int,
    title: LibraryToolbarTitle,
    onClickUnselectAll: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
    onClickFilter: () -> Unit,
    onClickRefresh: () -> Unit,
    onClickGlobalUpdate: () -> Unit,
    onClickOpenRandomManga: () -> Unit,
    // TNK -->
    onClickOpenRandomMangaFromLibrary: () -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    onClickReorder: (() -> Unit)?,
    onClickSavedSearches: () -> Unit,
    onClickSmartCollections: () -> Unit,
    // TNK <--
    // SY -->
    onClickSyncNow: () -> Unit,
    onClickSyncExh: (() -> Unit)?,
    isSyncEnabled: Boolean,
    // SY <--
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    // TNK -->
    searchEnabled: Boolean,
    // TNK <--
    scrollBehavior: TopAppBarScrollBehavior?,
) = /* TNK --> */ SelectionModeSwitch(selectedCount > 0) { selecting ->
    /* TNK <-- */
    when {
        /* TNK --> */ selecting /* TNK <-- */ -> LibrarySelectionToolbar(
            selectedCount = selectedCount,
            onClickUnselectAll = onClickUnselectAll,
            onClickSelectAll = onClickSelectAll,
            onClickInvertSelection = onClickInvertSelection,
        )
        else -> LibraryRegularToolbar(
            title = title,
            hasFilters = hasActiveFilters,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            // TNK -->
            searchEnabled = searchEnabled,
            // TNK <--
            onClickFilter = onClickFilter,
            onClickRefresh = onClickRefresh,
            onClickGlobalUpdate = onClickGlobalUpdate,
            onClickOpenRandomManga = onClickOpenRandomManga,
            // TNK -->
            onClickOpenRandomMangaFromLibrary = onClickOpenRandomMangaFromLibrary,
            incognitoMode = incognitoMode,
            onIncognitoModeChange = onIncognitoModeChange,
            onClickReorder = onClickReorder,
            onClickSavedSearches = onClickSavedSearches,
            onClickSmartCollections = onClickSmartCollections,
            // TNK <--
            // SY -->
            onClickSyncNow = onClickSyncNow,
            onClickSyncExh = onClickSyncExh,
            isSyncEnabled = isSyncEnabled,
            // SY <--
            scrollBehavior = scrollBehavior,
        )
    }
    // TNK -->
}
// TNK <--

@Composable
private fun LibraryRegularToolbar(
    title: LibraryToolbarTitle,
    hasFilters: Boolean,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    // TNK -->
    searchEnabled: Boolean,
    // TNK <--
    onClickFilter: () -> Unit,
    onClickRefresh: () -> Unit,
    onClickGlobalUpdate: () -> Unit,
    onClickOpenRandomManga: () -> Unit,
    // TNK -->
    onClickOpenRandomMangaFromLibrary: () -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    onClickReorder: (() -> Unit)?,
    onClickSavedSearches: () -> Unit,
    onClickSmartCollections: () -> Unit,
    // TNK <--
    // SY -->
    onClickSyncNow: () -> Unit,
    onClickSyncExh: (() -> Unit)?,
    isSyncEnabled: Boolean,
    // SY <--
    scrollBehavior: TopAppBarScrollBehavior?,
) {
    val pillAlpha = if (isSystemInDarkTheme()) 0.12f else 0.08f
    SearchToolbar(
        titleContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                // TNK -->
                modifier = Modifier.clickable(enabled = searchEnabled) { onSearchQueryChange("") },
                // TNK <--
            ) {
                // TNK -->
                AppBarTitle(title.text, modifier = Modifier.weight(1f, false), heavy = true)
                // TNK <--
                if (title.numberOfManga != null) {
                    Pill(
                        text = "${title.numberOfManga}",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = pillAlpha),
                        fontSize = 14.sp,
                    )
                }
            }
        },
        searchQuery = searchQuery,
        onChangeSearchQuery = onSearchQueryChange,
        // TNK -->
        searchEnabled = searchEnabled,
        // TNK <--
        actions = {
            val filterTint = if (hasFilters) MaterialTheme.colorScheme.active else LocalContentColor.current
            AppBarActions(
                listOf(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_filter),
                        icon = MaterialSymbols.Rounded.FilterList,
                        iconTint = filterTint,
                        onClick = onClickFilter,
                    ),
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.action_update_library),
                        onClick = onClickGlobalUpdate,
                    ),
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.action_update_category),
                        onClick = onClickRefresh,
                    ),
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.action_open_random_manga),
                        onClick = onClickOpenRandomManga,
                    ),
                    // TNK -->
                    AppBar.OverflowAction(
                        title = stringResource(TNKMR.strings.action_open_random_manga_library),
                        onClick = onClickOpenRandomMangaFromLibrary,
                    ),
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.pref_incognito_mode),
                        onClick = { onIncognitoModeChange(!incognitoMode) },
                        checked = incognitoMode,
                    ),
                    AppBar.OverflowAction(
                        title = stringResource(SYMR.strings.saved_searches),
                        onClick = onClickSavedSearches,
                    ),
                    AppBar.OverflowAction(
                        title = stringResource(TNKMR.strings.smart_collection_title),
                        onClick = onClickSmartCollections,
                    ),
                    // TNK <--
                )./* SY --> */toMutableList().apply {
                    /* SY <-- */
                    // TNK -->
                    if (onClickReorder != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(TNKMR.strings.action_reorder),
                                onClick = onClickReorder,
                            ),
                        )
                    }
                    // TNK <--
                    // SY -->
                    if (onClickSyncExh != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(SYMR.strings.sync_favorites),
                                onClick = onClickSyncExh,
                            ),
                        )
                    }
                    if (isSyncEnabled) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(SYMR.strings.sync_library),
                                onClick = onClickSyncNow,
                            ),
                        )
                    }
                    // SY <--
                    /* SY --> */
                }.toList() /* SY <-- */,
            )
        },
        scrollBehavior = scrollBehavior,
    )
}

@Composable
private fun LibrarySelectionToolbar(
    selectedCount: Int,
    onClickUnselectAll: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
) {
    AppBar(
        titleContent = {
            /* TNK --> */ SelectionCount(selectedCount) /* TNK <-- */
        },
        actions = {
            AppBarActions(
                listOf(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_all),
                        icon = MaterialSymbols.Rounded.SelectAll,
                        onClick = onClickSelectAll,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_inverse),
                        icon = MaterialSymbols.Rounded.FlipToBack,
                        onClick = onClickInvertSelection,
                    ),
                ),
            )
        },
        isActionMode = true,
        onCancelActionMode = onClickUnselectAll,
    )
}

@Immutable
data class LibraryToolbarTitle(
    val text: String,
    val numberOfManga: Int? = null,
)
