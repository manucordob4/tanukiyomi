package eu.kanade.tachiyomi.ui.browse.source.browse

import android.content.Context
import exh.metadata.metadata.RaisedSearchMetadata
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.repository.SourcePagingSource
import java.io.File

/**
 * Tanukiyomi-specific file
 *
 * A source's list as it was loaded, kept in a file so it can be browsed again without asking the source. A file and
 * not a preference: a list can hold hundreds of entries.
 */
@Serializable
data class BrowseSnapshot(
    val savedAt: Long,
    val entries: List<Entry>,
) {
    @Serializable
    data class Entry(val url: String, val title: String, val thumbnailUrl: String?)
}

class BrowseSnapshotStore(context: Context) {

    private val directory = File(context.filesDir, "browse_snapshots")

    private fun file(sourceId: Long) = File(directory, "$sourceId.json")

    fun exists(sourceId: Long): Boolean = file(sourceId).exists()

    fun save(sourceId: Long, manga: List<Manga>) {
        val entries = manga
            .distinctBy { it.url }
            .map { BrowseSnapshot.Entry(url = it.url, title = it.ogTitle, thumbnailUrl = it.ogThumbnailUrl) }
        file(sourceId).writeAtomically(Json.encodeToString(BrowseSnapshot(System.currentTimeMillis(), entries)))
    }

    fun load(sourceId: Long): BrowseSnapshot? {
        val file = file(sourceId)
        if (!file.exists()) return null
        return runCatching { Json.decodeFromString<BrowseSnapshot>(file.readText()) }.getOrNull()
    }

    private fun anchorFile(sourceId: Long) = File(directory, "$sourceId.anchor")

    /** The URL of the entry marked as read up to, in the source's Latest list. */
    fun anchor(sourceId: Long): String? = anchorFile(sourceId).takeIf { it.exists() }?.readText()?.ifEmpty { null }

    fun setAnchor(sourceId: Long, url: String) {
        anchorFile(sourceId).writeAtomically(url)
    }

    private val crawlFile = File(directory, "anchor_crawl.json")

    /** The Latest list being loaded down to its anchor, and the page to load next; one source at a time. */
    fun crawl(): AnchorCrawl? =
        runCatching { Json.decodeFromString<AnchorCrawl>(crawlFile.readText()) }.getOrNull()

    fun setCrawl(crawl: AnchorCrawl?) {
        if (crawl == null) {
            crawlFile.delete()
        } else {
            crawlFile.writeAtomically(Json.encodeToString(crawl))
        }
    }

    /** Replaces the file whole, so the list being read while the crawl saves it is never half written. */
    private fun File.writeAtomically(text: String) {
        directory.mkdirs()
        val temp = File(directory, "$name.tmp")
        temp.writeText(text)
        if (!temp.renameTo(this)) {
            temp.delete()
            error("Couldn't save $name")
        }
    }
}

@Serializable
data class AnchorCrawl(val sourceId: Long, val nextPage: Int)

/**
 * Lists a saved [BrowseSnapshot] a page at a time, through the library's copies of its entries. Keys are 1-based pages
 * of the file as it was when the first one loaded, so a crawl saving it meanwhile doesn't shift them.
 */
class BrowseSnapshotPagingSource(
    private val sourceId: Long,
    private val store: BrowseSnapshotStore,
    private val networkToLocalManga: NetworkToLocalManga,
) : SourcePagingSource() {

    private var snapshot: BrowseSnapshot? = null

    override fun getRefreshKey(state: androidx.paging.PagingState<Long, Pair<Manga, RaisedSearchMetadata?>>) = null

    override suspend fun load(params: LoadParams<Long>): LoadResult<Long, Pair<Manga, RaisedSearchMetadata?>> {
        val snapshot = snapshot ?: store.load(sourceId)?.also { snapshot = it }
            ?: return LoadResult.Error(NoSuchElementException())
        val page = (params.key ?: 1L).coerceAtLeast(1L)
        val (entries, hasNext) = snapshot.entries.pageOf(page)
        val manga = entries.map { entry ->
            Manga.create().copy(
                url = entry.url,
                ogTitle = entry.title,
                ogThumbnailUrl = entry.thumbnailUrl,
                source = sourceId,
            )
        }
        val local = networkToLocalManga(manga)
        return LoadResult.Page(
            data = local.map { it to null },
            prevKey = (page - 1).takeIf { it >= 1 },
            nextKey = (page + 1).takeIf { hasNext },
        )
    }
}

/** The entries of 1-based [page], and whether any come after it. */
internal fun <T> List<T>.pageOf(page: Long): Pair<List<T>, Boolean> {
    val from = ((page - 1) * SNAPSHOT_PAGE_SIZE).coerceAtMost(size.toLong()).toInt()
    val to = (from + SNAPSHOT_PAGE_SIZE).coerceAtMost(size)
    return subList(from, to) to (to < size)
}

private const val SNAPSHOT_PAGE_SIZE = 100
