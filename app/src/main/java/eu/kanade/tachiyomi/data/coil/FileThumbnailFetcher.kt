package eu.kanade.tachiyomi.data.coil

import android.content.Context
import android.net.Uri
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mihon.core.archive.EpubReader
import mihon.core.archive.archiveReader
import okio.Buffer
import okio.source
import tachiyomi.source.local.io.LocalBook
import tachiyomi.source.local.io.LocalBrowserFiles
import java.io.IOException
import java.io.InputStream

/**
 * Tanukiyomi-specific file
 * The first page of a comic in the Files tab: an image itself, the first image of a folder, or of an archive.
 */
data class FileThumbnail(val uri: Uri, val name: String, val directory: Boolean)

class FileThumbnailFetcher(
    private val context: Context,
    private val data: FileThumbnail,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult = withContext(Dispatchers.IO) {
        val bytes = Buffer()
        data.firstPage(context).use { bytes.writeAll(it.source()) }
        SourceFetchResult(
            source = ImageSource(source = bytes, fileSystem = options.fileSystem),
            mimeType = null,
            dataSource = DataSource.DISK,
        )
    }

    class Factory(private val context: Context) : Fetcher.Factory<FileThumbnail> {
        override fun create(data: FileThumbnail, options: Options, imageLoader: ImageLoader): Fetcher =
            FileThumbnailFetcher(context, data, options)
    }

    class Key : Keyer<FileThumbnail> {
        override fun key(data: FileThumbnail, options: Options): String = data.uri.toString()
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
        page?.use { it.readBytes() }?.inputStream() ?: throw IOException("No pages in $name")
    }
}

private fun Context.open(uri: Uri): InputStream =
    contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
