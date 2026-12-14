package eu.kanade.tachiyomi.ui.browse.source.browse

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.paging.map
import androidx.work.WorkManager
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.core.preference.asState
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.source.SavedSearchFilters
import eu.kanade.domain.source.interactor.GetExhSavedSearch
import eu.kanade.domain.source.interactor.GetIncognitoState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.track.interactor.AddTracks
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.data.browse.BrowseAnchorCrawlWorker
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.online.MetadataSource
import eu.kanade.tachiyomi.source.online.all.MangaDex
import eu.kanade.tachiyomi.ui.library.lastAddedCategoryIds
import eu.kanade.tachiyomi.ui.library.rememberAddedCategories
import eu.kanade.tachiyomi.util.removeCovers
import exh.metadata.metadata.RaisedSearchMetadata
import exh.metadata.metadata.raiseMetadata
import exh.metadata.metadata.syMetadata
import exh.source.ExhPreferences
import exh.source.getMainSource
import exh.source.mangaDexSourceIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import mihon.core.metro.AppCoroutineScope
import mihon.domain.source.interactor.UpdateMangaFromRemote
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.mapAsCheckboxState
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.chapter.interactor.SetMangaDefaultChapterFlags
import tachiyomi.domain.hiddenmanga.repository.HiddenMangaRepository
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetDuplicateLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.model.MangaWithChapterCount
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.source.interactor.CountFeedSavedSearchBySourceId
import tachiyomi.domain.source.interactor.DeleteSavedSearchById
import tachiyomi.domain.source.interactor.GetRemoteManga
import tachiyomi.domain.source.interactor.GetSavedSearchById
import tachiyomi.domain.source.interactor.InsertFeedSavedSearch
import tachiyomi.domain.source.interactor.InsertSavedSearch
import tachiyomi.domain.source.interactor.ReorderSavedSearch
import tachiyomi.domain.source.interactor.UpdateSavedSearch
import tachiyomi.domain.source.interactor.UpsertSavedSearch
import tachiyomi.domain.source.model.EXHSavedSearch
import tachiyomi.domain.source.model.FeedSavedSearch
import tachiyomi.domain.source.repository.SourcePagingSource
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.sy.SYMR
import tachiyomi.i18n.tnk.TNKMR
import xyz.nulldev.ts.api.http.serializer.FilterSerializer
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import eu.kanade.tachiyomi.source.model.Filter as SourceModelFilter

