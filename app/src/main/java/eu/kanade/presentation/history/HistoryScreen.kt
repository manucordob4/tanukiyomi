package eu.kanade.presentation.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.history.components.ContinueReadingCarousel
import eu.kanade.presentation.history.components.HistoryItem
import eu.kanade.presentation.more.settings.widget.SegmentHorizontalPadding
import eu.kanade.presentation.more.settings.widget.preferenceSegment
import eu.kanade.presentation.more.settings.widget.segmentsOf
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.util.rememberIs24HourSystem
import eu.kanade.tachiyomi.ui.history.HistoryViewModel
import kotlinx.datetime.LocalDate
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.DeleteSweep
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.FlipToBack
import mihon.icons.materialsymbols.rounded.SelectAll
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.ListGroupHeader
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.theme.active
import tachiyomi.presentation.core.util.ReadableWidth
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.plus

@Composable
fun HistoryScreen(
    state: HistoryViewModel.State,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String?) -> Unit,
    onClickCover: (mangaId: Long) -> Unit,
    onClickResume: (mangaId: Long, chapterId: Long) -> Unit,
    onClickFavorite: (mangaId: Long) -> Unit,
    onDialogChange: (HistoryViewModel.Dialog?) -> Unit,
    // TNK -->
    onToggleSelection: (historyId: Long) -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onClearSelection: () -> Unit,
    continueReading: List<HistoryWithRelations>,
    // TNK <--
) {
    // TNK -->
    BackHandler(enabled = state.selectionMode, onBack = onClearSelection)
    // TNK <--

    Scaffold(
        topBar = /* TNK --> */ topBar@ /* TNK <-- */ { scrollBehavior ->
            // TNK -->
            if (state.selectionMode) {
                HistorySelectionToolbar(
                    selectedCount = state.selected.size,
                    onClickDelete = { onDialogChange(HistoryViewModel.Dialog.DeleteSelected) },
                    onSelectAll = onSelectAll,
                    onInvertSelection = onInvertSelection,
                    onCancelActionMode = onClearSelection,
                    scrollBehavior = scrollBehavior,
                )
                return@topBar
            }
            // TNK <--
            SearchToolbar(
                titleContent = { AppBarTitle(stringResource(MR.strings.history)) },
                searchQuery = state.searchQuery,
                onChangeSearchQuery = onSearchQueryChange,
                actions = {
                    AppBarActions(
                        listOf(
                            // TNK -->
                            AppBar.Action(
                                title = stringResource(MR.strings.action_filter),
                                icon = MaterialSymbols.Rounded.FilterList,
                                iconTint = if (state.hasActiveFilters) {
                                    MaterialTheme.colorScheme.active
                                } else {
                                    LocalContentColor.current
                                },
                                onClick = { onDialogChange(HistoryViewModel.Dialog.FilterSheet) },
                            ),
                            // TNK <--
                            AppBar.Action(
                                title = stringResource(MR.strings.pref_clear_history),
                                icon = MaterialSymbols.Rounded.DeleteSweep,
                                onClick = {
                                    onDialogChange(HistoryViewModel.Dialog.DeleteAll)
                                },
                            ),
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        state.list.let {
            if (it == null) {
                LoadingScreen(Modifier.padding(contentPadding))
            } else if (it.isEmpty()) {
                val msg = if (!state.searchQuery.isNullOrEmpty()) {
                    MR.strings.no_results_found
                    // TNK -->
                } else if (state.hasActiveFilters) {
                    MR.strings.error_no_match
                    // TNK <--
                } else {
                    MR.strings.information_no_recent_manga
                }
                EmptyScreen(
                    stringRes = msg,
                    modifier = Modifier.padding(contentPadding),
                )
            } else {
                HistoryScreenContent(
                    history = it,
                    contentPadding = contentPadding,
                    onClickCover = { history -> onClickCover(history.mangaId) },
                    onClickResume = { history -> onClickResume(history.mangaId, history.chapterId) },
                    onClickDelete = { item -> onDialogChange(HistoryViewModel.Dialog.Delete(item)) },
                    onClickFavorite = { history -> onClickFavorite(history.mangaId) },
                    // TNK -->
                    selected = state.selected,
                    onToggleSelection = { history -> onToggleSelection(history.id) },
                    continueReading = continueReading.takeIf { state.searchQuery == null && !state.selectionMode }.orEmpty(),
                    // TNK <--
                )
            }
        }
    }
}

@Composable
private fun HistoryScreenContent(
    history: List<HistoryUiModel>,
    contentPadding: PaddingValues,
    onClickCover: (HistoryWithRelations) -> Unit,
    onClickResume: (HistoryWithRelations) -> Unit,
    onClickDelete: (HistoryWithRelations) -> Unit,
    onClickFavorite: (HistoryWithRelations) -> Unit,
    // TNK -->
    selected: Set<Long>,
    onToggleSelection: (HistoryWithRelations) -> Unit,
    continueReading: List<HistoryWithRelations>,
    // TNK <--
) {
    val context = LocalContext.current
    val locale = LocalLocale.current
    val is24HourSystem = rememberIs24HourSystem()
    val timeFormat by remember { context.appGraph.uiPreferences.timeFormat }.collectAsState()
    val timeFormatter = remember(timeFormat, locale, is24HourSystem) {
        UiPreferences.timeFormat(timeFormat, locale.platformLocale, is24HourSystem)
    }

    // TNK -->
    // Each day's entries form one rounded card, so every entry needs its place in its day
    val segments = remember(history) { segmentsOf(history) { it is HistoryUiModel.Header } }
    // TNK <--
    // TNK -->
    ReadableWidth { readablePadding ->
        // TNK <--
        FastScrollLazyColumn(
            contentPadding = contentPadding /* TNK --> */ + readablePadding /* TNK <-- */,
        ) {
            // TNK -->
            if (continueReading.isNotEmpty()) {
                item(key = "continue-reading", contentType = "continue-reading") {
                    ContinueReadingCarousel(
                        items = continueReading,
                        onClickResume = onClickResume,
                        onLongClick = onClickCover,
                    )
                }
            }
            // TNK <--
            items(
                items = history,
                key = { it.key },
                contentType = {
                    when (it) {
                        is HistoryUiModel.Header -> "header"
                        is HistoryUiModel.Item -> "item"
                    }
                },
            ) { item ->
                when (item) {
                    is HistoryUiModel.Header -> {
                        ListGroupHeader(
                            modifier = Modifier.animateItem()/* TNK --> */.padding(horizontal = SegmentHorizontalPadding)/* TNK <-- */,
                            text = relativeDateText(item.date),
                        )
                    }
                    is HistoryUiModel.Item -> {
                        val value = item.item
                        // TNK -->
                        val selectionMode = selected.isNotEmpty()
                        // TNK <--
                        // TNK -->
                        val (segmentIndex, segmentCount) = segments[item] ?: (0 to 1)
                        // TNK <--
                        HistoryItem(
                            modifier = Modifier.animateItem()/* TNK --> */.preferenceSegment(segmentIndex, segmentCount)/* TNK <-- */,
                            history = value,
                            timeFormatter = timeFormatter,
                            onClickCover = {
                                /* TNK --> */ if (selectionMode) onToggleSelection(value) else /* TNK <-- */ onClickCover(value)
                            },
                            onClickResume = {
                                /* TNK --> */ if (selectionMode) onToggleSelection(value) else /* TNK <-- */ onClickResume(value)
                            },
                            onClickDelete = { onClickDelete(value) },
                            onClickFavorite = { onClickFavorite(value) },
                            // TNK -->
                            selected = value.id in selected,
                            onLongClick = { onToggleSelection(value) },
                            // TNK <--
                        )
                    }
                }
            }
        }
        // TNK -->
    }
    // TNK <--
}

// TNK -->
@Composable
private fun HistorySelectionToolbar(
    selectedCount: Int,
    onClickDelete: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onCancelActionMode: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    AppBar(
        title = null,
        actionModeCounter = selectedCount,
        onCancelActionMode = onCancelActionMode,
        actionModeActions = {
            AppBarActions(
                listOf(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_delete),
                        icon = MaterialSymbols.Rounded.Delete,
                        onClick = onClickDelete,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_all),
                        icon = MaterialSymbols.Rounded.SelectAll,
                        onClick = onSelectAll,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_inverse),
                        icon = MaterialSymbols.Rounded.FlipToBack,
                        onClick = onInvertSelection,
                    ),
                ),
            )
        },
        scrollBehavior = scrollBehavior,
    )
}
// TNK <--

sealed interface HistoryUiModel {
    val key: String

    data class Header(val date: LocalDate) : HistoryUiModel {
        override val key: String get() = "history-header-$date"
    }

    data class Item(val item: HistoryWithRelations) : HistoryUiModel {
        override val key: String get() = "history-${item.id}"
    }
}

@PreviewLightDark
@Composable
internal fun HistoryScreenPreviews(
    @PreviewParameter(HistoryviewModelStateProvider::class)
    historyState: HistoryViewModel.State,
) {
    TachiyomiPreviewTheme {
        HistoryScreen(
            state = historyState,
            snackbarHostState = SnackbarHostState(),
            onSearchQueryChange = {},
            onClickCover = {},
            onClickResume = { _, _ -> run {} },
            onDialogChange = {},
            onClickFavorite = {},
            // TNK -->
            onToggleSelection = {},
            onSelectAll = {},
            onInvertSelection = {},
            onClearSelection = {},
            continueReading = emptyList(),
            // TNK <--
        )
    }
}
