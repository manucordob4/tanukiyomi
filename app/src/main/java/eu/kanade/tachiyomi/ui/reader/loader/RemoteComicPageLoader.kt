package eu.kanade.tachiyomi.ui.reader.loader

import android.content.Context
import android.os.ParcelFileDescriptor
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import logcat.LogPriority
import mihon.core.archive.ArchiveReader
import mihon.core.archive.EpubReader
import tachiyomi.core.common.util.system.logcat
import tachiyomi.source.local.io.CstrArchive
import tachiyomi.source.local.io.LocalBook
import tachiyomi.source.local.io.RangeZip
import tachiyomi.source.local.io.RemoteArchiveSource
import tachiyomi.source.local.io.RemoteComicBook
import tachiyomi.source.local.io.RemoteRangeUnsupportedException
import java.io.File
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Tanukiyomi-specific file
 * Reads a comic on a WebDAV or SMB share. Pages of a folder, and of a ZIP read by byte ranges, are fetched as
 * they're needed, a few ahead, into a folder of their own; other formats are downloaded whole first.
 */
internal class RemoteComicPageLoader(
    private val book: RemoteComicBook,
    private val context: Context,
    private val readerPreferences: ReaderPreferences,
) : PageLoader() {

    override var isLocal: Boolean = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pagesDir = File(context.cacheDir, "files_remote_pages/${System.nanoTime()}").apply { mkdirs() }
    private val fetches = ConcurrentHashMap<Int, Deferred<File>>()

    private var archive: RemoteArchiveSource? = null
    private var download: File? = null
    private var delegate: PageLoader? = null

    /** Fetches each page's bytes; set by [getPages]. */
    private var fetchers: List<() -> InputStream> = emptyList()

    override suspend fun getPages(): List<ReaderPage> {
        if (book.directory) {
            val images = book.entries().filter { it.image }
            fetchers = images.map { entry -> { book.open(entry.name) } }
        } else if (book.name.substringAfterLast('.').lowercase() in rangeFormats) {
            val source = try {
                book.openArchive()
            } catch (e: RemoteRangeUnsupportedException) {
                return downloadedPages()
            }
            archive = source
            try {
                fetchers = zipFetchers(source)
            } catch (e: RangeZip.UnsupportedZipException) {
                source.close()
                archive = null
                return downloadedPages()
            }
        } else {
            return downloadedPages()
        }
        return List(fetchers.size) { ReaderPage(it) }
    }

    private suspend fun zipFetchers(source: RemoteArchiveSource): List<() -> InputStream> {
        val zip = RangeZip(source::read, source.size)
        val images = runInterruptible { zip.entries }
            .filter { !it.name.endsWith('/') && LocalBook.isImageName(it.name) }
            .sortedWith { first, second -> first.name.compareToCaseInsensitiveNaturalOrder(second.name) }
        // Range reads share the archive session, so they go one at a time
        val lock = Any()
        return images.map { entry -> { synchronized(lock) { zip.bytes(entry) }.inputStream() } }
    }

    private suspend fun downloadedPages(): List<ReaderPage> {
        val file = book.download().also { download = it }
        if (CstrArchive.isCstrName(file.name)) {
            return CstrPageLoader(file.inputStream()).also { delegate = it }.getPages()
        }
        // The reader maps the file, so the descriptor can close straight away
        val reader = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { ArchiveReader(it, null) }
        val loader = if (file.extension.equals("epub", true)) {
            EpubPageLoader(EpubReader(reader))
        } else {
            ArchivePageLoader(reader, context, readerPreferences)
        }
        delegate = loader
        return loader.getPages()
    }

    override suspend fun loadPage(page: ReaderPage) {
        delegate?.let { return it.loadPage(page) }
        fetch(page)
        // Reading on, the next pages are likely wanted soon
        val pages = page.chapter.pages.orEmpty()
        for (next in pages.drop(page.index + 1).take(PRELOAD)) {
            scope.launch { fetch(next) }
        }
    }

    private suspend fun fetch(page: ReaderPage) {
        if (page.status == Page.State.Ready) return
        page.status = Page.State.DownloadImage
        try {
            val file = fetches.computeIfAbsent(page.index) {
                scope.async {
                    val file = File(pagesDir, page.index.toString())
                    runInterruptible { fetchers[page.index]().use { input -> file.outputStream().use(input::copyTo) } }
                    file
                }
            }.await()
            page.stream = { file.inputStream() }
            page.status = Page.State.Ready
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fetches.remove(page.index)
            page.status = Page.State.Error(e)
        }
    }

    override fun retryPage(page: ReaderPage) {
        delegate?.let { return it.retryPage(page) }
        page.status = Page.State.Queue
        scope.launch { fetch(page) }
    }

    override fun recycle() {
        super.recycle()
        scope.cancel()
        // Recycling runs on the main thread, and closing an SMB session talks to the server
        archive?.let { source ->
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    source.close()
                } catch (e: Exception) {
                    logcat(LogPriority.WARN, e) { "Couldn't close ${book.name}" }
                }
            }
        }
        delegate?.recycle()
        download?.delete()
        pagesDir.deleteRecursively()
    }

    private companion object {
        const val PRELOAD = 4

        /** Formats [RangeZip] reads; EPUB is a ZIP too, but its page order is in its package document. */
        val rangeFormats = setOf("cbz", "zip")
    }
}