@AssistedInject
/* SY --> */open/* SY <-- */ class BrowseSourceViewModel(
    @Assisted private val sourceId: Long,
    @Assisted listingQuery: String?,
    // SY -->
    @Assisted private val filtersJson: String? = null,
    @Assisted private val savedSearch: Long? = null,
    // SY <--
    private val sourceManager: SourceManager,
    /* TNK --> */
    val /* TNK <-- */ sourcePreferences: SourcePreferences,
    private val libraryPreferences: LibraryPreferences,
    private val coverCache: CoverCache,
    private val getRemoteManga: GetRemoteManga,
    private val getDuplicateLibraryManga: GetDuplicateLibraryManga,
    private val getCategories: GetCategories,
    private val setMangaCategories: SetMangaCategories,
    private val setMangaDefaultChapterFlags: SetMangaDefaultChapterFlags,
    private val getManga: GetManga,
    private val updateManga: UpdateManga,
    private val addTracks: AddTracks,
    getIncognitoState: GetIncognitoState,
    // SY -->
    exhPreferences: ExhPreferences,
    private val uiPreferences: UiPreferences,
    private val deleteSavedSearchById: DeleteSavedSearchById,
    private val insertSavedSearch: InsertSavedSearch,
    private val getSavedSearchById: GetSavedSearchById,
    private val updateSavedSearch: UpdateSavedSearch,
    private val upsertSavedSearch: UpsertSavedSearch,
    private val countFeedSavedSearchBySourceId: CountFeedSavedSearchBySourceId,
    private val insertFeedSavedSearch: InsertFeedSavedSearch,
    private val reorderSavedSearch: ReorderSavedSearch,
    private val getExhSavedSearch: GetExhSavedSearch,
    // SY <--
    // TNK -->
    hiddenMangaRepository: HiddenMangaRepository,
    private val mangaRepository: MangaRepository,
    private val updateMangaFromRemote: UpdateMangaFromRemote,
    private val networkToLocalManga: NetworkToLocalManga,
    context: Context,
    // TNK <--
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {

    val state: StateFlow<BrowseSourceViewModel.State>
        field = MutableStateFlow<BrowseSourceViewModel.State>(State(Listing.valueOf(listingQuery)))

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(
            sourceId: Long,
            listingQuery: String?,
            // SY -->
            filtersJson: String? = null,
            savedSearch: Long? = null,
            // SY <--
        ): BrowseSourceViewModel
    }

    var displayMode by sourcePreferences.sourceDisplayMode.asState(viewModelScope)

    private val source: Source? get() = state.value.source

    // SY -->
    val ehentaiBrowseDisplayMode by exhPreferences.enhancedEHentaiView.asState(viewModelScope)

    val startExpanded by uiPreferences.expandFilters.asState(viewModelScope)

    private val filterSerializer = FilterSerializer()

    val sourceIsMangaDex = sourceId in mangaDexSourceIds

    val savedSearches: StateFlow<List<EXHSavedSearch>> = state.map { it.source }
        .filterNotNull()
        .distinctUntilChanged()
        .flatMapLatest { source -> getExhSavedSearch.subscribe(source.id, source::getFilterList) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), emptyList())
    // SY <--

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val source = sourceManager.getOrStub(sourceId)

            state.update {
                var query: String? = null
                var listing = it.listing

                if (listing is Listing.Search) {
                    query = listing.query
                    listing = Listing.Search(query, source.getFilterList())
                }

                it.copy(
                    source = source,
                    listing = listing,
                    filters = source.getFilterList(),
                    toolbarQuery = query,
                )
            }

            // SY -->
            val savedSearchFilters = savedSearch
            val jsonFilters = filtersJson
            val filters = state.value.filters
            if (savedSearchFilters != null) {
                val savedSearch = getExhSavedSearch.awaitOne(savedSearchFilters) { filters }
                if (savedSearch != null) {
                    search(query = savedSearch.query, filters = savedSearch.filterList)
                }
            } else if (jsonFilters != null) {
                runCatching {
                    val filtersJson = Json.decodeFromString<JsonArray>(jsonFilters)
                    filterSerializer.deserialize(filters, filtersJson)
                    search(filters = filters)
                }
            }
            // SY <--

            if (!getIncognitoState.await(source.id)) {
                sourcePreferences.lastUsedSource.set(source.id)
            }
        }
    }

    /**
     * Flow of Pager flow tied to [State.listing]
     */
    private val hideInLibraryItems = sourcePreferences.hideInLibraryItems.get()

    // TNK -->
    private val snapshotStore = BrowseSnapshotStore(context)

    val hasSnapshot: StateFlow<Boolean>
        field = MutableStateFlow(false)

    /** Keeps [manga], the list as loaded, to browse again later without the source. */
    fun saveSnapshot(manga: List<Manga>) {
        viewModelScope.launch(Dispatchers.IO) {
            snapshotStore.save(sourceId, manga)
            hasSnapshot.value = true
        }
    }

    val hasAnchor: StateFlow<Boolean>
        field = MutableStateFlow(false)

    /** Marks [manga], the newest entry of the Latest list, as read up to. */
    fun markAnchor(manga: Manga) {
        viewModelScope.launch(Dispatchers.IO) {
            snapshotStore.setAnchor(sourceId, manga.url)
            hasAnchor.value = true
        }
    }

    /** Loads the Latest list down to the anchor in the background, into the offline list. */
    fun loadToAnchor(context: Context) {
        viewModelScope.launch(Dispatchers.IO) { BrowseAnchorCrawlWorker.start(context, sourceId) }
    }

    init {
        viewModelScope.launch(Dispatchers.IO) { hasAnchor.value = snapshotStore.anchor(sourceId) != null }
        // The crawl saves the list as it goes, so the offline list shows up once the first part is saved
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(BrowseAnchorCrawlWorker.TAG)
            .onEach { hasSnapshot.value = snapshotStore.exists(sourceId) }
            .flowOn(Dispatchers.IO)
            .launchIn(viewModelScope)
    }

    private val entryFilter = combine(
        sourcePreferences.browseFilterInLibrary.changes(),
        sourcePreferences.browseFilterStarted.changes(),
        sourcePreferences.browseFilterDetails.changes(),
    ) { inLibrary, started, details ->
        val startedIds = if (started == TriState.DISABLED) emptySet() else loadStartedMangaIds()
        BrowseEntryFilter(inLibrary, started, details, startedIds)
    }

    /**
     * Fetches the details of the entries in [manga] that don't have them yet, a few at a time and outside this screen
     * so leaving it doesn't stop them. Returns how many it fetches.
     */
    fun fetchMissingDetails(manga: List<Manga>): Int {
        val pending = manga.filterNot { it.initialized }.distinctBy { it.id }
        if (pending.isEmpty()) return 0
        appScope.launch {
            val permits = Semaphore(DETAILS_PARALLELISM)
            pending
                .map { entry -> launch { permits.withPermit { updateMangaFromRemote(entry, updateDetails = true) } } }
                .joinAll()
        }
        return pending.size
    }

    /** Entries with a chapter read or begun, read once per filter change rather than per entry. */
    private suspend fun loadStartedMangaIds(): Set<Long> {
        val library = mangaRepository.getLibraryManga()
            .filter { it.readCount > 0 || it.lastRead != null }
            .map { it.id }
        val outsideLibrary = mangaRepository.getReadMangaNotInLibrary().map { it.id }
        return (library + outsideLibrary).toHashSet()
    }

    // TNK <--
    val mangaPagerFlowFlow = state.map {
        it.source to /* TNK --> */ (it.listing to it.startPage) /* TNK <-- */
    }
        .filter { (source, _) -> source != null }
        .map { (_, listing) -> listing }
        .distinctUntilChanged()
        .map { /* TNK --> */ (listing, startPage) /* TNK <-- */ ->
            Pager(PagingConfig(pageSize = 25), /* TNK --> */ initialKey = startPage.toLong() /* TNK <-- */) {
                // TNK -->
                if (listing is Listing.Snapshot) {
                    return@Pager BrowseSnapshotPagingSource(sourceId, snapshotStore, networkToLocalManga)
                }
                // TNK <--
                // SY -->
                createSourcePagingSource(listing.query ?: "", listing.filters)
                // SY <--
            }.flow.map { pagingData ->
                pagingData.map { /* SY --> */(manga, metadata)/* SY <-- */ ->
                    getManga.subscribe(manga.url, manga.source)
                        .map { it ?: manga }
                        // SY -->
                        .combineMetadata(metadata)
                        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), manga to metadata)
                    // SY <--
                }
                    .filter { !hideInLibraryItems || !it.value/* SY --> */.first/* SY <-- */.favorite }
            }
                .cachedIn(viewModelScope)
                // TNK -->
                // Filtering the cached pages keeps paging intact and drops an entry as soon as it's hidden
                .combine(hiddenMangaRepository.subscribeAll()) { pagingData, hidden ->
                    val hiddenKeys = hidden.mapTo(HashSet()) { it.source to it.url }
                    pagingData.filter { (it.value.first.source to it.value.first.url) !in hiddenKeys }
                }
                .combine(entryFilter) { pagingData, filter -> pagingData.filter { filter.matches(it.value.first) } }
            // TNK <--
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyFlow())

    fun getColumnsPreference(orientation: Int): GridCells {
        val isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE
        val columns = if (isLandscape) {
            libraryPreferences.landscapeColumns
        } else {
            libraryPreferences.portraitColumns
        }.get()
        return if (columns == 0) GridCells.Adaptive(/* TNK --> */ libraryPreferences.autoCoverSize.get().dp /* TNK <-- */) else GridCells.Fixed(columns)
    }

    // SY -->
    open fun Flow<Manga>.combineMetadata(metadata: RaisedSearchMetadata?): Flow<Pair<Manga, RaisedSearchMetadata?>> {
        val metadataSource = source!!.getMainSource<MetadataSource<*, *>>()
        return map { manga ->
            manga to (metadataSource?.let { manga.memo.syMetadata()?.raiseMetadata(it.metaClass) ?: metadata })
        }
    }
    // SY <--

    fun resetFilters() {
        val source = source ?: return
        state.update { it.copy(filters = source.getFilterList()) }
    }

    fun setListing(listing: Listing) {
        state.update { it.copy(listing = listing, toolbarQuery = null, /* TNK --> */ startPage = 1 /* TNK <-- */) }
    }

    // TNK -->

    /** Reloads the current list starting at [page] of the source. */
    fun jumpToPage(page: Int) {
        state.update { it.copy(startPage = page) }
    }
    // TNK <--

    fun setFilters(filters: FilterList) {
        state.update {
            it.copy(
                filters = filters,
            )
        }
    }

    fun search(query: String? = null, filters: FilterList? = null) {
        // SY -->
        if (filters != null && filters !== state.value.filters) {
            state.update { state -> state.copy(filters = filters) }
        }
        // SY <--
        val input = state.value.listing as? Listing.Search
            ?: Listing.Search(query = null, filters = source?.getFilterList() ?: FilterList())

        state.update {
            it.copy(
                listing = input.copy(
                    query = query ?: input.query,
                    filters = filters ?: input.filters,
                ),
                toolbarQuery = query ?: input.query,
                // TNK -->
                startPage = 1,
                // TNK <--
            )
        }
    }

    fun searchGenre(genreName: String) {
        val defaultFilters = source?.getFilterList() ?: return
        var genreExists = false

        filter@ for (sourceFilter in defaultFilters) {
            if (sourceFilter is SourceModelFilter.Group<*>) {
                for (filter in sourceFilter.state) {
                    if (filter is SourceModelFilter<*> && filter.name.equals(genreName, true)) {
                        when (filter) {
                            is SourceModelFilter.TriState -> filter.state = 1
                            is SourceModelFilter.CheckBox -> filter.state = true
                            else -> {}
                        }
                        genreExists = true
                        break@filter
                    }
                }
            } else if (sourceFilter is SourceModelFilter.Select<*>) {
                val index = sourceFilter.values.filterIsInstance<String>()
                    .indexOfFirst { it.equals(genreName, true) }

                if (index != -1) {
                    sourceFilter.state = index
                    genreExists = true
                    break
                }
            }
        }

        state.update {
            val listing = if (genreExists) {
                Listing.Search(query = null, filters = defaultFilters)
            } else {
                Listing.Search(query = genreName, filters = defaultFilters)
            }
            it.copy(
                filters = defaultFilters,
                listing = listing,
                toolbarQuery = listing.query,
                // TNK -->
                startPage = 1,
                // TNK <--
            )
        }
    }

    /**
     * Adds or removes a manga from the library.
     *
     * @param manga the manga to update.
     */
    fun changeMangaFavorite(manga: Manga) {
        appScope.launch {
            val update = if (manga.favorite) {
                manga.removeCovers(coverCache)
                MangaUpdate(manga.id) { favoriteAt = null }
            } else {
                setMangaDefaultChapterFlags.await(manga)
                addTracks.bindEnhancedTrackers(manga, sourceManager.getOrStub(manga.source))
                MangaUpdate(manga.id) { favoriteAt = Clock.System.now() }
            }

            updateManga.await(update)
        }
    }

    fun addFavorite(manga: Manga) {
        viewModelScope.launch {
            val categories = getCategories()
            val defaultCategoryId = libraryPreferences.defaultCategory.get()
            val defaultCategory = categories.find { it.id == defaultCategoryId.toLong() }

            when {
                // Default category set
                defaultCategory != null -> {
                    moveMangaToCategories(manga, defaultCategory)

                    changeMangaFavorite(manga)
                }

                // Automatic 'Default' or no categories
                defaultCategoryId == 0 || categories.isEmpty() -> {
                    moveMangaToCategories(manga)

                    changeMangaFavorite(manga)
                }

                // Choose a category
                else -> {
                    val preselectedIds = getCategories.await(manga.id).map { it.id }
                    setDialog(
                        Dialog.ChangeMangaCategory(
                            manga,
                            categories.mapAsCheckboxState {
                                it.id in preselectedIds ||
                                    /* TNK --> */ it.id in libraryPreferences.lastAddedCategoryIds() /* TNK <-- */
                            },
                        ),
                    )
                }
            }
        }
    }

    // SY -->
    open fun createSourcePagingSource(query: String, filters: FilterList): SourcePagingSource {
        return getRemoteManga(sourceId, query, filters)
    }
    // SY <--

    /**
     * Get user categories.
     *
     * @return List of categories, not including the default category
     */
    suspend fun getCategories(): List<Category> {
        return getCategories.subscribe()
            .firstOrNull()
            ?.filterNot { it.isSystemCategory }
            .orEmpty()
    }

    suspend fun getDuplicateLibraryManga(manga: Manga): List<MangaWithChapterCount> {
        return getDuplicateLibraryManga.invoke(manga)
    }

    private fun moveMangaToCategories(manga: Manga, vararg categories: Category) {
        moveMangaToCategories(manga, categories.filter { it.id != 0L }.map { it.id })
    }

    fun moveMangaToCategories(manga: Manga, categoryIds: List<Long>) {
        // TNK -->
        if (!manga.favorite) libraryPreferences.rememberAddedCategories(categoryIds)
        // TNK <--
        viewModelScope.launch(Dispatchers.IO) {
            setMangaCategories.await(
                mangaId = manga.id,
                categoryIds = categoryIds.toList(),
            )
        }
    }

    fun openFilterSheet() {
        setDialog(Dialog.Filter)
    }

    fun setDialog(dialog: Dialog?) {
        state.update { it.copy(dialog = dialog) }
    }

    fun showMigrateDialog(currentMangaId: Long, target: Manga) {
        viewModelScope.launch {
            val current = getManga.await(currentMangaId) ?: return@launch
            setDialog(Dialog.Migrate(target = target, current = current))
        }
    }

    fun setToolbarQuery(query: String?) {
        state.update { it.copy(toolbarQuery = query) }
    }

    sealed class Listing(open val query: String?, open val filters: FilterList) {
        data object Popular : Listing(query = GetRemoteManga.QUERY_POPULAR, filters = FilterList())
        data object Latest : Listing(query = GetRemoteManga.QUERY_LATEST, filters = FilterList())
        data class Search(
            override val query: String?,
            override val filters: FilterList,
        ) : Listing(query = query, filters = filters)

        // TNK -->

        /** The list saved last time, read from the device. */
        data object Snapshot : Listing(query = null, filters = FilterList())
        // TNK <--

        companion object {
            fun valueOf(query: String?): Listing {
                return when (query) {
                    GetRemoteManga.QUERY_POPULAR -> Popular
                    GetRemoteManga.QUERY_LATEST -> Latest
                    else -> Search(query = query, filters = FilterList()) // filters are filled in later
                }
            }
        }
    }

    sealed interface Dialog {
        data object Filter : Dialog
        data class RemoveManga(val manga: Manga) : Dialog
        data class AddDuplicateManga(val manga: Manga, val duplicates: List<MangaWithChapterCount>) : Dialog
        data class ChangeMangaCategory(
            val manga: Manga,
            val initialSelection: List<CheckboxState.State<Category>>,
        ) : Dialog
        data class Migrate(val target: Manga, val current: Manga) : Dialog

        // SY -->
        data class DeleteSavedSearch(val idToDelete: Long, val name: String) : Dialog
        data class CreateSavedSearch(val currentSavedSearches: List<String>) : Dialog
        data class RenameSavedSearch(val id: Long, val name: String) : Dialog
        data class UpdateSavedSearch(val name: String) : Dialog
        data class AddFeed(val feedId: Long, val name: String) : Dialog
        // SY <--
    }

    @Immutable
    data class State(
        val listing: Listing,
        val source: Source? = null,
        val filters: FilterList = FilterList(),
        val toolbarQuery: String? = null,
        val dialog: Dialog? = null,
        // SY -->
        val filterable: Boolean = true,
        // SY <--
        // TNK -->
        /** Source page the list starts at, past 1 after jumping to a page. */
        val startPage: Int = 1,
        // TNK <--
    ) {
        val isUserQuery get() = listing is Listing.Search && !listing.query.isNullOrEmpty()
    }

    // SY -->
    fun onSaveSearch() {
        viewModelScope.launch(Dispatchers.IO) {
            val names = savedSearches.value.map { it.name }
            state.update { it.copy(dialog = Dialog.CreateSavedSearch(names)) }
        }
    }

    fun onSavedSearch(
        search: EXHSavedSearch,
        onToast: (StringResource) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            if (search.filterList == null && state.value.filters.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    onToast(SYMR.strings.save_search_invalid)
                }
                return@launch
            }

            val allDefault = search.filterList != null && search.filterList == source!!.getFilterList()
            setDialog(null)

            val filters = search.filterList
                ?.takeUnless { allDefault }
                ?: source!!.getFilterList()

            state.update {
                it.copy(
                    listing = Listing.Search(
                        query = search.query,
                        filters = filters,
                    ),
                    filters = filters,
                    toolbarQuery = search.query,
                    // TNK -->
                    startPage = 1,
                    // TNK <--
                )
            }
        }
    }

    fun onSavedSearchRename(search: EXHSavedSearch) {
        state.update { it.copy(dialog = Dialog.RenameSavedSearch(search.id, search.name)) }
    }

    fun onSavedSearchUpdate(search: EXHSavedSearch) {
        state.update { it.copy(dialog = Dialog.UpdateSavedSearch(search.name)) }
    }

    fun updateSearch(name: String, onToast: (StringResource) -> Unit) {
        appScope.launch {
            val query = state.value.toolbarQuery?.takeUnless {
                it.isBlank() || it == GetRemoteManga.QUERY_POPULAR || it == GetRemoteManga.QUERY_LATEST
            }?.trim()
            val filterList = state.value.filters.ifEmpty { source!!.getFilterList() }
            val filtersJson = try {
                SavedSearchFilters.serialize(filterList)
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    onToast(SYMR.strings.save_search_invalid)
                }
                return@launch
            }
            upsertSavedSearch.await(
                source = source!!.id,
                name = name,
                query = query,
                filtersJson = filtersJson,
            )
        }
    }

    fun onSavedSearchDelete(search: EXHSavedSearch) {
        state.update { it.copy(dialog = Dialog.DeleteSavedSearch(search.id, search.name)) }
    }

    fun renameSearch(id: Long, name: String, onToast: (StringResource) -> Unit) {
        appScope.launch {
            val search = getSavedSearchById.awaitOrNull(id) ?: return@launch
            try {
                updateSavedSearch.await(id, name, search.query, search.filtersJson)
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    onToast(SYMR.strings.save_search_invalid_name)
                }
            }
        }
    }

    private suspend fun hasTooManyFeeds(): Boolean {
        return countFeedSavedSearchBySourceId.await(sourceId) > /* TNK --> */ 20 /* TNK <-- */
    }

    fun onSavedSearchAddToFeed(
        search: EXHSavedSearch,
        onToast: (StringResource) -> Unit,
    ) {
        appScope.launch {
            if (hasTooManyFeeds()) {
                withContext(Dispatchers.Main) {
                    onToast(/* TNK --> */ TNKMR.strings.tnk_too_many_in_feed /* TNK <-- */)
                }
                return@launch
            }
            openAddFeed(search.id, search.name)
        }
    }

    fun openAddFeed(feedId: Long, name: String) {
        state.update { it.copy(dialog = Dialog.AddFeed(feedId, name)) }
    }

    fun createFeed(savedSearchId: Long) {
        appScope.launch {
            insertFeedSavedSearch.await(
                FeedSavedSearch(
                    id = -1,
                    source = sourceId,
                    savedSearch = savedSearchId,
                    global = false,
                    feedOrder = 0,
                ),
            )
        }
    }

    fun saveSearch(
        name: String,
        onToast: (StringResource) -> Unit,
    ) {
        appScope.launch {
            val query = state.value.toolbarQuery?.takeUnless {
                it.isBlank() || it == GetRemoteManga.QUERY_POPULAR || it == GetRemoteManga.QUERY_LATEST
            }?.trim()
            val filterList = state.value.filters.ifEmpty { source!!.getFilterList() }
            val filtersJson = try {
                SavedSearchFilters.serialize(filterList)
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    onToast(SYMR.strings.save_search_invalid)
                }
                return@launch
            }
            insertSavedSearch.await(
                source = source!!.id,
                name = name.trim(),
                query = query,
                filtersJson = filtersJson,
            )
        }
    }

    fun deleteSearch(savedSearchId: Long) {
        appScope.launch {
            deleteSavedSearchById.await(savedSearchId)
        }
    }

    fun onSavedSearchReorder(orderedIds: List<Long>) {
        appScope.launch {
            reorderSavedSearch.changeOrder(sourceId, orderedIds)
        }
    }

    fun onMangaDexRandom(onRandomFound: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val random = source!!.getMainSource<MangaDex>()?.fetchRandomMangaUrl()
                ?: return@launch
            onRandomFound(random)
        }
    }

    protected fun update(block: (State) -> State) {
        state.update(block)
    }
    // SY <--
}

// TNK -->
private data class BrowseEntryFilter(
    val inLibrary: TriState,
    val started: TriState,
    val details: TriState,
    val startedIds: Set<Long>,
) {
    fun matches(manga: Manga): Boolean {
        return inLibrary.matches(manga.favorite) &&
            started.matches(manga.id in startedIds) &&
            details.matches(manga.initialized)
    }

    private fun TriState.matches(value: Boolean) = when (this) {
        TriState.DISABLED -> true
        TriState.ENABLED_IS -> value
        TriState.ENABLED_NOT -> !value
    }
}
// TNK <--

// TNK -->
// Few at once, as a whole page of details is a burst of requests to one source
private const val DETAILS_PARALLELISM = 2
// TNK <--
