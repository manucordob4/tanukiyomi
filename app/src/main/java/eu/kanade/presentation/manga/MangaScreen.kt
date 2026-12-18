package eu.kanade.presentation.manga

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastMap
import eu.kanade.domain.manga.model.PagePreview
import eu.kanade.presentation.components.isPullToRefreshEnabled
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.presentation.manga.components.ChapterHeader
import eu.kanade.presentation.manga.components.ChapterListJumpButtons
import eu.kanade.presentation.manga.components.ExpandableMangaDescription
import eu.kanade.presentation.manga.components.FinishedShareCardDialog
import eu.kanade.presentation.manga.components.JumpToChapterDialog
import eu.kanade.presentation.manga.components.MangaActionPills
import eu.kanade.presentation.manga.components.MangaBottomActionMenu
import eu.kanade.presentation.manga.components.MangaChapterListItem
import eu.kanade.presentation.manga.components.MangaCoverBackdrop
import eu.kanade.presentation.manga.components.MangaDetailsHeader
import eu.kanade.presentation.manga.components.MangaInfoButtons
import eu.kanade.presentation.manga.components.MangaReadingProgressPanel
import eu.kanade.presentation.manga.components.MangaStatsCard
import eu.kanade.presentation.manga.components.MangaToolbar
import eu.kanade.presentation.manga.components.MissingChapterCountListItem
import eu.kanade.presentation.manga.components.PagePreviewItems
import eu.kanade.presentation.manga.components.PagePreviews
import eu.kanade.presentation.manga.components.SearchMetadataChips
import eu.kanade.presentation.manga.components.VolumeHeaderListItem
import eu.kanade.presentation.manga.components.indexOfChapterNumber
import eu.kanade.presentation.manga.components.rememberCollapsedVolumes
import eu.kanade.presentation.manga.components.scrollToChapter
import eu.kanade.presentation.manga.components.withoutCollapsedVolumes
import eu.kanade.presentation.reader.settings.SeriesReaderProfileDialog
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.online.MetadataSource
import eu.kanade.tachiyomi.source.online.all.EHentai
import eu.kanade.tachiyomi.source.online.all.Hitomi
import eu.kanade.tachiyomi.source.online.all.Lanraragi
import eu.kanade.tachiyomi.source.online.all.MangaDex
import eu.kanade.tachiyomi.source.online.all.NHentai
import eu.kanade.tachiyomi.source.online.all.Pururin
import eu.kanade.tachiyomi.source.online.english.EightMuses
import eu.kanade.tachiyomi.source.online.english.HentaiNexus
import eu.kanade.tachiyomi.source.online.english.NineHentai
import eu.kanade.tachiyomi.ui.manga.ChapterList
import eu.kanade.tachiyomi.ui.manga.MangaViewModel
import eu.kanade.tachiyomi.ui.manga.MergedMangaData
import eu.kanade.tachiyomi.ui.manga.PagePreviewState
import eu.kanade.tachiyomi.ui.reader.isSeriesFinished
import eu.kanade.tachiyomi.ui.readinglist.AddToReadingListDialog
import eu.kanade.tachiyomi.util.system.copyToClipboard
import exh.metadata.MetadataUtil
import exh.source.MERGED_SOURCE_ID
import exh.source.getMainSource
import exh.source.isEhBasedManga
import exh.ui.metadata.adapters.EHentaiDescription
import exh.ui.metadata.adapters.EightMusesDescription
import exh.ui.metadata.adapters.HentaiNexusDescription
import exh.ui.metadata.adapters.HitomiDescription
import exh.ui.metadata.adapters.LanraragiDescription
import exh.ui.metadata.adapters.MangaDexDescription
import exh.ui.metadata.adapters.NHentaiDescription
import exh.ui.metadata.adapters.NineHentaiDescription
import exh.ui.metadata.adapters.PururinDescription
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import mihon.core.navigation.EntryScreenTransition.rememberEntryZoom
import mihon.core.navigation.EntryScreenTransition.zoomFromTap
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.shownScanlator
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.model.StubSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.TwoPanelBox
import tachiyomi.presentation.core.components.VerticalFastScroller
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.shouldExpandFAB
import tachiyomi.source.local.isLocal
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlin.time.toJavaInstant

