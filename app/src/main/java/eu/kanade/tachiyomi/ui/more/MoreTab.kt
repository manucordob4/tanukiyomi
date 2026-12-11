package eu.kanade.tachiyomi.ui.more

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.result.ResultEffect
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.core.preference.asState
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.more.MoreScreen
import eu.kanade.presentation.more.settings.screen.SettingsDataScreen
import eu.kanade.presentation.more.settings.screen.openSettings
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.ui.browser.BrowserRoute
import eu.kanade.tachiyomi.ui.home.TopLevelRoute
import eu.kanade.tachiyomi.ui.library.LibraryUpdateErrorsRoute
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.readinglist.ReadingListsRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import mihon.core.navigation.AboutRoute
import mihon.core.navigation.BatchAddRoute
import mihon.core.navigation.CategoryRoute
import mihon.core.navigation.DownloadQueueRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.StatsRoute
import mihon.presentation.core.util.isTabletUi
import tachiyomi.domain.history.interactor.GetReadingWeek
import tachiyomi.domain.history.interactor.ReadingWeek

@Composable
fun MoreTab() {
    val navigator = LocalNavigator.current
    val isTabletUi = isTabletUi()
    val viewModel = metroViewModel<MoreViewModel>()
    val downloadQueueState by viewModel.downloadQueueState.collectAsState()
    // TNK -->
    val einkMode by viewModel.einkMode.collectAsState()
    val readingWeek by viewModel.readingWeek.collectAsState()
    // TNK <--
    MoreScreen(
        downloadQueueStateProvider = { downloadQueueState },
        downloadedOnly = viewModel.downloadedOnly,
        onDownloadedOnlyChange = { viewModel.downloadedOnly = it },
        incognitoMode = viewModel.incognitoMode,
        onIncognitoModeChange = { viewModel.incognitoMode = it },
        // TNK -->
        einkMode = einkMode,
        onEinkModeChange = viewModel::setEinkMode,
        // TNK <--
        // SY -->
        showNavUpdates = viewModel.showNavUpdates,
        // SY <--
        // TNK -->
        showNavToday = viewModel.showNavToday,
        readingWeek = readingWeek,
        showNavLibrary = viewModel.showNavLibrary,
        showNavBrowse = viewModel.showNavBrowse,
        showNavFiles = viewModel.showNavFiles,
        // TNK <--
        onClickDownloadQueue = { navigator.push(DownloadQueueRoute) },
        onClickCategories = { navigator.push(CategoryRoute) },
        onClickStats = { navigator.push(StatsRoute) },
        onClickDataAndStorage = {
            navigator.openSettings(SettingsDataScreen, isTabletUi)
        },
        onClickSettings = { navigator.openSettings(twoPane = isTabletUi) },
        onClickAbout = { navigator.openSettings(AboutRoute, isTabletUi) },
        // SY -->
        onClickBatchAdd = { navigator.push(BatchAddRoute) },
        onClickUpdates = { navigator.push(TopLevelRoute.Updates) },
        onClickHistory = { navigator.push(TopLevelRoute.History) },
        // SY <--
        // TNK -->
        onClickLibraryUpdateErrors = { navigator.push(LibraryUpdateErrorsRoute) },
        onClickReadingLists = { navigator.push(ReadingListsRoute) },
        onClickLibrary = { navigator.push(TopLevelRoute.Library) },
        onClickBrowse = { navigator.push(TopLevelRoute.Browse) },
        onClickFiles = { navigator.push(TopLevelRoute.Files) },
        onClickToday = { navigator.push(TopLevelRoute.Today) },
        onClickBrowser = { navigator.push(BrowserRoute) },
        // TNK <--
    )

    // TNK -->
    // Back from the reader, or on a new day
    LifecycleResumeEffect(Unit) {
        viewModel.refreshReadingWeek()
        onPauseOrDispose {}
    }
    // TNK <--

    ResultEffect<Unit>(resultKey = TopLevelRoute.More.reselectEventKey) {
        navigator.openSettings(twoPane = isTabletUi)
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class MoreViewModel(
    private val downloadManager: DownloadManager,
    preferences: BasePreferences,
    // SY -->
    uiPreferences: UiPreferences,
    // SY <--
    // TNK -->
    private val readerPreferences: ReaderPreferences,
    private val getReadingWeek: GetReadingWeek,
    // TNK <--
) : ViewModel() {

    var downloadedOnly by preferences.downloadedOnly.asState(viewModelScope)
    var incognitoMode by preferences.incognitoMode.asState(viewModelScope)

    // SY -->
    val showNavUpdates by uiPreferences.showNavUpdates.asState(viewModelScope)

    // SY <--
    // TNK -->
    val showNavLibrary by uiPreferences.showNavLibrary.asState(viewModelScope)
    val showNavBrowse by uiPreferences.showNavBrowse.asState(viewModelScope)
    val showNavFiles by uiPreferences.showNavFiles.asState(viewModelScope)
    val showNavToday by uiPreferences.showNavToday.asState(viewModelScope)

    private val _readingWeek = MutableStateFlow<ReadingWeek?>(null)
    val readingWeek: StateFlow<ReadingWeek?> = _readingWeek.asStateFlow()

    fun refreshReadingWeek() {
        viewModelScope.launch {
            _readingWeek.value = getReadingWeek.await()
        }
    }

    /** Whether the reader is set up for an e-ink screen, read from the settings [setEinkMode] changes. */
    val einkMode: StateFlow<Boolean> = combine(
        readerPreferences.grayscale.changes(),
        readerPreferences.readerTheme.changes(),
        readerPreferences.flashOnPageChange.changes(),
        readerPreferences.flashColor.changes(),
        readerPreferences.pageTransitionsPager.changes(),
    ) { grayscale, theme, flash, flashColor, transitions ->
        grayscale &&
            theme == ReaderPreferences.ReaderTheme.WHITE.value &&
            flash &&
            flashColor == ReaderPreferences.FlashColor.WHITE &&
            !transitions
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /**
     * Turns on grayscale, the white theme and a white flash on page change, without page animations; turned off, puts
     * back what it replaced.
     */
    fun setEinkMode(enabled: Boolean) {
        val previous = readerPreferences.einkPreviousSettings
        if (!enabled) {
            // Puts back what e-ink mode replaced, or the defaults if that was never kept
            val saved = previous.get().split(';')
            if (saved.size == 6) {
                readerPreferences.grayscale.set(saved[0].toBoolean())
                readerPreferences.readerTheme.set(saved[1].toInt())
                readerPreferences.flashOnPageChange.set(saved[2].toBoolean())
                readerPreferences.flashColor.set(ReaderPreferences.FlashColor.valueOf(saved[3]))
                readerPreferences.pageTransitionsPager.set(saved[4].toBoolean())
                readerPreferences.pageTransitionsWebtoon.set(saved[5].toBoolean())
            } else {
                listOf(
                    readerPreferences.grayscale,
                    readerPreferences.readerTheme,
                    readerPreferences.flashOnPageChange,
                    readerPreferences.flashColor,
                    readerPreferences.pageTransitionsPager,
                    readerPreferences.pageTransitionsWebtoon,
                ).forEach { it.delete() }
            }
            previous.delete()
            return
        }
        if (!einkMode.value) {
            previous.set(
                listOf(
                    readerPreferences.grayscale.get(),
                    readerPreferences.readerTheme.get(),
                    readerPreferences.flashOnPageChange.get(),
                    readerPreferences.flashColor.get().name,
                    readerPreferences.pageTransitionsPager.get(),
                    readerPreferences.pageTransitionsWebtoon.get(),
                ).joinToString(";"),
            )
        }
        readerPreferences.grayscale.set(true)
        readerPreferences.readerTheme.set(ReaderPreferences.ReaderTheme.WHITE.value)
        readerPreferences.flashOnPageChange.set(true)
        readerPreferences.flashColor.set(ReaderPreferences.FlashColor.WHITE)
        readerPreferences.pageTransitionsPager.set(false)
        readerPreferences.pageTransitionsWebtoon.set(false)
    }
    // TNK <--

    private var _downloadQueueState: MutableStateFlow<DownloadQueueState> = MutableStateFlow(DownloadQueueState.Stopped)
    val downloadQueueState: StateFlow<DownloadQueueState> = _downloadQueueState.asStateFlow()

    init {
        // Handle running/paused status change and queue progress updating
        viewModelScope.launch {
            combine(
                downloadManager.isDownloaderRunning,
                downloadManager.queueState,
            ) { isRunning, downloadQueue -> Pair(isRunning, downloadQueue.size) }
                .collectLatest { (isDownloading, downloadQueueSize) ->
                    val pendingDownloadExists = downloadQueueSize != 0
                    _downloadQueueState.value = when {
                        !pendingDownloadExists -> DownloadQueueState.Stopped
                        !isDownloading -> DownloadQueueState.Paused(downloadQueueSize)
                        else -> DownloadQueueState.Downloading(downloadQueueSize)
                    }
                }
        }
    }
}

sealed interface DownloadQueueState {
    data object Stopped : DownloadQueueState
    data class Paused(val pending: Int) : DownloadQueueState
    data class Downloading(val pending: Int) : DownloadQueueState
}
