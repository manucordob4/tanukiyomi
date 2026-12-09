package tachiyomi.domain.history.interactor

import dev.zacsweers.metro.Inject
import exh.source.MERGED_SOURCE_ID
import exh.source.isEhBasedManga
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.GetMergedChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.service.getChapterSort
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import kotlin.math.max

@Inject
class GetNextChapters(
    private val getChaptersByMangaId: GetChaptersByMangaId,
    // SY -->
    private val getMergedChaptersByMangaId: GetMergedChaptersByMangaId,
    // SY <--
    private val getManga: GetManga,
    private val historyRepository: HistoryRepository,
    // TNK -->
    private val libraryPreferences: LibraryPreferences,
    // TNK <--
) {

    suspend fun await(
        onlyUnread: Boolean = true,
        // TNK -->
        chapterFilter: ChapterViewFilter? = null,
        // TNK <--
    ): List<Chapter> {
        val history = historyRepository.getLastHistory() ?: return emptyList()
        return await(history.mangaId, history.chapterId, onlyUnread, /* TNK --> */ chapterFilter /* TNK <-- */)
    }

    suspend fun await(
        mangaId: Long,
        onlyUnread: Boolean = true,
        // TNK -->
        chapterFilter: ChapterViewFilter? = null,
        // TNK <--
    ): List<Chapter> {
        val manga = getManga.await(mangaId) ?: return emptyList()
        // TNK -->
        return chaptersFor(manga, onlyUnread).let { chapters ->
            if (chapterFilter != null) chapters.filterVisible(manga, chapterFilter, onlyUnread) else chapters
        }
        // TNK <--
    }

    private suspend fun chaptersFor(manga: Manga, onlyUnread: Boolean): List<Chapter> {
        // SY -->
        if (manga.source == MERGED_SOURCE_ID) {
            val chapters = getMergedChaptersByMangaId.await(manga.id, applyScanlatorFilter = true)
                .sortedWith(getChapterSort(manga, sortDescending = false))

            return if (onlyUnread) {
                chapters.filterNot { it.read }
            } else {
                chapters
            }
        }
        if (manga.isEhBasedManga()) {
            val chapters = getChaptersByMangaId.await(manga.id, applyScanlatorFilter = true)
                .sortedWith(getChapterSort(manga, sortDescending = false))

            return if (onlyUnread) {
                chapters.takeLast(1).takeUnless { it.firstOrNull()?.read == true }.orEmpty()
            } else {
                chapters
            }
        }
        // SY <--

        val chapters = getChaptersByMangaId.await(manga.id, applyScanlatorFilter = true)
            .sortedWith(getChapterSort(manga, sortDescending = false))

        return if (onlyUnread) {
            chapters.filterNot { it.read }
        } else {
            chapters
        }
    }

    suspend fun await(
        mangaId: Long,
        fromChapterId: Long,
        onlyUnread: Boolean = true,
        // TNK -->
        chapterFilter: ChapterViewFilter? = null,
        // TNK <--
    ): List<Chapter> {
        val manga = getManga.await(mangaId) ?: return emptyList()
        val chapters = chaptersFor(manga, onlyUnread)
        val filtered = when {
            // TNK -->
            !onlyUnread && libraryPreferences.resumeFromFurthestRead.get() -> chapters.afterFurthestRead()
            // TNK <--
            else -> {
                val currChapterIndex = chapters.indexOfFirst { it.id == fromChapterId }
                val nextChapters = chapters.subList(max(0, currChapterIndex), chapters.size)

                if (onlyUnread) {
                    nextChapters
                } else {
                    // The "next chapter" is either:
                    // - The current chapter if it isn't completely read
                    // - The chapters after the current chapter if the current one is completely read
                    val fromChapter = chapters.getOrNull(currChapterIndex)
                    if (fromChapter != null && !fromChapter.read) {
                        nextChapters
                    } else {
                        nextChapters.drop(1)
                    }
                }
            }
        }
        // TNK -->
        return if (chapterFilter != null) filtered.filterVisible(manga, chapterFilter, onlyUnread) else filtered
        // TNK <--
    }

    // TNK -->

    /** Keeps the order of this list, which the filter may not; falls back to all chapters if it hides every one. */
    private suspend fun List<Chapter>.filterVisible(
        manga: Manga,
        chapterFilter: ChapterViewFilter,
        onlyUnread: Boolean,
    ): List<Chapter> {
        if (isEmpty()) return this
        val effectiveManga = if (onlyUnread) {
            manga.copy(chapterFlags = manga.chapterFlags and Manga.CHAPTER_UNREAD_MASK.inv())
        } else {
            manga
        }
        val visibleIds = chapterFilter.filter(effectiveManga, this).mapTo(HashSet()) { it.id }
        return filter { it.id in visibleIds }.ifEmpty { this }
    }
    // TNK <--
}

// TNK -->

/** For chapters in reading order, the ones after the furthest read chapter. */
fun List<Chapter>.afterFurthestRead(): List<Chapter> = drop(indexOfLast { it.read } + 1)

/** Hides the chapters that the manga's chapter list filters hide. */
fun interface ChapterViewFilter {
    suspend fun filter(manga: Manga, chapters: List<Chapter>): List<Chapter>
}
// TNK <--
