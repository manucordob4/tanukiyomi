package tachiyomi.domain.backup.model

import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.model.Track
import kotlin.time.Instant

data class RestoredManga(
    val manga: Manga,
    val chapters: List<Chapter>,
    val categoryIds: List<Long>,
    val history: List<RestoredHistory>,
    val tracks: List<Track>,
    val excludedScanlators: List<String>,
    // SY -->
    val mergedEntries: List<RestoredMergedEntry> = emptyList(),
    val mergeSettings: RestoredMergeSettings? = null,
    /** Whether [categoryIds] is every category of the entry, so that an empty list on a newer copy means it has none. */
    val replacesCategories: Boolean = false,
    // SY <--
    // TNK -->
    /** Category id to the entry's manual position in it. */
    val categoryPositions: Map<Long, Long> = emptyMap(),
    /** Chapter url to how far into its last page read the long strip was left. */
    val chapterPageOffsets: Map<String, Double> = emptyMap(),
    // TNK <--
)

data class RestoredHistory(
    val chapterUrl: String,
    val readAt: Instant?,
    val readDuration: Long,
    // TNK -->
    val sessions: List<RestoredReadingSession> = emptyList(),
    // TNK <--
)

// TNK -->

/** [duration] is in milliseconds. */
data class RestoredReadingSession(
    val startedAt: Instant,
    val duration: Long,
)
// TNK <--

// SY -->
data class RestoredMergedEntry(
    val mangaUrl: String,
    val mangaSourceId: Long,
    val fetchChapterUpdates: Boolean,
    val downloadChapters: Boolean,
    val chapterPriority: Int,
)

data class RestoredMergeSettings(
    val chapterSortMode: Int,
    val infoMangaUrl: String,
    val infoMangaSourceId: Long,
)
// SY <--
