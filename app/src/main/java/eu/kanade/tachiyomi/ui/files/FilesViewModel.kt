package eu.kanade.tachiyomi.ui.files

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.data.coil.FileThumbnail
import eu.kanade.tachiyomi.data.coil.firstPage
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.domain.manga.model.toDomainManga
import mihon.domain.source.interactor.UpdateMangaFromRemote
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.domain.storage.service.StoragePreferences
import tachiyomi.source.local.LocalSource
import tachiyomi.source.local.io.LocalBook
import tachiyomi.source.local.io.LocalBrowserFiles
import java.io.File

/**
 * Tanukiyomi-specific file
 * Browses a folder of comics. A comic opens as a chapter of its folder, so the next one follows in the reader;
 * inside the local source folder that folder is the local entry it already is.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class FilesViewModel(
    private val context: Context,
    private val storageManager: StorageManager,
    private val storagePreferences: StoragePreferences,
    private val networkToLocalManga: NetworkToLocalManga,
    private val updateMangaFromRemote: UpdateMangaFromRemote,
    private val getChaptersByMangaId: GetChaptersByMangaId,
) : ViewModel() {

    private val files = LocalBrowserFiles(context)
    private val mutableState = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState.asStateFlow()

    private val eventChannel = Channel<Event>()
    val events = eventChannel.receiveAsFlow()

    private var listing: Job? = null

    init {
        openRoot()
    }

    /** [uri] is a folder the user picked; null goes back to the local source folder. */
    fun setRoot(uri: Uri?) {
        storagePreferences.filesDirectory.set(uri?.toString().orEmpty())
        openRoot()
    }

    private fun openRoot() {
        val picked = storagePreferences.filesDirectory.get()
        val root = if (picked.isEmpty()) {
            storageManager.getLocalSourceDirectory()?.let { Folder(it.name.orEmpty(), it.uri) }
        } else {
            val uri = Uri.parse(picked)
            Folder(uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/').orEmpty(), uri)
        }
        mutableState.update {
            State(path = listOfNotNull(root), localSourceRoot = picked.isEmpty(), loading = root != null)
        }
        load()
    }

    fun enter(entry: LocalBrowserFiles.Entry) {
        mutableState.update { it.copy(path = it.path + Folder(entry.name, entry.uri)) }
        load()
    }

    fun up() {
        if (state.value.path.size <= 1) return
        mutableState.update { it.copy(path = it.path.dropLast(1)) }
        load()
    }

    fun refresh() = load()

    private fun load() {
        val folder = state.value.path.lastOrNull() ?: return
        listing?.cancel()
        mutableState.update { it.copy(loading = true, error = false) }
        listing = viewModelScope.launch {
            val entries = try {
                files.list(folder.uri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Couldn't list ${folder.uri}" }
                null
            }
            mutableState.update { it.copy(entries = entries.orEmpty(), loading = false, error = entries == null) }
        }
    }

    /** Opens [entry], a comic or a page of the current folder, in the reader. */
    fun open(entry: LocalBrowserFiles.Entry) {
        val current = state.value
        if (current.opening) return
        val folder = current.path.last()
        val target = target(current, folder, entry)
        // The reader sorts a folder's pages the same way the listing does
        val page = current.entries.filter { it.image }.indexOf(entry).takeIf { entry.image && it >= 0 }
        mutableState.update { it.copy(opening = true) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val sManga = SManga.create().apply {
                    url = target.mangaUrl
                    title = target.title
                }
                val manga = networkToLocalManga(sManga.toDomainManga(LocalSource.ID))
                val cover = LocalBook.coverFile(context, manga.url)
                val newCover = LocalBook.isFileBook(manga.url) && !cover.exists()
                if (newCover) {
                    val comic = if (entry.image) {
                        FileThumbnail(folder.uri, folder.name, directory = true)
                    } else {
                        FileThumbnail(entry.uri, entry.name, directory = false)
                    }
                    saveCover(cover, comic)
                }
                updateMangaFromRemote(
                    manga,
                    updateDetails = !manga.initialized || newCover,
                    updateChapters = true,
                ).getOrThrow()
                val chapters = getChaptersByMangaId.await(manga.id)
                val chapter = chapters.find { it.url == target.chapterUrl }
                    ?: chapters.find { it.name == target.chapterName }
                    ?: error("No chapter for ${target.chapterUrl}")
                eventChannel.send(Event.Read(manga.id, chapter.id, page))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Couldn't open ${entry.name}" }
                eventChannel.send(Event.OpenError(entry.name))
            } finally {
                mutableState.update { it.copy(opening = false) }
            }
        }
    }

    /** A folder outside the local source folder gets the first page it was opened on as its cover. */
    private suspend fun saveCover(file: File, comic: FileThumbnail) {
        try {
            file.parentFile?.mkdirs()
            comic.firstPage(context).use { input -> file.outputStream().use { input.copyTo(it) } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            file.delete()
            logcat(LogPriority.WARN, e) { "No cover for ${comic.name}" }
        }
    }

    private fun target(state: State, folder: Folder, entry: LocalBrowserFiles.Entry): Target {
        val names = state.path.drop(1).map { it.name }
        if (state.localSourceRoot) {
            // The local source reads a series folder's archives and page folders as its chapters
            if (!entry.image && names.isNotEmpty()) {
                val series = names.joinToString("/")
                return Target(series, names.last(), "$series/${entry.name}", entry.name.nameWithoutExtension())
            }
            if (entry.image && names.size >= 2) {
                val series = names.dropLast(1).joinToString("/")
                return Target(series, names[names.size - 2], names.joinToString("/"), folder.name)
            }
        }
        val mangaUrl = LocalBook.FILE_PREFIX + folder.uri
        return if (entry.image) {
            Target(mangaUrl, folder.name, mangaUrl, folder.name)
        } else {
            Target(mangaUrl, folder.name, LocalBook.FILE_PREFIX + entry.uri, entry.name.nameWithoutExtension())
        }
    }

    private fun String.nameWithoutExtension() = substringBeforeLast('.')

    private data class Target(val mangaUrl: String, val title: String, val chapterUrl: String, val chapterName: String)

    data class Folder(val name: String, val uri: Uri)

    data class State(
        val path: List<Folder> = emptyList(),
        val localSourceRoot: Boolean = true,
        val entries: List<LocalBrowserFiles.Entry> = emptyList(),
        val loading: Boolean = true,
        val error: Boolean = false,
        val opening: Boolean = false,
    )

    sealed interface Event {
        data class Read(val mangaId: Long, val chapterId: Long, val page: Int?) : Event
        data class OpenError(val name: String) : Event
    }
}