@Composable
fun MangaScreen(
    state: MangaViewModel.State.Success,
    snackbarHostState: SnackbarHostState,
    nextUpdate: Instant?,
    isTabletUi: Boolean,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,

    // For tags menu
    onTagSearch: (String) -> Unit,

    onFilterButtonClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueReading: () -> Unit,
    // TNK -->
    nextUnreadChapterId: Long?,
    // TNK <--
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditFetchIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onEditNotesClicked: () -> Unit,
    // SY -->
    onMetadataViewerClicked: () -> Unit,
    onEditInfoClicked: () -> Unit,
    onRecommendClicked: () -> Unit,
    onMergedSettingsClicked: () -> Unit,
    onMergeClicked: () -> Unit,
    onMergeWithAnotherClicked: () -> Unit,
    onOpenPagePreview: (PagePreview) -> Unit,
    onMorePreviewsClicked: () -> Unit,
    previewsRowCount: Int,
    // SY <--
    // TNK -->
    relatedMangas: (@Composable () -> Unit)?,
    // TNK <--

    // For bottom action menu
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onMultiDeleteClicked: (List<Chapter>) -> Unit,

    // For chapter swipe
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,

    // Chapter selection
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
) {
    val context = LocalContext.current
    val onCopyTagToClipboard: (tag: String) -> Unit = {
        if (it.isNotEmpty()) {
            context.copyToClipboard(it, it)
        }
    }
    // TNK -->
    val entryZoom = rememberEntryZoom()
    val haptic = LocalHapticFeedback.current
    val onContinueReadingWithHaptic = {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        onContinueReading()
    }
    // TNK <--

    if (!isTabletUi) {
        MangaScreenSmallImpl(
            // TNK -->
            entryZoom = entryZoom,
            // TNK <--
            state = state,
            snackbarHostState = snackbarHostState,
            nextUpdate = nextUpdate,
            chapterSwipeStartAction = chapterSwipeStartAction,
            chapterSwipeEndAction = chapterSwipeEndAction,
            navigateUp = navigateUp,
            onChapterClicked = onChapterClicked,
            onDownloadChapter = onDownloadChapter,
            downloadProgressProvider = downloadProgressProvider,
            onAddToLibraryClicked = onAddToLibraryClicked,
            onWebViewClicked = onWebViewClicked,
            onWebViewLongClicked = onWebViewLongClicked,
            onTrackingClicked = onTrackingClicked,
            onTagSearch = onTagSearch,
            onCopyTagToClipboard = onCopyTagToClipboard,
            onFilterClicked = onFilterButtonClicked,
            onRefresh = onRefresh,
            onContinueReading = /* TNK --> */ onContinueReadingWithHaptic /* TNK <-- */,
            // TNK -->
            nextUnreadChapterId = nextUnreadChapterId,
            // TNK <--
            onSearch = onSearch,
            onCoverClicked = onCoverClicked,
            onShareClicked = onShareClicked,
            onDownloadActionClicked = onDownloadActionClicked,
            onEditCategoryClicked = onEditCategoryClicked,
            onEditIntervalClicked = onEditFetchIntervalClicked,
            onMigrateClicked = onMigrateClicked,
            onEditNotesClicked = onEditNotesClicked,
            // SY -->
            onMetadataViewerClicked = onMetadataViewerClicked,
            onEditInfoClicked = onEditInfoClicked,
            onRecommendClicked = onRecommendClicked,
            onMergedSettingsClicked = onMergedSettingsClicked,
            onMergeClicked = onMergeClicked,
            onMergeWithAnotherClicked = onMergeWithAnotherClicked,
            onOpenPagePreview = onOpenPagePreview,
            onMorePreviewsClicked = onMorePreviewsClicked,
            previewsRowCount = previewsRowCount,
            // SY <--
            // TNK -->
            relatedMangas = relatedMangas,
            // TNK <--
            onMultiBookmarkClicked = onMultiBookmarkClicked,
            onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
            onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
            onMultiDeleteClicked = onMultiDeleteClicked,
            onChapterSwipe = onChapterSwipe,
            onChapterSelected = onChapterSelected,
            onAllChapterSelected = onAllChapterSelected,
            onInvertSelection = onInvertSelection,
        )
    } else {
        MangaScreenLargeImpl(
            // TNK -->
            entryZoom = entryZoom,
            // TNK <--
            state = state,
            snackbarHostState = snackbarHostState,
            chapterSwipeStartAction = chapterSwipeStartAction,
            chapterSwipeEndAction = chapterSwipeEndAction,
            nextUpdate = nextUpdate,
            navigateUp = navigateUp,
            onChapterClicked = onChapterClicked,
            onDownloadChapter = onDownloadChapter,
            downloadProgressProvider = downloadProgressProvider,
            onAddToLibraryClicked = onAddToLibraryClicked,
            onWebViewClicked = onWebViewClicked,
            onWebViewLongClicked = onWebViewLongClicked,
            onTrackingClicked = onTrackingClicked,
            onTagSearch = onTagSearch,
            onCopyTagToClipboard = onCopyTagToClipboard,
            onFilterButtonClicked = onFilterButtonClicked,
            onRefresh = onRefresh,
            onContinueReading = /* TNK --> */ onContinueReadingWithHaptic /* TNK <-- */,
            // TNK -->
            nextUnreadChapterId = nextUnreadChapterId,
            // TNK <--
            onSearch = onSearch,
            onCoverClicked = onCoverClicked,
            onShareClicked = onShareClicked,
            onDownloadActionClicked = onDownloadActionClicked,
            onEditCategoryClicked = onEditCategoryClicked,
            onEditIntervalClicked = onEditFetchIntervalClicked,
            onMigrateClicked = onMigrateClicked,
            onEditNotesClicked = onEditNotesClicked,
            // SY -->
            onMetadataViewerClicked = onMetadataViewerClicked,
            onEditInfoClicked = onEditInfoClicked,
            onRecommendClicked = onRecommendClicked,
            onMergedSettingsClicked = onMergedSettingsClicked,
            onMergeClicked = onMergeClicked,
            onMergeWithAnotherClicked = onMergeWithAnotherClicked,
            onOpenPagePreview = onOpenPagePreview,
            onMorePreviewsClicked = onMorePreviewsClicked,
            previewsRowCount = previewsRowCount,
            // SY <--
            // TNK -->
            relatedMangas = relatedMangas,
            // TNK <--
            onMultiBookmarkClicked = onMultiBookmarkClicked,
            onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
            onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
            onMultiDeleteClicked = onMultiDeleteClicked,
            onChapterSwipe = onChapterSwipe,
            onChapterSelected = onChapterSelected,
            onAllChapterSelected = onAllChapterSelected,
            onInvertSelection = onInvertSelection,
        )
    }
}

