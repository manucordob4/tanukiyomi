package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.source.Source
import kotlinx.coroutines.launch
import mihon.domain.source.interactor.UpdateMangaFromRemote
import tachiyomi.domain.chapter.interactor.GetChapterSummaryByMangaId
import tachiyomi.domain.hiddenmanga.model.HiddenManga
import tachiyomi.domain.hiddenmanga.model.withoutHidden
import tachiyomi.domain.hiddenmanga.repository.HiddenMangaRepository
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.repository.SourceCategoryRepository
import tachiyomi.domain.source.service.SourceManager

@AssistedInject
class GlobalSearchViewModel(
    @Assisted initialQuery: String,
    @Assisted initialExtensionFilter: String?,
    // SY -->
    @Assisted initialCategoryId: Long?,
    // SY <--
    /* TNK --> */
    private val /* TNK <-- */ sourcePreferences: SourcePreferences,
    sourceManager: SourceManager,
    extensionManager: ExtensionManager,
    networkToLocalManga: NetworkToLocalManga,
    getManga: GetManga,
    preferences: SourcePreferences,
    // SY -->
    sourceCategoryRepository: SourceCategoryRepository,
    // SY <--
    // TNK -->
    hiddenMangaRepository: HiddenMangaRepository,
    updateMangaFromRemote: UpdateMangaFromRemote,
    getChapterSummaryByMangaId: GetChapterSummaryByMangaId,
    // TNK <--
) : SearchViewModel(
    // SY -->
    initialState = State(searchQuery = initialQuery, categoryFilter = initialCategoryId),
    // SY <--
    sourcePreferences = sourcePreferences,
    sourceManager = sourceManager,
    extensionManager = extensionManager,
    networkToLocalManga = networkToLocalManga,
    getManga = getManga,
    preferences = preferences,
    // SY -->
    sourceCategoryRepository = sourceCategoryRepository,
    // SY <--
    // TNK -->
    updateMangaFromRemote = updateMangaFromRemote,
    getChapterSummaryByMangaId = getChapterSummaryByMangaId,
    // TNK <--
) {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        // SY -->
        fun create(initialQuery: String, initialExtensionFilter: String?, initialCategoryId: Long?): GlobalSearchViewModel
        // SY <--
    }

    // TNK -->
    @Volatile
    private var hiddenManga = emptyList<HiddenManga>()
    // TNK <--

    init {
        // TNK -->
        viewModelScope.launch {
            hiddenMangaRepository.subscribeAll().collect { hidden ->
                hiddenManga = hidden
                updateState { state ->
                    val items = state.items.mapValues { (_, result) ->
                        if (result is SearchItemResult.Success) {
                            SearchItemResult.Success(result.result.withoutHidden(hidden))
                        } else {
                            result
                        }
                    }
                    state.copy(items = items)
                }
            }
        }
        val savedSourceFilter = sourcePreferences.globalSearchPinnedState.get()
            .takeIf { pinnedSources.isNotEmpty() }
            ?: SourceFilter.All
        updateState { it.copy(sourceFilter = savedSourceFilter) }
        // TNK <--
        extensionFilter = initialExtensionFilter
        // SY -->
        if (initialQuery.isNotBlank() || !initialExtensionFilter.isNullOrBlank() || initialCategoryId != null) {
            // SY <--
            if (extensionFilter != null) {
                // we're going to use custom extension filter instead
                setSourceFilter(SourceFilter.All)
            } /* SY --> */ else if (initialCategoryId != null) {
                // a category filter narrows the sources
                setSourceFilter(SourceFilter.All)
            }
            // SY <--
            search()
        }
    }

    // TNK -->

    /** Sets the filter the user picked and keeps it for the next global search. */
    fun selectSourceFilter(filter: SourceFilter) {
        sourcePreferences.globalSearchPinnedState.set(filter)
        setSourceFilter(filter)
    }
    // TNK <--

    // TNK -->
    override fun filterResults(titles: List<Manga>): List<Manga> = titles.withoutHidden(hiddenManga)
    // TNK <--

    override suspend fun getEnabledSources(): List<Source> {
        return super.getEnabledSources()
            .filter { state.value.sourceFilter != SourceFilter.PinnedOnly || "${it.id}" in pinnedSources }
    }
}
