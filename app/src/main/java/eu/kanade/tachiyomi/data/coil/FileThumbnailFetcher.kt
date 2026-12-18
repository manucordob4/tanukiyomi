package eu.kanade.tachiyomi.data.coil

import android.content.Context
import android.net.Uri
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.core.archive.EpubReader
import mihon.core.archive.archiveReader
import okio.Buffer
import okio.source
import tachiyomi.core.common.util.system.logcat
import tachiyomi.source.local.io.CstrArchive
import tachiyomi.source.local.io.LocalBook
import tachiyomi.source.local.io.LocalBrowserFiles
import tachiyomi.source.local.io.RangeZip
import tachiyomi.source.local.io.RemoteComicLibrary
import tachiyomi.source.local.io.openCstr
import java.io.IOException
import java.io.InputStream

/**
 * Tanukiyomi-specific file
 * The first page of a comic in the Files tab: an image itself, the first image of a folder, or of an archive,
 * or a CSTR archive's cover.
 */
data class FileThumbnail(val uri: Uri, val name: String, val directory: Boolean, val modified: Long)

class FileThumbnailFetcher(
    private val context: Context,
    private val data: FileThumbnail,
    private val options: Options,
    private val imageLoader: ImageLoader,
) : Fetcher {

    override suspend fun fetch(): FetchResult = withContext(Dispatchers.IO) {
        val readPage = suspend { data.firstPage(context).use { it.readPage() } }
        // Kept on disk, as finding the page means opening the whole archive. A file without a modified time, or a
        // folder, whose time stays when a page in it is replaced, can't be told from its changed self, so those
        // are read every time
        if (data.modified == 0L || data.directory) {
            return@withContext SourceFetchResult(
                source = ImageSource(source = readPage(), fileSystem = options.fileSystem),
                mimeType = null,
                dataSource = DataSource.DISK,
            )
        }
        val diskCacheKey = options.diskCacheKey ?: Key().key(data, options)
        cachedPage(imageLoader, options, diskCacheKey, data.name, DataSource.DISK, readPage)
    }

    class Factory(private val context: Context) : Fetcher.Factory<FileThumbnail> {
        override fun create(data: FileThumbnail, options: Options, imageLoader: ImageLoader): Fetcher =
            FileThumbnailFetcher(context, data, options, imageLoader)
    }

    class Key : Keyer<FileThumbnail> {
        override fun key(data: FileThumbnail, options: Options): String = "${data.uri}#${data.modified}"
    }
}

/** Reads this comic's first page; the caller closes the stream. */
suspend fun FileThumbnail.firstPage(context: Context): InputStream = withContext(Dispatchers.IO) {
    if (directory) {
        val first = LocalBrowserFiles(context).list(uri).firstOrNull { it.image }
            ?: throw IOException("No pages in $name")
        return@withContext context.open(first.uri)
    }
    if (LocalBook.isImageName(name)) return@withContext context.open(uri)

    val file = UniFile.fromUri(context, uri) ?: throw IOException("Cannot open $name")
    if (CstrArchive.isCstrName(name)) {
        return@withContext file.openCstr(context).use { CstrArchive.open(it.channel).cover() }.inputStream()
    }
    file.archiveReader(context, null).use { reader ->
        val page = if (name.endsWith(".epub", ignoreCase = true)) {
            val epub = EpubReader(reader)
            epub.getImagesFromPages().firstOrNull()?.let { epub.getInputStream(it) }
        } else {
            reader.useEntries { entries ->
                entries.filter { it.isFile && LocalBook.isImageName(it.name) }
                    .map { it.name }
                    .minWithOrNull { first, second -> first.compareToCaseInsensitiveNaturalOrder(second) }
            }?.let { reader.getInputStream(it) }
        }
        // The archive is unmapped when its reader closes, so the page is read out before that
        page?.use { it.readPage() }?.inputStream() ?: throw IOException("No pages in $name")
    }
}

private fun Context.open(uri: Uri): InputStream =
    contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")

/** Reads a page into memory, refusing one too large to be worth a thumbnail. */
private fun InputStream.readPage(): Buffer {
    val bytes = Buffer()
    val source = source()
    while (source.read(bytes, 64 * 1024) != -1L) {
        if (bytes.size > MAX_PAGE_SIZE) throw IOException("Page too large for a thumbnail")
    }
    return bytes
}