@Composable
private fun MangaScreenSmallImpl(
    // TNK -->
    entryZoom: Animatable<Float, AnimationVector1D>,
    // TNK <--
    state: MangaViewModel.State.Success,
    snackbarHostState: SnackbarHostState,
    nextUpdate: Instant?,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,

    onFilterClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueReading: () -> Unit,
    // TNK -->
    nextUnreadChapterId: Long?,
    // TNK <--
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onEditNotesClicked: () -> Unit,
    // SY -->
    onMetadataViewerClicked: () -> Unit,
    onEditInfoClicked: () -> Unit,
    onRecommendClicked: () -> Unit,
    onMergedSettingsClicked: () -> Unit,
    onMergeClicked: () -> Unit,
    onMergeWithAnotherClicked: () -> Unit,
    onOpenPagePreview: (PagePreview) -> Unit,
    onMorePreviewsClicked: () -> Unit,
    previewsRowCount: Int,
    // SY <--
    // TNK -->
    relatedMangas: (@Composable () -> Unit)?,
    // TNK <--

    // For bottom action menu
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onMultiDeleteClicked: (List<Chapter>) -> Unit,

    // For chapter swipe
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,

    // Chapter selection
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
) {
    val chapterListState = rememberLazyListState()
    // TNK -->
    var showJumpToChapter by rememberSaveable { mutableStateOf(false) }
    var fabStackHeight by remember { mutableIntStateOf(0) }
    var collapsedVolumes by rememberCollapsedVolumes(state.manga.id)
    var showAddToReadingList by rememberSaveable { mutableStateOf(false) }
    var showReaderProfile by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var showFinishedCard by rememberSaveable { mutableStateOf(false) }
    val readingTotals = state.readingTotals
    val finished = remember(state.manga.status, state.chapters) {
        isSeriesFinished(state.manga.status, state.chapters.map { it.chapter })
    }
    // TNK <--

    val (chapters, listItem, isAnySelected) = remember(state) {
        Triple(
            first = state.processedChapters,
            second = state.chapterListItems,
            third = state.isAnySelected,
        )
    }
    // TNK -->
    val visibleListItems = remember(listItem, collapsedVolumes) { listItem.withoutCollapsedVolumes(collapsedVolumes) }
    // TNK <--
    // SY -->
    val metadataDescription = metadataDescription(state.source)
    var maxWidth by remember {
        mutableStateOf(Dp.Hairline)
    }
    // SY <--

    // TNK -->
    val context = LocalContext.current
    val readButtonAtStartPref = remember { context.appGraph.uiPreferences.readButtonAtStart }
    val readButtonAtStart by readButtonAtStartPref.collectAsState()
    val expandDescription = remember { context.appGraph.uiPreferences.expandMangaDescription.get() }
    val nextUnreadChapter = remember(state.chapters, nextUnreadChapterId) {
        state.chapters.firstOrNull { it.chapter.id == nextUnreadChapterId }?.chapter
    }
    val readCount = remember(state.chapters) { state.chapters.count { it.chapter.read } }
    // TNK <--

    BackHandler(enabled = isAnySelected) {
        onAllChapterSelected(false)
    }

    // TNK -->
    Box(modifier = Modifier.fillMaxSize().zoomFromTap(entryZoom).background(MaterialTheme.colorScheme.background)) {
        MangaCoverBackdrop(manga = state.manga, modifier = Modifier.matchParentSize())
        // TNK <--
        Scaffold(
            // TNK -->
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            // TNK <--
            topBar = {
                val isFirstItemVisible by remember {
                    derivedStateOf { chapterListState.firstVisibleItemIndex == 0 }
                }
                val isFirstItemScrolled by remember {
                    derivedStateOf { chapterListState.firstVisibleItemScrollOffset > 0 }
                }
                val titleAlpha by animateFloatAsState(
                    if (!isFirstItemVisible) 1f else 0f,
                    label = "Top Bar Title",
                )
                val backgroundAlpha by animateFloatAsState(
                    if (!isFirstItemVisible || isFirstItemScrolled) 1f else 0f,
                    label = "Top Bar Background",
                )
                MangaToolbar(
                    title = state.manga.title,
                    hasFilters = state.filterActive,
                    navigateUp = navigateUp,
                    onClickFilter = onFilterClicked,
                    onClickShare = onShareClicked,
                    onClickDownload = onDownloadActionClicked,
                    onClickEditCategory = onEditCategoryClicked,
                    onClickRefresh = onRefresh,
                    onClickMigrate = onMigrateClicked,
                    onClickEditNotes = onEditNotesClicked,
                    // SY -->
                    onClickEditInfo = onEditInfoClicked.takeIf { state.manga.favorite },
                    onClickRecommend = onRecommendClicked.takeIf { state.showRecommendationsInOverflow },
                    onClickMergedSettings = onMergedSettingsClicked.takeIf { state.manga.source == MERGED_SOURCE_ID },
                    onClickMerge = onMergeClicked.takeIf { state.showMergeInOverflow },
                    // SY <--
                    // TNK -->
                    onClickJumpToChapter = {
                        // Chapters of collapsed volumes aren't in the list to jump to
                        collapsedVolumes = emptySet()
                        showJumpToChapter = true
                    },
                    // Sync and the cleanup of entries outside the library only keep library entries
                    onClickAddToReadingList = { showAddToReadingList = true }.takeIf { state.manga.favorite },
                    onClickReaderProfile = { showReaderProfile = true },
                    onClickShareFinishedCard = { showFinishedCard = true }.takeIf { finished && readingTotals != null },
                    // TNK <--
                    actionModeCounter = state.selectedChapters.size,
                    onCancelActionMode = { onAllChapterSelected(false) },
                    onSelectAll = { onAllChapterSelected(true) },
                    onInvertSelection = { onInvertSelection() },
                    // TNK -->
                    onClickTitle = { scope.launch { chapterListState.animateScrollToItem(0) } },
                    // TNK <--
                    titleAlphaProvider = { titleAlpha },
                    backgroundAlphaProvider = { backgroundAlpha },
                )
            },
            bottomBar = {
                SharedMangaBottomActionMenu(
                    selected = state.selectedChapters,
                    onMultiBookmarkClicked = onMultiBookmarkClicked,
                    onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                    onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
                    onDownloadChapter = onDownloadChapter,
                    // TNK -->
                    isStubSource = state.source is StubSource,
                    // TNK <--
                    onMultiDeleteClicked = onMultiDeleteClicked,
                    fillFraction = 1f,
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                val isFABVisible = state.hasUnreadChapters && !isAnySelected
                // TNK -->
                Column(
                    horizontalAlignment = if (readButtonAtStart) Alignment.Start else Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.onSizeChanged { fabStackHeight = it.height },
                ) {
                    if (!isAnySelected) {
                        ChapterListJumpButtons(
                            listState = chapterListState,
                            visibleListItems = visibleListItems,
                            nextUnreadChapterId = nextUnreadChapterId,
                        )
                    }
                    // TNK <--
                    SmallExtendedFloatingActionButton(
                        text = {
                            Text(
                                text = stringResource(
                                    if (state.hasReadChapters) MR.strings.action_resume else MR.strings.action_start,
                                ),
                            )
                        },
                        icon = { Icon(imageVector = MaterialSymbols.RoundedFilled.PlayArrow, contentDescription = null) },
                        onClick = onContinueReading,
                        expanded = chapterListState.shouldExpandFAB(),
                        modifier = Modifier.animateFloatingActionButton(
                            visible = isFABVisible,
                            alignment = /* TNK --> */ if (readButtonAtStart) Alignment.BottomStart else /* TNK <-- */ Alignment.BottomEnd,
                        )
                            // TNK -->
                            .draggableToSide { readButtonAtStartPref.set(it) },
                        // TNK <--
                    )
                    // TNK -->
                }
                // TNK <--
            },
            // TNK -->
            floatingActionButtonPosition = if (readButtonAtStart) FabPosition.Start else FabPosition.End,
            // TNK <--
        ) { contentPadding ->
            val topPadding = contentPadding.calculateTopPadding()
            // TNK -->
            if (showAddToReadingList) {
                AddToReadingListDialog(
                    mangaIds = listOf(state.manga.id),
                    onDismissRequest = { showAddToReadingList = false },
                )
            }
            if (showReaderProfile) {
                SeriesReaderProfileDialog(
                    source = state.manga.source,
                    url = state.manga.url,
                    onDismissRequest = { showReaderProfile = false },
                )
            }
            if (showFinishedCard && readingTotals != null) {
                FinishedShareCardDialog(
                    manga = state.manga,
                    chapterCount = state.chapters.size,
                    totals = readingTotals,
                    onDismissRequest = { showFinishedCard = false },
                )
            }
            if (showJumpToChapter) {
                val topPaddingPx = with(LocalDensity.current) { topPadding.roundToPx() }
                JumpToChapterDialog(
                    onDismissRequest = { showJumpToChapter = false },
                    indexOf = /* TNK --> */ visibleListItems /* TNK <-- */::indexOfChapterNumber,
                    onJump = { index ->
                        // The list draws under the top bar, so leave the chapter below it
                        scope.launch { chapterListState.scrollToChapter(/* TNK --> */ visibleListItems /* TNK <-- */, index, -topPaddingPx) }
                    },
                )
            }
            // TNK <--

            PullRefresh(
                refreshing = state.isRefreshingData,
                onRefresh = onRefresh,
                enabled = !isAnySelected /* TNK --> */ && isPullToRefreshEnabled() /* TNK <-- */,
                indicatorPadding = PaddingValues(top = topPadding),
            ) {
                val layoutDirection = LocalLayoutDirection.current
                VerticalFastScroller(
                    listState = chapterListState,
                    topContentPadding = topPadding,
                    endContentPadding = contentPadding.calculateEndPadding(layoutDirection),
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxHeight(),
                        state = chapterListState,
                        contentPadding = PaddingValues(
                            start = contentPadding.calculateStartPadding(layoutDirection),
                            end = contentPadding.calculateEndPadding(layoutDirection),
                            bottom = contentPadding.calculateBottomPadding() /* TNK --> */ +
                                fabStackSpace(if (isAnySelected) 0 else fabStackHeight) /* TNK <-- */,
                        ),
                    ) {
                        item(
                            key = MangaScreenItem.INFO_BOX,
                            contentType = MangaScreenItem.INFO_BOX,
                        ) {
                            // TNK -->
                            MangaDetailsHeader(
                                isTabletUi = false,
                                appBarPadding = topPadding,
                                manga = state.manga,
                                source = remember { state.source },
                                sourceName = state.sourceName,
                                isStubSource = remember { state.source is StubSource },
                                onCoverClick = onCoverClicked,
                                doSearch = onSearch,
                            )
                            // TNK <--
                        }

                        item(
                            key = MangaScreenItem.ACTION_ROW,
                            contentType = MangaScreenItem.ACTION_ROW,
                        ) {
                            // TNK -->
                            MangaActionPills(
                                favorite = state.manga.favorite,
                                trackingCount = state.trackingCount,
                                nextUpdate = nextUpdate,
                                isUserIntervalMode = state.manga.fetchInterval < 0,
                                onAddToLibraryClicked = onAddToLibraryClicked,
                                onWebViewClicked = onWebViewClicked,
                                onWebViewLongClicked = onWebViewLongClicked,
                                onTrackingClicked = onTrackingClicked,
                                onEditIntervalClicked = onEditIntervalClicked,
                                onEditCategory = onEditCategoryClicked,
                                onMergeClicked = onMergeClicked.takeUnless { state.showMergeInOverflow },
                                scrollable = true,
                                modifier = Modifier.padding(top = 16.dp),
                            )
                            // TNK <--
                        }

                        // SY -->
                        if (metadataDescription != null) {
                            item(
                                key = MangaScreenItem.METADATA_INFO,
                                contentType = MangaScreenItem.METADATA_INFO,
                            ) {
                                metadataDescription(
                                    state,
                                    onMetadataViewerClicked,
                                ) {
                                    onSearch(it, false)
                                }
                            }
                        }
                        // SY <--

                        // TNK -->
                        item(
                            key = MangaScreenItem.CONTINUE_READING,
                            contentType = MangaScreenItem.CONTINUE_READING,
                        ) {
                            MangaReadingProgressPanel(
                                readCount = readCount,
                                chapterCount = state.chapters.size,
                                lastReadAt = state.lastReadAt,
                                nextChapter = nextUnreadChapter,
                                onContinueReading = onContinueReading,
                                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
                            )
                        }
                        item(
                            key = MangaScreenItem.STATS,
                            contentType = MangaScreenItem.STATS,
                        ) {
                            MangaStatsCard(
                                communityStats = state.communityStats,
                                readingTotals = state.readingTotals,
                                modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp),
                            )
                        }
                        // TNK <--

                        item(
                            key = MangaScreenItem.DESCRIPTION_WITH_TAG,
                            contentType = MangaScreenItem.DESCRIPTION_WITH_TAG,
                        ) {
                            ExpandableMangaDescription(
                                defaultExpandState = state.isFromSource /* TNK --> */ || expandDescription /* TNK <-- */,
                                description = state.manga.description,
                                tagsProvider = { state.manga.genre },
                                notes = state.manga.notes,
                                onTagSearch = onTagSearch,
                                onCopyTagToClipboard = onCopyTagToClipboard,
                                onEditNotes = onEditNotesClicked,
                                // SY -->
                                doSearch = onSearch,
                                searchMetadataChips = remember(state.meta, state.source.id, state.manga.genre) {
                                    SearchMetadataChips(state.meta, state.source.id, state.manga.genre)
                                },
                                hideEmptyDescription = metadataDescription != null,
                                // SY <--
                            )
                        }

                        // TNK -->
                        if (relatedMangas != null) {
                            item(
                                key = MangaScreenItem.RELATED_MANGAS,
                                contentType = MangaScreenItem.RELATED_MANGAS,
                            ) {
                                relatedMangas()
                            }
                        }
                        // TNK <--

                        // SY -->
                        if (!state.showRecommendationsInOverflow || state.showMergeWithAnother) {
                            item(
                                key = MangaScreenItem.INFO_BUTTONS,
                                contentType = MangaScreenItem.INFO_BUTTONS,
                            ) {
                                MangaInfoButtons(
                                    showRecommendsButton = !state.showRecommendationsInOverflow,
                                    showMergeWithAnotherButton = state.showMergeWithAnother,
                                    onRecommendClicked = onRecommendClicked,
                                    onMergeWithAnotherClicked = onMergeWithAnotherClicked,
                                )
                            }
                        }

                        if (state.pagePreviewsState !is PagePreviewState.Unused && previewsRowCount > 0) {
                            PagePreviewItems(
                                pagePreviewState = state.pagePreviewsState,
                                onOpenPage = onOpenPagePreview,
                                onMorePreviewsClicked = onMorePreviewsClicked,
                                maxWidth = maxWidth,
                                setMaxWidth = { maxWidth = it },
                                rowCount = previewsRowCount,
                            )
                        }
                        // SY <--

                        item(
                            key = MangaScreenItem.CHAPTER_HEADER,
                            contentType = MangaScreenItem.CHAPTER_HEADER,
                        ) {
                            ChapterHeader(
                                enabled = !isAnySelected,
                                chapterCount = chapters.size,
                                missingChapterCount = state.missingChapterCount,
                                onClick = onFilterClicked,
                            )
                        }

                        sharedChapterItems(
                            manga = state.manga,
                            // SY -->
                            mergedData = state.mergedData,
                            // SY <--
                            chapters = /* TNK --> */ visibleListItems /* TNK <-- */,
                            isAnyChapterSelected = state.selectedChapters.isNotEmpty(),
                            chapterSwipeStartAction = chapterSwipeStartAction,
                            chapterSwipeEndAction = chapterSwipeEndAction,
                            // SY -->
                            alwaysShowReadingProgress = state.alwaysShowReadingProgress,
                            // SY <--
                            onChapterClicked = onChapterClicked,
                            onDownloadChapter = onDownloadChapter,
                            downloadProgressProvider = downloadProgressProvider,
                            // TNK -->
                            isStubSource = state.source is StubSource,
                            collapsedVolumes = collapsedVolumes,
                            onVolumeClicked = { collapsedVolumes = if (it in collapsedVolumes) collapsedVolumes - it else collapsedVolumes + it },
                            onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                            currentChapterId = nextUnreadChapterId,
                            // TNK <--
                            onChapterSelected = onChapterSelected,
                            onChapterSwipe = onChapterSwipe,
                        )
                    }
                }
            }
        }
        // TNK -->
    }
    // TNK <--
}

