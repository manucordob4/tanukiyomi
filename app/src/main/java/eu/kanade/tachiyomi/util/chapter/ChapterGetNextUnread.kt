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
    skipFiltered: Boolean = true,
    // TNK <--
): Chapter? {
    val filtered = /* TNK --> */ if (skipFiltered) {
        applyFilters(manga, downloadedOnly, downloadManager/* SY --> */, mergedManga/* SY <-- */)
    } else {
        this
    }
    return selectNextUnread(
        allChapters = this,
        filteredChapters = filtered,
        manga = manga,
        fromFurthestRead = fromFurthestRead,
    )
    /* TNK <-- */
}

/**
 * Gets next unread chapter with filters and sorting applied
 */
fun List<ChapterList.Item>.getNextUnread(
    manga: Manga,
    downloadedOnly: Boolean,
    // TNK -->
    fromFurthestRead: Boolean = false,
    skipFiltered: Boolean = true,
    // TNK <--
): Chapter? {
    // TNK -->
    val allChapters = map { it.chapter }
    val filtered = if (skipFiltered) {
        applyFilters(manga, downloadedOnly).map { it.chapter }.toList()
    } else {
        allChapters
    }
    return selectNextUnread(
        allChapters = allChapters,
        filteredChapters = filtered,
        manga = manga,
        fromFurthestRead = fromFurthestRead,
    )
    // TNK <--
}

// TNK -->
private fun selectNextUnread(
    allChapters: List<Chapter>,
    filteredChapters: List<Chapter>,
    manga: Manga,
    fromFurthestRead: Boolean,
): Chapter? {
    // SY -->
    if (manga.isEhBasedManga()) {
        return if (manga.sortDescending()) {
            filteredChapters.firstOrNull()?.takeUnless { it.read }
        } else {
            filteredChapters.lastOrNull()?.takeUnless { it.read }
        }
    }
    // SY <--
    if (fromFurthestRead) {
        val visibleIds = filteredChapters.mapTo(HashSet()) { it.id }
        return allChapters.sortedWith(getChapterSort(manga, sortDescending = false))
            .afterFurthestRead()
            .firstOrNull { it.id in visibleIds }
    }
    return if (manga.sortDescending()) {
        filteredChapters.findLast { !it.read }
    } else {
        filteredChapters.find { !it.read }
    }
}
// TNK <--
