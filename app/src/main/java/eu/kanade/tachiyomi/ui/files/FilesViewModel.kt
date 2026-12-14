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
import eu.kanade.tachiyomi.data.coil.RemoteThumbnail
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
import kotlinx.coroutines.withContext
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
import tachiyomi.source.local.io.RemoteComicConnection
import tachiyomi.source.local.io.RemoteComicLibrary
import tachiyomi.source.local.io.RemoteComicProtocol
import java.io.File
import java.io.InputStream

/**
 * Tanukiyomi-specific file
 * Browses a folder of comics on this device or on a share. A comic opens as a chapter of its folder, so the
 * next one follows in the reader; inside the local source folder that folder is the local entry it already is.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class FilesViewModel(
    private val context: Context,
    private val storageManager: StorageManager,
    private val storagePreferences: StoragePreferences,
    private val remoteComics: RemoteComicLibrary,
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
    private var opening: Job? = null

    init {
        openRoot(Root.Device)
    }

    /** [uri] is a folder the user picked; null goes back to the local source folder. */
    fun setDeviceFolder(uri: Uri?) {
        storagePreferences.filesDirectory.set(uri?.toString().orEmpty())
        openRoot(Root.Device)
    }

    fun openRoot(root: Root) {
        opening?.cancel()
        // Finding the local source folder reads storage, and a saved share's password is decrypted by the Keystore
        opening = viewModelScope.launch(Dispatchers.IO) {
            val connections = RemoteComicProtocol.entries
                .mapNotNull { protocol -> remoteComics.connection(protocol)?.let { protocol to it } }
                .toMap()
            val folder = when (root) {
                Root.Device -> {
                    val picked = storagePreferences.filesDirectory.get()
                    if (picked.isEmpty()) {
                        storageManager.getLocalSourceDirectory()?.let { Folder(it.name.orEmpty(), it.uri) }
                    } else {
                        val uri = Uri.parse(picked)
                        Folder(uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/').orEmpty(), uri)
                    }
                }
                is Root.Share -> connections[root.protocol]?.let { Folder(it.address.substringAfterLast('/'), null) }
            }
            withContext(Dispatchers.Main) {
                mutableState.update {
                    State(
                        root = root,
                        path = listOfNotNull(folder),
                        localSourceRoot = root == Root.Device && storagePreferences.filesDirectory.get().isEmpty(),
                        loading = folder != null,
                        connections = connections,
                    )
                }
                load()
            }
        }
    }

    fun enter(item: Item) {
        mutableState.update { it.copy(path = it.path + Folder(item.name, item.uri)) }
        load()
    }

    fun up() {
        if (state.value.path.size <= 1) return
        mutableState.update { it.copy(path = it.path.dropLast(1)) }
        load()
    }

    fun refresh() = load()

    private fun load() {
        val current = state.value
        val folder = current.path.lastOrNull() ?: return
        listing?.cancel()
        mutableState.update { it.copy(loading = true, error = false) }
        listing = viewModelScope.launch(Dispatchers.IO) {
            val items = try {
                when (val root = current.root) {
                    Root.Device -> files.list(folder.uri!!).map { entry ->
                        Item(
                            name = entry.name,
                            directory = entry.directory,
                            image = entry.image,
                            thumbnail = FileThumbnail(entry.uri, entry.name, entry.directory, entry.modified),
                            uri = entry.uri,
                        )
                    }
                    is Root.Share -> {
                        val connection = current.connections[root.protocol] ?: error("No ${root.protocol.label}")
                        val path = current.remotePath
                        remoteComics.list(connection, path).map { entry ->
                            val url = remoteComics.bookUrl(connection, path + entry.name, entry.directory)
                            Item(
                                name = entry.name,
                                directory = entry.directory,
                                image = entry.image,
                                thumbnail = RemoteThumbnail(url, entry.name, entry.directory, entry.modified),
                                uri = null,
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Couldn't list ${folder.name}" }
                null
            }
            mutableState.update { it.copy(items = items.orEmpty(), loading = false, error = items == null) }
        }
    }

    /** Tests the connection by listing its folder, then saves it and opens it. */
    fun connect(protocol: RemoteComicProtocol, address: String, username: String, password: String, domain: String) {
        val connection = RemoteComicConnection.create(protocol, address, username, password, domain)
        if (connection == null) {
            viewModelScope.launch { eventChannel.send(Event.InvalidAddress) }
            return
        }
        mutableState.update { it.copy(connecting = true) }
        viewModelScope.launch {
            try {
                remoteComics.list(connection, emptyList())
                withContext(Dispatchers.IO) { remoteComics.save(connection) }
                openRoot(Root.Share(protocol))
                eventChannel.send(Event.Connected)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Couldn't connect to ${protocol.label}" }
                eventChannel.send(Event.ConnectionError(e.message ?: e.javaClass.simpleName))
            } finally {
                mutableState.update { it.copy(connecting = false) }
            }
        }
    }

    fun disconnect(protocol: RemoteComicProtocol) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { remoteComics.remove(protocol) }
            openRoot(Root.Device)
        }
    }

    /** Opens [item], a comic or a page of the current folder, in the reader. */
    fun open(item: Item) {
        val current = state.value
        if (current.opening) return
        val target = target(current, item) ?: return
        // The reader sorts a folder's pages the same way the listing does
        val page = current.items.filter { it.image }.indexOf(item).takeIf { item.image && it >= 0 }
        mutableState.update { it.copy(opening = true) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val sManga = SManga.create().apply {
                    url = target.mangaUrl
                    title = target.title
                }
                val manga = networkToLocalManga(sManga.toDomainManga(LocalSource.ID))
                val coverFile = LocalBook.coverFile(context, manga.url)
                val firstPage = target.cover
                val newCover = firstPage != null && !coverFile.exists()
                if (newCover) saveCover(coverFile, firstPage)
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
                logcat(LogPriority.ERROR, e) { "Couldn't open ${item.name}" }
                eventChannel.send(Event.OpenError(item.name))
            } finally {
                mutableState.update { it.copy(opening = false) }
            }
        }
    }

    /** A folder outside the local source folder gets the first page it was opened on as its cover. */
    private suspend fun saveCover(file: File, firstPage: suspend () -> InputStream) {
        try {
            file.parentFile?.mkdirs()
            firstPage().use { input -> file.outputStream().use { input.copyTo(it) } }
        } catch (e: CancellationException) {
            // A cover cut short would be kept, as one is only saved when there's none
            file.delete()
            throw e
        } catch (e: Exception) {
            file.delete()
            logcat(LogPriority.WARN, e) { "No cover for $file" }
        }
    }

    private fun target(state: State, item: Item): Target? {
        val folder = state.path.last()
        val names = state.path.drop(1).map { it.name }
        val chapterName = if (item.image) folder.name else item.name.substringBeforeLast('.')
        val root = state.root
        if (root is Root.Share) {
            val connection = state.connections[root.protocol] ?: return null
            val mangaUrl = remoteComics.bookUrl(connection, names, directory = true)
            val chapterUrl = if (item.image) mangaUrl else remoteComics.bookUrl(connection, names + item.name, false)
            val cover = if (item.image) RemoteThumbnail(mangaUrl, folder.name, true, modified = 0) else item.thumbnail as RemoteThumbnail
            return Target(mangaUrl, folder.name, chapterUrl, chapterName) { cover.firstPage(remoteComics) }
        }
        if (state.localSourceRoot) {
            // The local source reads a series folder's archives and page folders as its chapters
            if (!item.image && names.isNotEmpty()) {
                val series = names.joinToString("/")
                return Target(series, names.last(), "$series/${item.name}", chapterName, cover = null)
            }
            if (item.image && names.size >= 2) {
                val series = names.dropLast(1).joinToString("/")
                return Target(series, names[names.size - 2], names.joinToString("/"), chapterName, cover = null)
            }
        }
        val mangaUrl = LocalBook.FILE_PREFIX + folder.uri
        val chapterUrl = if (item.image) mangaUrl else LocalBook.FILE_PREFIX + item.uri
        val cover = if (item.image) FileThumbnail(folder.uri!!, folder.name, true, modified = 0) else item.thumbnail as FileThumbnail
        return Target(mangaUrl, folder.name, chapterUrl, chapterName) { cover.firstPage(context) }
    }

    private class Target(
        val mangaUrl: String,
        val title: String,
        val chapterUrl: String,
        val chapterName: String,
        /** Null inside the local source folder, which finds its own cover. */
        val cover: (suspend () -> InputStream)?,
    )

    sealed interface Root {
        data object Device : Root
        data class Share(val protocol: RemoteComicProtocol) : Root
    }

    /** [uri] is set on this device; a share's folders are named by the path. */
    data class Folder(val name: String, val uri: Uri?)

    /** [thumbnail] is the image model of its first page. */
    data class Item(val name: String, val directory: Boolean, val image: Boolean, val thumbnail: Any, val uri: Uri?)

    data class State(
        val root: Root = Root.Device,
        val path: List<Folder> = emptyList(),
        val localSourceRoot: Boolean = true,
        val items: List<Item> = emptyList(),
        val loading: Boolean = true,
        val error: Boolean = false,
        val opening: Boolean = false,
        val connecting: Boolean = false,
        /** The saved share of each protocol. */
        val connections: Map<RemoteComicProtocol, RemoteComicConnection> = emptyMap(),
    ) {
        val remotePath: List<String> get() = path.drop(1).map { it.name }
    }

    sealed interface Event {
        data class Read(val mangaId: Long, val chapterId: Long, val page: Int?) : Event
        data class OpenError(val name: String) : Event
        data object InvalidAddress : Event
        data object Connected : Event
        data class ConnectionError(val message: String) : Event
    }
}