@Composable
fun MangaScreenLargeImpl(
    // TNK -->
    entryZoom: Animatable<Float, AnimationVector1D>,
    // TNK <--
    state: MangaViewModel.State.Success,
    snackbarHostState: SnackbarHostState,
    nextUpdate: Instant?,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    navigateUp: () -> Unit,
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    downloadProgressProvider: (chapterId: Long) -> Int,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: () -> Unit,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,

    onFilterButtonClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueReading: () -> Unit,
    // TNK -->
    nextUnreadChapterId: Long?,
    // TNK <--
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    onEditNotesClicked: () -> Unit,
    // SY -->
    onMetadataViewerClicked: () -> Unit,
    onEditInfoClicked: () -> Unit,
    onRecommendClicked: () -> Unit,
    onMergedSettingsClicked: () -> Unit,
    onMergeClicked: () -> Unit,
    onMergeWithAnotherClicked: () -> Unit,
    onOpenPagePreview: (PagePreview) -> Unit,
    onMorePreviewsClicked: () -> Unit,
    previewsRowCount: Int,
    // SY <--
    // TNK -->
    relatedMangas: (@Composable () -> Unit)?,
    // TNK <--

    // For bottom action menu
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onMultiDeleteClicked: (List<Chapter>) -> Unit,

    // For swipe actions
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,

    // Chapter selection
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit,
    onAllChapterSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current

    val (chapters, listItem, isAnySelected) = remember(state) {
        Triple(
            first = state.processedChapters,
            second = state.chapterListItems,
            third = state.isAnySelected,
        )
    }

    // SY -->
    val metadataDescription = metadataDescription(state.source)
    // SY <--

    val insetPadding = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues()
    var topBarHeight by remember { mutableIntStateOf(0) }

    val chapterListState = rememberLazyListState()
    // TNK -->
    var showJumpToChapter by rememberSaveable { mutableStateOf(false) }
    var fabStackHeight by remember { mutableIntStateOf(0) }
    var isReadPanelOnScreen by remember { mutableStateOf(true) }
    var collapsedVolumes by rememberCollapsedVolumes(state.manga.id)
    val visibleListItems = remember(listItem, collapsedVolumes) { listItem.withoutCollapsedVolumes(collapsedVolumes) }
    var showAddToReadingList by rememberSaveable { mutableStateOf(false) }
    var showReaderProfile by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var showFinishedCard by rememberSaveable { mutableStateOf(false) }
    val readingTotals = state.readingTotals
    val finished = remember(state.manga.status, state.chapters) {
        isSeriesFinished(state.manga.status, state.chapters.map { it.chapter })
    }
    // TNK <--

    // TNK -->
    val context = LocalContext.current
    val readButtonAtStartPref = remember { context.appGraph.uiPreferences.readButtonAtStart }
    val readButtonAtStart by readButtonAtStartPref.collectAsState()
    val expandDescription = remember { context.appGraph.uiPreferences.expandMangaDescription.get() }
    val nextUnreadChapter = remember(state.chapters, nextUnreadChapterId) {
        state.chapters.firstOrNull { it.chapter.id == nextUnreadChapterId }?.chapter
    }
    val readCount = remember(state.chapters) { state.chapters.count { it.chapter.read } }
    // TNK <--

    BackHandler(enabled = isAnySelected) {
        onAllChapterSelected(false)
    }

    // TNK -->
    Box(modifier = Modifier.fillMaxSize().zoomFromTap(entryZoom).background(MaterialTheme.colorScheme.background)) {
        MangaCoverBackdrop(manga = state.manga, modifier = Modifier.matchParentSize())
        // TNK <--
        Scaffold(
            // TNK -->
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            // TNK <--
            topBar = {
                MangaToolbar(
                    modifier = Modifier.onSizeChanged { topBarHeight = it.height },
                    title = state.manga.title,
                    hasFilters = state.filterActive,
                    navigateUp = navigateUp,
                    onClickFilter = onFilterButtonClicked,
                    onClickShare = onShareClicked,
                    onClickDownload = onDownloadActionClicked,
                    onClickEditCategory = onEditCategoryClicked,
                    onClickRefresh = onRefresh,
                    onClickMigrate = onMigrateClicked,
                    onClickEditNotes = onEditNotesClicked,
                    // SY -->
                    onClickEditInfo = onEditInfoClicked.takeIf { state.manga.favorite },
                    onClickRecommend = onRecommendClicked.takeIf { state.showRecommendationsInOverflow },
                    onClickMergedSettings = onMergedSettingsClicked.takeIf { state.manga.source == MERGED_SOURCE_ID },
                    onClickMerge = onMergeClicked.takeIf { state.showMergeInOverflow },
                    // SY <--
                    // TNK -->
                    onClickJumpToChapter = {
                        // Chapters of collapsed volumes aren't in the list to jump to
                        collapsedVolumes = emptySet()
                        showJumpToChapter = true
                    },
                    // Sync and the cleanup of entries outside the library only keep library entries
                    onClickAddToReadingList = { showAddToReadingList = true }.takeIf { state.manga.favorite },
                    onClickReaderProfile = { showReaderProfile = true },
                    onClickShareFinishedCard = { showFinishedCard = true }.takeIf { finished && readingTotals != null },
                    // TNK <--
                    onCancelActionMode = { onAllChapterSelected(false) },
                    actionModeCounter = state.selectedChapters.size,
                    onSelectAll = { onAllChapterSelected(true) },
                    onInvertSelection = { onInvertSelection() },
                    // TNK -->
                    onClickTitle = { scope.launch { chapterListState.animateScrollToItem(0) } },
                    // TNK <--
                    titleAlphaProvider = { 1f },
                    backgroundAlphaProvider = { 1f },
                )
            },
            bottomBar = {
                // Aligned by its own modifier: a wrapper would always be laid out, and the scaffold then drops the
                // navigation bar inset under the FAB
                SharedMangaBottomActionMenu(
                    selected = state.selectedChapters,
                    onMultiBookmarkClicked = onMultiBookmarkClicked,
                    onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                    onMarkPreviousAsReadClicked = onMarkPreviousAsReadClicked,
                    onDownloadChapter = onDownloadChapter,
                    // TNK -->
                    isStubSource = state.source is StubSource,
                    // TNK <--
                    onMultiDeleteClicked = onMultiDeleteClicked,
                    fillFraction = 0.5f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentWidth(Alignment.End),
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                val isFABVisible = state.hasUnreadChapters && !isAnySelected
                // TNK -->
                Column(
                    horizontalAlignment = if (readButtonAtStart) Alignment.Start else Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.onSizeChanged { fabStackHeight = it.height },
                ) {
                    if (!isAnySelected) {
                        ChapterListJumpButtons(
                            listState = chapterListState,
                            visibleListItems = visibleListItems,
                            nextUnreadChapterId = nextUnreadChapterId,
                        )
                    }
                    // TNK <--
                    SmallExtendedFloatingActionButton(
                        text = {
                            Text(
                                text = stringResource(
                                    if (state.hasReadChapters) MR.strings.action_resume else MR.strings.action_start,
                                ),
                            )
                        },
                        icon = { Icon(imageVector = MaterialSymbols.RoundedFilled.PlayArrow, contentDescription = null) },
                        onClick = onContinueReading,
                        expanded = chapterListState.shouldExpandFAB(),
                        modifier = Modifier.animateFloatingActionButton(
                            // The progress panel's button does this while it is on screen in the side pane
                            visible = isFABVisible /* TNK --> */ && !isReadPanelOnScreen /* TNK <-- */,
                            alignment = /* TNK --> */ if (readButtonAtStart) Alignment.BottomStart else /* TNK <-- */ Alignment.BottomEnd,
                        )
                            // TNK -->
                            .draggableToSide { readButtonAtStartPref.set(it) },
                        // TNK <--
                    )
                    // TNK -->
                }
                // TNK <--
            },
            // TNK -->
            floatingActionButtonPosition = if (readButtonAtStart) FabPosition.Start else FabPosition.End,
            // TNK <--
        ) { contentPadding ->
            // TNK -->
            if (showAddToReadingList) {
                AddToReadingListDialog(
                    mangaIds = listOf(state.manga.id),
                    onDismissRequest = { showAddToReadingList = false },
                )
            }
            if (showReaderProfile) {
                SeriesReaderProfileDialog(
                    source = state.manga.source,
                    url = state.manga.url,
                    onDismissRequest = { showReaderProfile = false },
                )
            }
            if (showFinishedCard && readingTotals != null) {
                FinishedShareCardDialog(
                    manga = state.manga,
                    chapterCount = state.chapters.size,
                    totals = readingTotals,
                    onDismissRequest = { showFinishedCard = false },
                )
            }
            if (showJumpToChapter) {
                JumpToChapterDialog(
                    onDismissRequest = { showJumpToChapter = false },
                    indexOf = /* TNK --> */ visibleListItems /* TNK <-- */::indexOfChapterNumber,
                    onJump = { index -> scope.launch { chapterListState.scrollToChapter(/* TNK --> */ visibleListItems /* TNK <-- */, index) } },
                )
            }
            // TNK <--
            PullRefresh(
                refreshing = state.isRefreshingData,
                onRefresh = onRefresh,
                enabled = !isAnySelected /* TNK --> */ && isPullToRefreshEnabled() /* TNK <-- */,
                indicatorPadding = PaddingValues(
                    start = insetPadding.calculateStartPadding(layoutDirection),
                    top = with(density) { topBarHeight.toDp() },
                    end = insetPadding.calculateEndPadding(layoutDirection),
                ),
            ) {
                TwoPanelBox(
                    modifier = Modifier.padding(
                        start = contentPadding.calculateStartPadding(layoutDirection),
                        end = contentPadding.calculateEndPadding(layoutDirection),
                    ),
                    startContent = {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = contentPadding.calculateBottomPadding()),
                        ) {
                            // TNK -->
                            MangaDetailsHeader(
                                isTabletUi = true,
                                appBarPadding = contentPadding.calculateTopPadding(),
                                manga = state.manga,
                                source = remember { state.source },
                                sourceName = state.sourceName,
                                isStubSource = remember { state.source is StubSource },
                                onCoverClick = onCoverClicked,
                                doSearch = onSearch,
                            )
                            MangaActionPills(
                                favorite = state.manga.favorite,
                                trackingCount = state.trackingCount,
                                nextUpdate = nextUpdate,
                                isUserIntervalMode = state.manga.fetchInterval < 0,
                                onAddToLibraryClicked = onAddToLibraryClicked,
                                onWebViewClicked = onWebViewClicked,
                                onWebViewLongClicked = onWebViewLongClicked,
                                onTrackingClicked = onTrackingClicked,
                                onEditIntervalClicked = onEditIntervalClicked,
                                onEditCategory = onEditCategoryClicked,
                                onMergeClicked = onMergeClicked.takeUnless { state.showMergeInOverflow },
                                scrollable = false,
                                // Under the header rather than beside the cover, so the pills get the pane's width
                                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
                            )
                            // TNK <--
                            // SY -->
                            metadataDescription?.invoke(
                                state,
                                onMetadataViewerClicked,
                            ) {
                                onSearch(it, false)
                            }
                            // SY <--
                            // TNK -->
                            MangaReadingProgressPanel(
                                readCount = readCount,
                                chapterCount = state.chapters.size,
                                lastReadAt = state.lastReadAt,
                                nextChapter = nextUnreadChapter,
                                onContinueReading = onContinueReading,
                                modifier = Modifier
                                    .padding(start = 16.dp, top = 16.dp, end = 16.dp)
                                    .onGloballyPositioned {
                                        isReadPanelOnScreen = it.boundsInWindow().height >= it.size.height / 2
                                    },
                            )
                            MangaStatsCard(
                                communityStats = state.communityStats,
                                readingTotals = state.readingTotals,
                                modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp),
                            )
                            // TNK <--
                            ExpandableMangaDescription(
                                defaultExpandState = /* TNK --> */ state.isFromSource || expandDescription /* TNK <-- */,
                                description = state.manga.description,
                                tagsProvider = { state.manga.genre },
                                notes = state.manga.notes,
                                onTagSearch = onTagSearch,
                                onCopyTagToClipboard = onCopyTagToClipboard,
                                onEditNotes = onEditNotesClicked,
                                // SY -->
                                doSearch = onSearch,
                                searchMetadataChips = remember(state.meta, state.source.id, state.manga.genre) {
                                    SearchMetadataChips(state.meta, state.source.id, state.manga.genre)
                                },
                                hideEmptyDescription = metadataDescription != null,
                                // SY <--
                            )
                            // TNK -->
                            relatedMangas?.invoke()
                            // TNK <--
                            // SY -->
                            if (!state.showRecommendationsInOverflow || state.showMergeWithAnother) {
                                MangaInfoButtons(
                                    showRecommendsButton = !state.showRecommendationsInOverflow,
                                    showMergeWithAnotherButton = state.showMergeWithAnother,
                                    onRecommendClicked = onRecommendClicked,
                                    onMergeWithAnotherClicked = onMergeWithAnotherClicked,
                                )
                            }
                            if (state.pagePreviewsState !is PagePreviewState.Unused && previewsRowCount > 0) {
                                PagePreviews(
                                    pagePreviewState = state.pagePreviewsState,
                                    onOpenPage = onOpenPagePreview,
                                    onMorePreviewsClicked = onMorePreviewsClicked,
                                    rowCount = previewsRowCount,
                                )
                            }
                            // SY <--
                        }
                    },
                    endContent = {
                        VerticalFastScroller(
                            listState = chapterListState,
                            topContentPadding = contentPadding.calculateTopPadding(),
                        ) {
                            LazyColumn(
                                modifier = Modifier.fillMaxHeight(),
                                state = chapterListState,
                                contentPadding = PaddingValues(
                                    top = contentPadding.calculateTopPadding(),
                                    bottom = contentPadding.calculateBottomPadding() /* TNK --> */ +
                                        fabStackSpace(if (isAnySelected) 0 else fabStackHeight) /* TNK <-- */,
                                ),
                            ) {
                                item(
                                    key = MangaScreenItem.CHAPTER_HEADER,
                                    contentType = MangaScreenItem.CHAPTER_HEADER,
                                ) {
                                    ChapterHeader(
                                        enabled = !isAnySelected,
                                        chapterCount = chapters.size,
                                        missingChapterCount = state.missingChapterCount,
                                        onClick = onFilterButtonClicked,
                                    )
                                }

                                sharedChapterItems(
                                    manga = state.manga,
                                    // SY -->
                                    mergedData = state.mergedData,
                                    // SY <--
                                    chapters = /* TNK --> */ visibleListItems /* TNK <-- */,
                                    isAnyChapterSelected = state.selectedChapters.isNotEmpty(),
                                    chapterSwipeStartAction = chapterSwipeStartAction,
                                    chapterSwipeEndAction = chapterSwipeEndAction,
                                    // SY -->
                                    alwaysShowReadingProgress = state.alwaysShowReadingProgress,
                                    // SY <--
                                    onChapterClicked = onChapterClicked,
                                    onDownloadChapter = onDownloadChapter,
                                    downloadProgressProvider = downloadProgressProvider,
                                    // TNK -->
                                    isStubSource = state.source is StubSource,
                                    collapsedVolumes = collapsedVolumes,
                                    onVolumeClicked = { collapsedVolumes = if (it in collapsedVolumes) collapsedVolumes - it else collapsedVolumes + it },
                                    onMultiMarkAsReadClicked = onMultiMarkAsReadClicked,
                                    currentChapterId = nextUnreadChapterId,
                                    // TNK <--
                                    onChapterSelected = onChapterSelected,
                                    onChapterSwipe = onChapterSwipe,
                                )
                            }
                        }
                    },
                )
            }
        }
        // TNK -->
    }
    // TNK <--
}

