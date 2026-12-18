package eu.kanade.tachiyomi.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.chapter.interactor.HideFilteredChapters
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.readinglist.interactor.ActiveReadingList
import tachiyomi.domain.readinglist.interactor.GetActiveReadingList

/**
 * Tanukiyomi-specific file
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class ActiveReadingListViewModel(
    getActiveReadingList: GetActiveReadingList,
    private val getNextChapters: GetNextChapters,
    private val hideFilteredChapters: HideFilteredChapters,
) : ViewModel() {

    /** The active list, or null for none. */
    val activeList: StateFlow<ActiveReadingList?> = getActiveReadingList.subscribe()
        .catch {
            logcat(LogPriority.ERROR, it)
            emit(null)
        }
        // Stops when Today is left, so coming back from the reader collects the progress made there
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    suspend fun nextChapter(manga: Manga): Chapter? {
        return getNextChapters.await(manga.id, onlyUnread = true, chapterFilter = hideFilteredChapters).firstOrNull()
    }
}
