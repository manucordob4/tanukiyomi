package eu.kanade.presentation.more.stats.data

import kotlinx.datetime.LocalDate
import tachiyomi.domain.history.model.ReadingDay
import tachiyomi.domain.history.model.ReadingStreak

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

    /** Reading sessions per period, counted exactly from the session log. Durations are in milliseconds. */
    data class Reading(
        val periods: Map<ReadingPeriod, Period>,
        val streak: ReadingStreak,
        /** In the device's time zone, the one the days are counted in. */
        val today: LocalDate,
    ) : StatsData {
        data class Period(
            /** Oldest first, only days with reading. */
            val days: List<ReadingDay>,
            val chapters: Int,
            val manga: Int,
            val duration: Long,
        )
    }

    /** [days] counts today; null covers every session. */
    enum class ReadingPeriod(val days: Int?) {
        Week(7),
        Month(30),
        All(null),
    }
    // TNK <--
}