// TNK -->

/**
 * Room under the last chapter so it can scroll clear of the floating buttons, which would cover its download button.
 */
@Composable
private fun fabStackSpace(fabStackHeightPx: Int): Dp =
    with(LocalDensity.current) { fabStackHeightPx.toDp() } + 16.dp

/**
 * Lets the read button be dragged to the other side of the screen, which [onMoved] gets once it's dropped.
 */
@Composable
private fun Modifier.draggableToSide(onMoved: (atStart: Boolean) -> Unit): Modifier {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var centerX by remember { mutableFloatStateOf(0f) }
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val layoutDirection = LocalLayoutDirection.current
    val currentOnMoved by rememberUpdatedState(onMoved)
    return this
        // Drag amounts and window positions are absolute, so the offset must not mirror in RTL.
        .absoluteOffset { IntOffset(offsetX.roundToInt(), 0) }
        .onGloballyPositioned { centerX = it.positionInWindow().x + it.size.width / 2f }
        .pointerInput(windowWidth, layoutDirection) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    val isOnLeft = centerX < windowWidth / 2f
                    currentOnMoved(if (layoutDirection == LayoutDirection.Rtl) !isOnLeft else isOnLeft)
                    offsetX = 0f
                },
                onDragCancel = { offsetX = 0f },
            ) { change, dragAmount ->
                change.consume()
                offsetX += dragAmount
            }
        }
}
// TNK <--

