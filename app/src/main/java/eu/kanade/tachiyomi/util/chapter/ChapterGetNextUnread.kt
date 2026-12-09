package eu.kanade.tachiyomi.util.chapter

import eu.kanade.domain.chapter.model.applyFilters
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.ui.manga.ChapterList
import exh.source.isEhBasedManga
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.service.getChapterSort
import tachiyomi.domain.history.interactor.afterFurthestRead
import tachiyomi.domain.manga.model.Manga

/**
 * Gets next unread chapter with filters and sorting applied
 */
fun List<Chapter>.getNextUnread(
    manga: Manga,
    downloadedOnly: Boolean,
    downloadManager: DownloadManager /* SY --> */,
    mergedManga: Map<Long, Manga>, /* SY <-- */
    // TNK -->
    fromFurthestRead: Boolean = false,
    // TNK <--
): Chapter? {
    return applyFilters(manga, downloadedOnly, downloadManager/* SY --> */, mergedManga/* SY <-- */).let { chapters ->
        // SY -->
        if (manga.isEhBasedManga()) {
            return@let if (manga.sortDescending()) {
                chapters.firstOrNull()?.takeUnless { it.read }
            } else {
                chapters.lastOrNull()?.takeUnless { it.read }
            }
        }
        // SY <--
        // TNK -->
        if (fromFurthestRead) {
            val visibleIds = chapters.mapTo(HashSet()) { it.id }
            return@let sortedWith(getChapterSort(manga, sortDescending = false))
                .afterFurthestRead()
                .firstOrNull { it.id in visibleIds }
        }
        // TNK <--
        if (manga.sortDescending()) {
            chapters.findLast { !it.read }
        } else {
            chapters.find { !it.read }
        }
    }
}

/**
 * Gets next unread chapter with filters and sorting applied
 */
fun List<ChapterList.Item>.getNextUnread(
    manga: Manga,
    downloadedOnly: Boolean,
    // TNK -->
    fromFurthestRead: Boolean = false,
    // TNK <--
): Chapter? {
    return applyFilters(manga, downloadedOnly).let { chapters ->
        // SY -->
        if (manga.isEhBasedManga()) {
            return@let if (manga.sortDescending()) {
                chapters.firstOrNull()?.takeUnless { it.chapter.read }
            } else {
                chapters.lastOrNull()?.takeUnless { it.chapter.read }
            }
        }
        // SY <--
        // TNK -->
        if (fromFurthestRead) {
            val visibleIds = chapters.mapTo(HashSet()) { it.chapter.id }
            return map { it.chapter }
                .sortedWith(getChapterSort(manga, sortDescending = false))
                .afterFurthestRead()
                .firstOrNull { it.id in visibleIds }
        }
        // TNK <--
        if (manga.sortDescending()) {
            chapters.findLast { !it.chapter.read }
        } else {
            chapters.find { !it.chapter.read }
        }
    }?.chapter
}
