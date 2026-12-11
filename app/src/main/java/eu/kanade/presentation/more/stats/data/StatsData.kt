package eu.kanade.presentation.more.stats.data

import java.time.LocalDate

sealed interface StatsData {

    data class Overview(
        val libraryMangaCount: Int,
        val completedMangaCount: Int,
        val totalReadDuration: Long,
    ) : StatsData

    data class Titles(
        val globalUpdateItemCount: Int,
        val startedMangaCount: Int,
        val localMangaCount: Int,
    ) : StatsData

    data class Chapters(
        val totalChapterCount: Int,
        val readChapterCount: Int,
        val downloadCount: Int,
    ) : StatsData

    data class Trackers(
        val trackedTitleCount: Int,
        val meanScore: Double,
        val trackerCount: Int,
    ) : StatsData

    // TNK -->

    /** Chapters by the day they were last read, oldest first. */
    data class Reading(
        val days: List<Day>,
    ) : StatsData {
        data class Day(
            val date: LocalDate,
            val chapters: Int,
            val mangaIds: Set<Long>,
        )
    }
    // TNK <--
}