@Composable
private fun SharedMangaBottomActionMenu(
    selected: List<ChapterList.Item>,
    onMultiBookmarkClicked: (List<Chapter>, bookmarked: Boolean) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    onMarkPreviousAsReadClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    // TNK -->
    isStubSource: Boolean,
    // TNK <--
    onMultiDeleteClicked: (List<Chapter>) -> Unit,
    fillFraction: Float,
    modifier: Modifier = Modifier,
) {
    MangaBottomActionMenu(
        visible = selected.isNotEmpty(),
        modifier = modifier.fillMaxWidth(fillFraction),
        onBookmarkClicked = {
            onMultiBookmarkClicked.invoke(selected.fastMap { it.chapter }, true)
        }.takeIf { selected.fastAny { !it.chapter.bookmark } },
        onRemoveBookmarkClicked = {
            onMultiBookmarkClicked.invoke(selected.fastMap { it.chapter }, false)
        }.takeIf { selected.fastAll { it.chapter.bookmark } },
        onMarkAsReadClicked = {
            onMultiMarkAsReadClicked(selected.fastMap { it.chapter }, true)
        }.takeIf { selected.fastAny { !it.chapter.read } },
        onMarkAsUnreadClicked = {
            onMultiMarkAsReadClicked(selected.fastMap { it.chapter }, false)
        }.takeIf { selected.fastAny { it.chapter.read || it.chapter.lastPageRead > 0 } },
        onMarkPreviousAsReadClicked = {
            onMarkPreviousAsReadClicked(selected[0].chapter)
        }.takeIf { selected.size == 1 },
        onDownloadClicked = {
            onDownloadChapter!!(selected.toList(), ChapterDownloadAction.START)
        }.takeIf {
            onDownloadChapter != null &&
                /* TNK --> */ !isStubSource && /* TNK <-- */
                selected.fastAny { it.downloadState != Download.State.DOWNLOADED }
        },
        onDeleteClicked = {
            onMultiDeleteClicked(selected.fastMap { it.chapter })
        }.takeIf {
            selected.fastAny { it.downloadState == Download.State.DOWNLOADED }
        },
    )
}

