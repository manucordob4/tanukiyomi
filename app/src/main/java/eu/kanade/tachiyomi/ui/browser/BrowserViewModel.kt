package eu.kanade.tachiyomi.ui.browser

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.util.storage.DiskUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import logcat.LogPriority
import mihon.core.archive.ZipWriter
import mihon.domain.manga.model.toDomainManga
import mihon.domain.source.interactor.UpdateMangaFromRemote
import okhttp3.Headers.Companion.toHeaders
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.source.local.LocalSource
import java.util.Base64

/**
 * Tanukiyomi-specific file
 * Saves the images a web page shows, at their original size, as a chapter of the local source.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class BrowserViewModel(
    private val context: Context,
    private val network: NetworkHelper,
    private val storageManager: StorageManager,
    private val networkToLocalManga: NetworkToLocalManga,
    private val updateMangaFromRemote: UpdateMangaFromRemote,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutableState = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState.asStateFlow()

    private val eventChannel = Channel<Event>()
    val events = eventChannel.receiveAsFlow()

    /** Takes what [COLLECT_IMAGES] found on the page, as the WebView returns it: a JSON string, quoted. */
    fun review(result: String, userAgent: String) {
        val page = try {
            json.decodeFromString<PageImages>(json.decodeFromString<String>(result))
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Couldn't read the page's images" }
            null
        }
        val images = page?.images.orEmpty().map { it.src }.filter(::isImageUrl)
        if (page == null || images.isEmpty()) {
            viewModelScope.launch { eventChannel.send(Event.NoImages) }
            return
        }
        val (series, chapter) = guessTitles(page.title)
        mutableState.update {
            it.copy(
                review = Review(
                    pageUrl = page.url,
                    userAgent = userAgent,
                    images = images,
                    selected = images.indices.toSet(),
                    series = series,
                    chapter = chapter,
                ),
            )
        }
    }

    fun toggle(index: Int) = updateReview {
        it.copy(selected = if (index in it.selected) it.selected - index else it.selected + index)
    }

    fun setSeries(series: String) = updateReview { it.copy(series = series) }

    fun setChapter(chapter: String) = updateReview { it.copy(chapter = chapter) }

    fun dismissReview() = mutableState.update { if (it.saving == null) it.copy(review = null) else it }

    private fun updateReview(block: (Review) -> Review) =
        mutableState.update { state -> state.copy(review = state.review?.let(block)) }

    fun save() {
        val review = state.value.review ?: return
        if (state.value.saving != null || review.series.isBlank() || review.chapter.isBlank()) return
        val images = review.images.filterIndexed { index, _ -> index in review.selected }
        if (images.isEmpty()) return
        mutableState.update { it.copy(saving = 0 to images.size) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val root = storageManager.getLocalSourceDirectory() ?: run {
                    eventChannel.send(Event.NoStorage)
                    return@launch
                }
                val seriesName = DiskUtil.buildValidFilename(review.series.trim())
                val seriesDir = root.findFile(seriesName) ?: root.createDirectory(seriesName)
                    ?: error("Couldn't create $seriesName")
                val chapterName = DiskUtil.buildValidFilename(review.chapter.trim())
                // Written under a temporary name, so a failed save never shows up as a short chapter
                val partial = seriesDir.createFile("$chapterName.cbz.part") ?: error("Couldn't create $chapterName")
                try {
                    ZipWriter(context, partial).use { zip ->
                        images.forEachIndexed { index, url ->
                            val bytes = download(url, review)
                            val type = ImageUtil.findImageType { bytes.inputStream() }
                                ?: error("Page ${index + 1} isn't an image")
                            zip.write(bytes, "%03d.%s".format(index + 1, type.extension))
                            mutableState.update { it.copy(saving = index + 1 to images.size) }
                        }
                    }
                    // The chapter it replaces stays until the new one has its name
                    val previous = seriesDir.findFile("$chapterName.cbz")
                    if (previous != null) {
                        seriesDir.findFile("$chapterName.cbz.old")?.delete()
                        if (!previous.renameTo("$chapterName.cbz.old")) error("Couldn't replace $chapterName.cbz")
                    }
                    if (!partial.renameTo("$chapterName.cbz")) {
                        seriesDir.findFile("$chapterName.cbz.old")?.renameTo("$chapterName.cbz")
                        error("Couldn't name $chapterName.cbz")
                    }
                    seriesDir.findFile("$chapterName.cbz.old")?.delete()
                } catch (e: Throwable) {
                    partial.delete()
                    throw e
                }

                val sManga = SManga.create().apply {
                    url = seriesName
                    title = review.series.trim()
                }
                val manga = networkToLocalManga(sManga.toDomainManga(LocalSource.ID))
                updateMangaFromRemote(manga, updateDetails = true, updateChapters = true).getOrThrow()
                mutableState.update { it.copy(review = null) }
                eventChannel.send(Event.Saved(manga.id))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Couldn't save the page as a chapter" }
                eventChannel.send(Event.SaveError(e.message ?: e.javaClass.simpleName))
            } finally {
                mutableState.update { it.copy(saving = null) }
            }
        }
    }

    private suspend fun download(url: String, review: Review): ByteArray {
        if (!isWebUrl(url)) return decodeDataImage(url)
        // The client shares the WebView's cookies
        val headers = imageHeaders(review.pageUrl, review.userAgent, url).toHeaders()
        return network.client.newCall(GET(url, headers)).awaitSuccess().use { response ->
            val source = response.body.source()
            if (source.request(MAX_IMAGE_BYTES + 1)) error("Page over ${MAX_IMAGE_BYTES shr 20} MB: $url")
            source.buffer.readByteArray()
        }
    }

    @Serializable
    private class PageImages(val title: String = "", val url: String, val images: List<PageImage>)

    @Serializable
    private class PageImage(val src: String)

    data class Review(
        val pageUrl: String,
        val userAgent: String,
        val images: List<String>,
        val selected: Set<Int>,
        val series: String,
        val chapter: String,
    )

    data class State(
        val review: Review? = null,
        /** Pages saved and pages to save, while saving. */
        val saving: Pair<Int, Int>? = null,
    )

    sealed interface Event {
        data object NoImages : Event
        data object NoStorage : Event
        data class Saved(val mangaId: Long) : Event
        data class SaveError(val message: String) : Event
    }

    companion object {
        private const val MAX_IMAGE_BYTES = 64L shl 20

        private val dataImagePrefix = Regex("""^data:image/[\w.+-]+;base64,""", RegexOption.IGNORE_CASE)

        private val chapterInTitle = Regex(
            """^(.*?)[\s\-–|:]*\b(chapter|chap\.?|ch\.?|cap[ií]tulo|cap\.?|episode|ep\.?)\s*([\d.]+)""",
            RegexOption.IGNORE_CASE,
        )

        /** Whether the browser may open [url]: web pages only, never apps, files or scripts. */
        internal fun isWebUrl(url: String): Boolean =
            url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

        /** Whether [url] is an image the browser may save: from the web or inline as base64. */
        internal fun isImageUrl(url: String): Boolean = isWebUrl(url) || dataImagePrefix.containsMatchIn(url)

        /** The bytes of a `data:image/...;base64,` address; throws on anything else. */
        internal fun decodeDataImage(url: String): ByteArray {
            val prefix = requireNotNull(dataImagePrefix.find(url)) { "Not a base64 image" }
            return Base64.getDecoder().decode(url.substring(prefix.range.last + 1))
        }

        /** The headers a browser would send for one of the page's images. */
        internal fun imageHeaders(pageUrl: String, userAgent: String, imageUrl: String): Map<String, String> =
            buildMap {
                referer(pageUrl, imageUrl)?.let { put("Referer", it) }
                // OkHttp rejects header values outside printable ASCII
                if (userAgent.all { it in ' '..'~' }) put("User-Agent", userAgent)
            }

        /** Like browsers' default referrer policy: other origins only learn the page's origin. */
        private fun referer(pageUrl: String, imageUrl: String): String? {
            val page = pageUrl.toHttpUrlOrNull()?.newBuilder()?.username("")?.password("")?.fragment(null)?.build()
                ?: return null
            val image = imageUrl.toHttpUrlOrNull() ?: return null
            if (page.isHttps && !image.isHttps) return null
            val sameOrigin = page.scheme == image.scheme && page.host == image.host && page.port == image.port
            return if (sameOrigin) page.toString() else page.resolve("/").toString()
        }

        /** An address as typed: a bare host gets https, anything else that isn't a web address is searched for. */
        internal fun toUrl(input: String): String {
            val text = input.trim()
            return when {
                isWebUrl(text) -> text
                ' ' !in text && '.' in text && "://" !in text -> "https://$text"
                else -> "https://duckduckgo.com/?q=" + java.net.URLEncoder.encode(text, "UTF-8")
            }
        }

        /** Splits a page title like "One Piece Chapter 1100 - Site" into a series and a chapter. */
        internal fun guessTitles(title: String): Pair<String, String> {
            val match = chapterInTitle.find(title)
            if (match != null && match.groupValues[1].isNotBlank()) {
                return match.groupValues[1].trim() to "${match.groupValues[2].trim()} ${match.groupValues[3]}"
            }
            return title.substringBefore(" - ").substringBefore(" | ").trim() to "Chapter 1"
        }

        /**
         * Lists the page's images in document order, at least 300 px on each side once loaded, as JSON. Lazy
         * images are read from their usual data attributes; those that haven't loaded yet are kept, for the
         * review to sort out.
         */
        const val COLLECT_IMAGES = """
            (function () {
              var seen = {}, images = [];
              var nodes = document.querySelectorAll('img');
              for (var i = 0; i < nodes.length; i++) {
                var img = nodes[i];
                var lazy = img.getAttribute('data-src') || img.getAttribute('data-original') ||
                  img.getAttribute('data-lazy-src') || img.getAttribute('data-url');
                var src = img.currentSrc || img.src || '';
                if (lazy && (!src || src.indexOf('data:') === 0)) src = lazy;
                if (!src || src.indexOf('blob:') === 0) continue;
                try { src = new URL(src, location.href).href; } catch (e) { continue; }
                if (seen[src]) continue;
                if (img.complete && img.naturalWidth > 0 && (img.naturalWidth < 300 || img.naturalHeight < 300)) continue;
                seen[src] = true;
                images.push({ src: src });
              }
              return JSON.stringify({ title: document.title, url: location.href, images: images });
            })()
        """
    }
}