private const val MAX_PAGE_SIZE = 64L * 1024 * 1024

/** A comic on a share, by its [RemoteComicLibrary.bookUrl]. */
data class RemoteThumbnail(val url: String, val name: String, val directory: Boolean, val modified: Long)

/** Reads this comic's first page over the network, fetching only that page of a ZIP or the cover of a CSTR. */
suspend fun RemoteThumbnail.firstPage(library: RemoteComicLibrary): InputStream = withContext(Dispatchers.IO) {
    val book = library.resolve(url) ?: throw IOException("No connection for $name")
    when {
        directory -> {
            val first = book.entries().firstOrNull { it.image } ?: throw IOException("No pages in $name")
            book.open(first.name)
        }
        LocalBook.isImageName(name) -> book.open()
        name.substringAfterLast('.').lowercase() in setOf("cbz", "zip") -> book.openArchive(keepOpen = false).use { source ->
            val zip = RangeZip(source::read, source.size)
            val first = zip.entries
                .filter { LocalBook.isImageName(it.name) }
                .minWithOrNull { first, second -> first.name.compareToCaseInsensitiveNaturalOrder(second.name) }
                ?: throw IOException("No pages in $name")
            zip.bytes(first).inputStream()
        }
        CstrArchive.isCstrName(name) -> book.openArchive(keepOpen = false).use { source ->
            CstrArchive(source::read, source.size).cover().inputStream()
        }
        else -> throw IOException("No thumbnail for $name")
    }
}

class RemoteThumbnailFetcher(
    private val library: Lazy<RemoteComicLibrary>,
    private val data: RemoteThumbnail,
    private val options: Options,
    private val imageLoader: ImageLoader,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        // Kept on disk, as fetching a page again goes over the network
        val diskCacheKey = options.diskCacheKey ?: Key().key(data, options)
        return cachedPage(imageLoader, options, diskCacheKey, data.name, DataSource.NETWORK) {
            data.firstPage(library.value).use { it.readPage() }
        }
    }

    class Factory(private val library: Lazy<RemoteComicLibrary>) : Fetcher.Factory<RemoteThumbnail> {
        override fun create(data: RemoteThumbnail, options: Options, imageLoader: ImageLoader): Fetcher =
            RemoteThumbnailFetcher(library, data, options, imageLoader)
    }

    class Key : Keyer<RemoteThumbnail> {
        override fun key(data: RemoteThumbnail, options: Options): String = "${data.url}#${data.modified}"
    }
}

/** Serves a thumbnail's page from the image loader's disk cache, reading it with [readPage] and storing it on a miss. */
private suspend fun Fetcher.cachedPage(
    imageLoader: ImageLoader,
    options: Options,
    diskCacheKey: String,
    name: String,
    readSource: DataSource,
    readPage: suspend () -> Buffer,
): FetchResult {
    val diskCache = imageLoader.diskCache
    fun DiskCache.Snapshot.toResult(cache: DiskCache, dataSource: DataSource) = SourceFetchResult(
        source = ImageSource(file = data, fileSystem = cache.fileSystem, diskCacheKey = diskCacheKey, closeable = this),
        mimeType = null,
        dataSource = dataSource,
    )
    if (options.diskCachePolicy.readEnabled) {
        diskCache?.openSnapshot(diskCacheKey)?.let { return it.toResult(diskCache, DataSource.DISK) }
    }
    val bytes = readPage()
    if (options.diskCachePolicy.writeEnabled) {
        diskCache?.openEditor(diskCacheKey)?.let { editor ->
            try {
                diskCache.fileSystem.write(editor.data) { writeAll(bytes.copy()) }
                editor.commitAndOpenSnapshot()?.let { return it.toResult(diskCache, readSource) }
            } catch (e: Exception) {
                runCatching { editor.abort() }
                logcat(LogPriority.WARN, e) { "Couldn't cache the thumbnail of $name" }
            }
        }
    }
    return SourceFetchResult(
        source = ImageSource(source = bytes, fileSystem = options.fileSystem),
        mimeType = null,
        dataSource = readSource,
    )
}