private fun LazyListScope.sharedChapterItems(
    manga: Manga,
    // SY -->
    mergedData: MergedMangaData?,
    // SY <--
    chapters: List<ChapterList>,
    isAnyChapterSelected: Boolean,
    chapterSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    chapterSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    // SY -->
    alwaysShowReadingProgress: Boolean,
    // SY <--
    onChapterClicked: (Chapter) -> Unit,
    onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    // TNK -->
    isStubSource: Boolean,
    collapsedVolumes: Set<String>,
    onVolumeClicked: (String) -> Unit,
    onMultiMarkAsReadClicked: (List<Chapter>, markAsRead: Boolean) -> Unit,
    /** The chapter reading resumes at, marked as where the user is once it's partly read. */
    currentChapterId: Long?,
    // TNK <--
    downloadProgressProvider: (chapterId: Long) -> Int,
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit,
    onChapterSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,
) {
    /* TNK --> */ itemsIndexed /* TNK <-- */(
        items = chapters,
        key = { /* TNK --> */ _, /* TNK <-- */ item ->
            when (item) {
                is ChapterList.MissingCount -> "missing-count-${item.id}"
                is ChapterList.Item -> "chapter-${item.id}"
                // TNK -->
                is ChapterList.VolumeHeader -> "volume-${item.key}"
                // TNK <--
            }
        },
        contentType = { /* TNK --> */ _, _ ->
            /* TNK <-- */ MangaScreenItem.CHAPTER
        },
    ) { /* TNK --> */ index, /* TNK <-- */ item ->
        val haptic = LocalHapticFeedback.current

        // TNK -->
        // Chapters between headers and gaps form one group of cards
        val isFirstInGroup = chapters.getOrNull(index - 1) !is ChapterList.Item
        val isLastInGroup = chapters.getOrNull(index + 1) !is ChapterList.Item
        // Chapters move into place as filters, sorting and folded volumes change the list
        Box(
            Modifier
                .animateItem()
                .then(
                    if (item is ChapterList.Item) {
                        Modifier.padding(start = 16.dp, end = 16.dp, bottom = if (isLastInGroup) 0.dp else 3.dp)
                    } else {
                        Modifier
                    },
                ),
        ) {
            // TNK <--
            when (item) {
                is ChapterList.MissingCount -> {
                    MissingChapterCountListItem(count = item.count)
                }
                // TNK -->
                is ChapterList.VolumeHeader -> {
                    val volumeChapters = item.chapters.fastMap { it.chapter }
                    val toDownload = item.chapters.fastFilter { it.downloadState != Download.State.DOWNLOADED }
                    VolumeHeaderListItem(
                        volume = item.volume,
                        chapterCount = item.chapters.size,
                        collapsed = item.key in collapsedVolumes,
                        onClick = { onVolumeClicked(item.key) },
                        onMarkAsReadClicked = { onMultiMarkAsReadClicked(volumeChapters, true) }
                            .takeIf { volumeChapters.fastAny { !it.read } },
                        onMarkAsUnreadClicked = { onMultiMarkAsReadClicked(volumeChapters, false) }
                            .takeIf { volumeChapters.fastAny { it.read } },
                        onDownloadClicked = onDownloadChapter
                            ?.let { { it(toDownload, ChapterDownloadAction.START) } }
                            ?.takeIf { !isStubSource && toDownload.isNotEmpty() },
                    )
                }
                // TNK <--
                is ChapterList.Item -> {
                    MangaChapterListItem(
                        title = if (manga.displayMode == Manga.CHAPTER_DISPLAY_NUMBER) {
                            stringResource(
                                MR.strings.display_mode_chapter,
                                formatChapterNumber(item.chapter.chapterNumber),
                            )
                        } else {
                            item.chapter.name
                        },
                        date = item.chapter.dateUpload
                            // SY -->
                            ?.let {
                                if (manga.isEhBasedManga()) {
                                    MetadataUtil.EX_DATE_FORMAT
                                        .format(ZonedDateTime.ofInstant(it.toJavaInstant(), ZoneId.systemDefault()))
                                } else {
                                    relativeDateText(it)
                                }
                            },
                        // SY <--
                        readProgress = item.chapter.lastPageRead
                            .takeIf {
                                /* SY --> */(!item.chapter.read || alwaysShowReadingProgress)/* SY <-- */ && it > 0L
                            }
                            ?.let {
                                stringResource(
                                    MR.strings.chapter_progress,
                                    it + 1,
                                )
                            },
                        scanlator = item.chapter./* TNK --> */shownScanlator/* TNK <-- */.takeIf {
                            /* SY --> */ item.showScanlator /* SY <-- */
                        },
                        // SY -->
                        sourceName = item.sourceName,
                        // SY <--
                        read = item.chapter.read,
                        bookmark = item.chapter.bookmark,
                        selected = item.selected,
                        downloadIndicatorEnabled =
                        !isAnyChapterSelected && /* SY --> */!(mergedData?.manga?.get(item.chapter.mangaId) ?: manga).isLocal()/* SY <-- */ &&
                            // TNK -->
                            // A stub source can't download, only delete what's already downloaded
                            !(isStubSource && item.downloadState != Download.State.DOWNLOADED),
                        // TNK <--
                        downloadStateProvider = { item.downloadState },
                        downloadProgressProvider = { downloadProgressProvider(item.id) },
                        chapterSwipeStartAction = chapterSwipeStartAction,
                        chapterSwipeEndAction = chapterSwipeEndAction,
                        onLongClick = {
                            onChapterSelected(item, !item.selected, true)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onClick = {
                            onChapterItemClick(
                                chapterItem = item,
                                isAnyChapterSelected = isAnyChapterSelected,
                                onToggleSelection = { onChapterSelected(item, !item.selected, false) },
                                onChapterClicked = onChapterClicked,
                            )
                        },
                        onDownloadClick = if (onDownloadChapter != null) {
                            { onDownloadChapter(listOf(item), it) }
                        } else {
                            null
                        },
                        onChapterSwipe = {
                            onChapterSwipe(item, it)
                        },
                        // TNK -->
                        cardShape = chapterCardShape(isFirstInGroup = isFirstInGroup, isLastInGroup = isLastInGroup),
                        isCurrent = item.id == currentChapterId && !item.chapter.read && item.chapter.lastPageRead > 0,
                        // TNK <--
                    )
                }
            }
            // TNK -->
        }
        // TNK <--
    }
}

// TNK -->
private fun chapterCardShape(isFirstInGroup: Boolean, isLastInGroup: Boolean): Shape {
    val top = if (isFirstInGroup) 20.dp else 6.dp
    val bottom = if (isLastInGroup) 20.dp else 6.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}
// TNK <--

private fun onChapterItemClick(
    chapterItem: ChapterList.Item,
    isAnyChapterSelected: Boolean,
    onToggleSelection: (Boolean) -> Unit,
    onChapterClicked: (Chapter) -> Unit,
) {
    when {
        chapterItem.selected -> onToggleSelection(false)
        isAnyChapterSelected -> onToggleSelection(true)
        else -> onChapterClicked(chapterItem.chapter)
    }
}

// SY -->
typealias MetadataDescriptionComposable = @Composable (
    state: MangaViewModel.State.Success,
    openMetadataViewer: () -> Unit,
    search: (String) -> Unit,
) -> Unit

@Composable
fun metadataDescription(source: Source): MetadataDescriptionComposable? {
    val metadataSource = remember(source.id) { source.getMainSource<MetadataSource<*, *>>() }
    return remember(metadataSource) {
        when (metadataSource) {
            is EHentai -> { state, openMetadataViewer, search ->
                EHentaiDescription(state, openMetadataViewer, search)
            }
            is MangaDex -> { state, openMetadataViewer, _ ->
                MangaDexDescription(state, openMetadataViewer)
            }
            is NHentai -> { state, openMetadataViewer, _ ->
                NHentaiDescription(state, openMetadataViewer)
            }
            is Hitomi -> { state, openMetadataViewer, _ ->
                HitomiDescription(state, openMetadataViewer)
            }
            is EightMuses -> { state, openMetadataViewer, _ ->
                EightMusesDescription(state, openMetadataViewer)
            }
            is Pururin -> { state, openMetadataViewer, _ ->
                PururinDescription(state, openMetadataViewer)
            }
            is Lanraragi -> { state, openMetadataViewer, _ ->
                LanraragiDescription(state, openMetadataViewer)
            }
            is HentaiNexus -> { state, openMetadataViewer, _ ->
                HentaiNexusDescription(state, openMetadataViewer)
            }
            is NineHentai -> { state, openMetadataViewer, _ ->
                NineHentaiDescription(state, openMetadataViewer)
            }
            else -> null
        }
    }
}
// SY <--
