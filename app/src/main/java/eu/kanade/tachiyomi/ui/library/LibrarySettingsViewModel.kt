package eu.kanade.tachiyomi.ui.library

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.core.preference.asState
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.source.interactor.GetSourcesWithFavoriteCount
import eu.kanade.tachiyomi.data.track.TrackerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.category.interactor.SetDisplayMode
import tachiyomi.domain.category.interactor.SetSortModeForCategory
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryGroup
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.service.LibraryPreferences
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class LibrarySettingsViewModel(
    val preferences: BasePreferences,
    val libraryPreferences: LibraryPreferences,
    private val setDisplayMode: SetDisplayMode,
    private val setSortModeForCategory: SetSortModeForCategory,
    trackerManager: TrackerManager,
    // TNK -->
    getSourcesWithFavoriteCount: GetSourcesWithFavoriteCount,
    // TNK <--
) : ViewModel() {

    // TNK -->
    /** Sources with entries in the library, the ones that aren't installed last. */
    val sourcesFlow = getSourcesWithFavoriteCount.subscribe()
        .map { sources ->
            sources.map { it.first }.sortedWith(compareBy({ it.isStub }, { it.name.lowercase() }))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds),
            initialValue = emptyList(),
        )
    // TNK <--

    val trackersFlow = trackerManager.loggedInTrackersFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5.seconds.inWholeMilliseconds),
            initialValue = trackerManager.loggedInTrackers(),
        )

    // SY -->
    val grouping by libraryPreferences.groupLibraryBy.asState(viewModelScope)

    // SY <--
    fun toggleFilter(preference: (LibraryPreferences) -> Preference<TriState>) {
        preference(libraryPreferences).getAndSet {
            it.next()
        }
    }

    fun toggleTracker(id: Int) {
        toggleFilter { libraryPreferences.filterTracking(id) }
    }

    fun setDisplayMode(mode: LibraryDisplayMode) {
        setDisplayMode.await(mode)
    }

    fun setSort(category: Category?, mode: LibrarySort.Type, direction: LibrarySort.Direction) {
        // TNK -->
        // Smart collections share the library-wide sort. The usual path would also write it over every category's
        // own sort, which is right only while categories don't keep their own.
        val keepsCategorySorts = libraryPreferences.categorizedDisplaySettings.get()
        if (category?.isSmartCollection == true && grouping == LibraryGroup.BY_DEFAULT && keepsCategorySorts) {
            if (mode == LibrarySort.Type.Random) libraryPreferences.randomSortSeed.set(Random.nextInt())
            libraryPreferences.sortingMode.set(LibrarySort(mode, direction))
            return
        }
        // TNK <--
        viewModelScope.launch {
            setSortModeForCategory.await(category, mode, direction)
        }
    }

    // SY -->
    fun setGrouping(grouping: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryPreferences.groupLibraryBy.set(grouping)
        }
    }
    // SY <--
}
