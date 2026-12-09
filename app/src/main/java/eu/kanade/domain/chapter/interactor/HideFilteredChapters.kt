package eu.kanade.domain.chapter.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.chapter.model.applyFilters
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import exh.source.MERGED_SOURCE_ID
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.ChapterViewFilter
import tachiyomi.domain.manga.interactor.GetMergedMangaById
import tachiyomi.domain.manga.model.Manga

/**
 * Tanukiyomi-specific file
 * Hides the chapters that the manga screen's filters hide when the reader skips filtered chapters, so resuming
 * from History, Home or the Library doesn't open a chapter the user filtered out.
 */
@Inject
class HideFilteredChapters(
    private val readerPreferences: ReaderPreferences,
    private val basePreferences: BasePreferences,
    private val downloadManager: DownloadManager,
    private val getMergedMangaById: GetMergedMangaById,
) : ChapterViewFilter {

    /** For picking chapters to download, where the downloaded filter would hide exactly those chapters. */
    val forDownloads = ChapterViewFilter { manga, chapters ->
        val flagsWithoutDownloaded = manga.chapterFlags and Manga.CHAPTER_DOWNLOADED_MASK.inv()
        filter(manga.copy(chapterFlags = flagsWithoutDownloaded), chapters, downloadedOnly = false)
    }

    override suspend fun filter(manga: Manga, chapters: List<Chapter>): List<Chapter> {
        return filter(manga, chapters, basePreferences.downloadedOnly.get())
    }

    private suspend fun filter(manga: Manga, chapters: List<Chapter>, downloadedOnly: Boolean): List<Chapter> {
        if (!readerPreferences.skipFiltered.get()) return chapters
        val mergedManga = if (manga.source == MERGED_SOURCE_ID) {
            getMergedMangaById.await(manga.id).associateBy { it.id }
        } else {
            emptyMap()
        }
        return chapters.applyFilters(manga, downloadedOnly, downloadManager, mergedManga)
    }
}
