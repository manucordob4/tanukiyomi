// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, Apache-2.0

package eu.kanade.tachiyomi.ui.browse

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.track.interactor.AddTracks
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.util.removeCovers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mihon.core.metro.AppCoroutineScope
import mihon.domain.source.interactor.UpdateMangaFromRemote
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.repository.CategoryRepository
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.SetMangaDefaultChapterFlags
import tachiyomi.domain.hiddenmanga.model.HiddenManga
import tachiyomi.domain.hiddenmanga.repository.HiddenMangaRepository
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetDuplicateLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaWithChapterCount
import tachiyomi.domain.source.service.SourceManager

/**
 * Tanukiyomi-specific file
 *
 * Selection of entries in the browse screens and the actions that add them to, or remove them from, the library.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class BulkFavoriteViewModel(
    private val sourceManager: SourceManager,
    private val libraryPreferences: LibraryPreferences,
    private val coverCache: CoverCache,
    private val getManga: GetManga,
    private val getDuplicateLibraryManga: GetDuplicateLibraryManga,
    private val getCategories: GetCategories,
    private val categoryRepository: CategoryRepository,
    private val setMangaCategories: SetMangaCategories,
    private val setMangaDefaultChapterFlags: SetMangaDefaultChapterFlags,
    private val updateManga: UpdateManga,
    private val addTracks: AddTracks,
    private val hiddenMangaRepository: HiddenMangaRepository,
    private val updateMangaFromRemote: UpdateMangaFromRemote,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val downloadManager: DownloadManager,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {

    val state: StateFlow<State>
        field = MutableStateFlow(State())

    fun toggleSelectionMode(enabled: Boolean = !state.value.selectionMode) {
        state.update { it.copy(selectionMode = enabled, selection = if (enabled) it.selection else emptyMap()) }
    }

    fun toggleSelection(manga: Manga) {
        state.update {
            val selection = if (manga.id in it.selection) {
                it.selection - manga.id
            } else {
                it.selection + (manga.id to manga)
            }
            it.copy(selection = selection)
        }
    }

    fun selectAll(mangas: List<Manga>) {
        state.update { it.copy(selection = it.selection + mangas.associateBy { manga -> manga.id }) }
    }

    /** Like [selectAll], only touches [mangas] and keeps whatever else was selected. */
    fun invertSelection(mangas: List<Manga>) {
        state.update { current ->
            val shownIds = mangas.mapTo(HashSet()) { it.id }
            val kept = current.selection.filterKeys { it !in shownIds }
            val inverted = mangas.filterNot { it.id in current.selection }.associateBy { it.id }
            current.copy(selection = kept + inverted)
        }
    }

    /** Tap on an entry: selects it while selecting, opens it otherwise. */
    fun onClick(manga: Manga, openManga: (Manga) -> Unit) {
        if (state.value.selectionMode) toggleSelection(manga) else openManga(manga)
    }

    /**
     * Long press on an entry: opens it while selecting, adds it to or removes it from the library otherwise.
     * With [withMenu], it shows a menu of actions on the entry instead.
     */
    fun onLongClick(manga: Manga, openManga: (Manga) -> Unit, withMenu: Boolean = false) {
        when {
            state.value.selectionMode -> openManga(manga)
            withMenu -> setDialog(Dialog.Actions(manga))
            else -> toggleLibrary(manga)
        }
    }

    /** Starts selecting with [manga] already picked. */
    fun startSelection(manga: Manga) {
        state.update { it.copy(selectionMode = true, selection = mapOf(manga.id to manga), dialog = null) }
    }

    fun hide(manga: Manga) {
        appScope.launch {
            hiddenMangaRepository.insert(listOf(HiddenManga(source = manga.source, url = manga.url, title = manga.title)))
        }
        dismissDialog()
    }

    /**
     * Adds the selection to the library, stopping at the first entry from [startIndex] that has duplicates in the
     * library so the user can decide what to do with it.
     */
    fun addSelectionToLibrary(startIndex: Int = 0) {
        if (!startRunning()) return
        viewModelScope.launch {
            val selected = state.value.selection.values.toList()
            for (index in startIndex..selected.lastIndex) {
                val manga = selected[index]
                val duplicates = getDuplicateLibraryManga(manga)
                if (duplicates.isNotEmpty()) {
                    setDialog(Dialog.BulkDuplicate(manga, duplicates, index))
                    return@launch
                }
            }
            chooseCategories(selected)
        }
    }

    fun askToDownloadSelection() {
        setDialog(Dialog.ConfirmDownload(state.value.selection.size))
    }

    /** Fetches the chapter list of each selected entry and queues all its chapters, outside the screen. */
    fun downloadSelection() {
        val selected = state.value.selection.values.toList()
        finish()
        appScope.launch {
            val queued = selected.count { manga ->
                updateMangaFromRemote(manga, updateDetails = !manga.initialized, updateChapters = true)
                    .onSuccess { downloadManager.downloadChapters(manga, getChaptersByMangaId.await(manga.id), autoStart = false) }
                    .isSuccess
            }
            if (queued > 0) downloadManager.startDownloads()
        }
    }

    fun allowAllDuplicates() {
        if (!startRunning()) return
        viewModelScope.launch { chooseCategories(state.value.selection.values.toList()) }
    }

    /** Keeps the entries before [index], which the user already chose to add, and drops later ones with duplicates. */
    fun skipAllDuplicates(index: Int) {
        if (!startRunning()) return
        viewModelScope.launch {
            val selected = state.value.selection.values.toList()
            val laterWithoutDuplicates = selected.drop(index).filter { getDuplicateLibraryManga(it).isEmpty() }
            chooseCategories(selected.take(index) + laterWithoutDuplicates)
        }
    }

    fun skipDuplicate(manga: Manga, index: Int) {
        state.update { it.copy(selection = it.selection - manga.id, dialog = null) }
        addSelectionToLibrary(index)
    }

    /** Removes [manga] from the library, or adds it after checking for duplicates. */
    fun toggleLibrary(manga: Manga) {
        viewModelScope.launch {
            val current = getManga.await(manga.id) ?: manga
            if (current.favorite) {
                setDialog(Dialog.RemoveManga(current))
                return@launch
            }
            val duplicates = getDuplicateLibraryManga(current)
            if (duplicates.isNotEmpty()) {
                setDialog(Dialog.AddDuplicateManga(current, duplicates))
            } else {
                chooseCategories(listOf(current))
            }
        }
    }

    fun addToLibrary(manga: Manga) {
        viewModelScope.launch { chooseCategories(listOf(manga)) }
    }

    fun removeFromLibrary(manga: Manga) {
        appScope.launch {
            manga.removeCovers(coverCache)
            updateManga.awaitUpdateFavorite(manga.id, false)
        }
    }

    fun showMigrateDialog(target: Manga, current: Manga, continueFrom: Int?) {
        setDialog(Dialog.Migrate(target = target, current = current, continueFrom = continueFrom))
    }

    /** After migrating a duplicate onto [target] during a bulk add, drops it from the selection and goes on. */
    fun onMigrated(target: Manga, continueFrom: Int) {
        state.update { it.copy(selection = it.selection - target.id, dialog = null) }
        addSelectionToLibrary(continueFrom)
    }

    private suspend fun chooseCategories(mangas: List<Manga>) {
        if (mangas.isEmpty()) {
            finish()
            return
        }
        val categories = getCategories.await().filterNot { it.isSystemCategory }
        val defaultCategoryId = libraryPreferences.defaultCategory.get()
        val defaultCategory = categories.find { it.id == defaultCategoryId.toLong() }

        when {
            defaultCategory != null -> setCategories(mangas, listOf(defaultCategory.id), emptyList())
            // Automatic 'Default' or no categories
            defaultCategoryId == 0 || categories.isEmpty() -> setCategories(mangas, emptyList(), emptyList())
            else -> {
                val categoriesByManga = categoryRepository.getCategoriesByMangaIds(mangas.map { it.id })
                val categoryIdsPerManga = mangas.map { manga ->
                    categoriesByManga[manga.id].orEmpty().map { it.id }.toSet()
                }
                val common = categoryIdsPerManga.reduce { acc, ids -> acc intersect ids }
                val mixed = categoryIdsPerManga.flatten().toSet() - common
                val preselection = categories.map<Category, CheckboxState<Category>> {
                    when (it.id) {
                        in common -> CheckboxState.State.Checked(it)
                        // Left as it is for each entry
                        in mixed -> CheckboxState.TriState.Exclude(it)
                        else -> CheckboxState.State.None(it)
                    }
                }
                state.update { it.copy(isRunning = false, dialog = Dialog.ChangeCategory(mangas, preselection)) }
            }
        }
    }

    /** Adds [addCategories] to and removes [removeCategories] from each entry, then puts it in the library. */
    fun setCategories(mangas: List<Manga>, addCategories: List<Long>, removeCategories: List<Long>) {
        appScope.launch {
            val categoriesByManga = categoryRepository.getCategoriesByMangaIds(mangas.map { it.id })
            mangas.forEach { manga ->
                val currentCategoryIds = categoriesByManga[manga.id].orEmpty().map { it.id }
                val categoryIds = currentCategoryIds - removeCategories.toSet() + addCategories
                setMangaCategories.await(manga.id, categoryIds.distinct())

                val current = getManga.await(manga.id) ?: manga
                if (current.favorite) return@forEach
                setMangaDefaultChapterFlags.await(current)
                addTracks.bindEnhancedTrackers(current, sourceManager.getOrStub(current.source))
                updateManga.awaitUpdateFavorite(current.id, true)
            }
        }
        finish()
    }

    private fun finish() {
        state.update { it.copy(selectionMode = false, selection = emptyMap(), isRunning = false, dialog = null) }
    }

    /** Marks a bulk add as running, or returns false if one already is, so a double tap can't start it twice. */
    private fun startRunning(): Boolean {
        if (state.value.isRunning) return false
        state.update { it.copy(isRunning = true, dialog = null) }
        return true
    }

    private fun setDialog(dialog: Dialog) {
        state.update { it.copy(dialog = dialog, isRunning = false) }
    }

    // Leaves isRunning alone: a dialog's buttons dismiss it before starting their action, which must stay guarded.
    fun dismissDialog() {
        state.update { it.copy(dialog = null) }
    }

    sealed interface Dialog {
        data class RemoveManga(val manga: Manga) : Dialog
        data class Actions(val manga: Manga) : Dialog
        data class ConfirmDownload(val count: Int) : Dialog
        data class AddDuplicateManga(val manga: Manga, val duplicates: List<MangaWithChapterCount>) : Dialog
        data class BulkDuplicate(
            val manga: Manga,
            val duplicates: List<MangaWithChapterCount>,
            val index: Int,
        ) : Dialog
        data class ChangeCategory(
            val mangas: List<Manga>,
            val initialSelection: List<CheckboxState<Category>>,
        ) : Dialog

        /** [continueFrom] is the selection index to resume a bulk add from, or null for a single entry. */
        data class Migrate(val target: Manga, val current: Manga, val continueFrom: Int?) : Dialog
    }

    @Immutable
    data class State(
        val selectionMode: Boolean = false,
        /** Selected entries by ID, in the order they were picked. */
        val selection: Map<Long, Manga> = emptyMap(),
        val isRunning: Boolean = false,
        val dialog: Dialog? = null,
    )
}
