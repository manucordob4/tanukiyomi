package eu.kanade.tachiyomi.data.track.local

import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.database.models.Track
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.TrackerDependencies
import eu.kanade.tachiyomi.data.track.model.TrackMangaMetadata
import eu.kanade.tachiyomi.data.track.model.TrackSearch
import tachiyomi.i18n.MR
import tachiyomi.domain.track.model.Track as DomainTrack

/**
 * Tanukiyomi-specific file
 *
 * Keeps the reading state only in the `manga_track` table, without an account or any network call.
 */
@Inject
@SingleIn(AppScope::class)
class LocalTracker(
    dependencies: TrackerDependencies,
) : BaseTracker(ID, "Local", dependencies) {

    companion object {
        // Far from upstream's sequential IDs so a new upstream tracker can't take it
        const val ID = 1000L

        const val READING = 1L
        const val COMPLETED = 2L
        const val ON_HOLD = 3L
        const val DROPPED = 4L
        const val PLAN_TO_READ = 5L
        const val REREADING = 6L

        private val SCORE_LIST = IntRange(0, 10).map(Int::toString)
    }

    override val supportsReadingDates: Boolean = true

    override fun getLogo() = R.drawable.brand_local

    override fun getStatusList(): List<Long> = listOf(READING, COMPLETED, ON_HOLD, DROPPED, PLAN_TO_READ, REREADING)

    override fun getStatus(status: Long): StringResource? = when (status) {
        READING -> MR.strings.reading
        PLAN_TO_READ -> MR.strings.plan_to_read
        COMPLETED -> MR.strings.completed
        ON_HOLD -> MR.strings.on_hold
        DROPPED -> MR.strings.dropped
        REREADING -> MR.strings.repeating
        else -> null
    }

    override fun getReadingStatus(): Long = READING

    override fun getRereadingStatus(): Long = REREADING

    override fun getCompletionStatus(): Long = COMPLETED

    override fun getScoreList(): List<String> = SCORE_LIST

    override fun displayScore(track: DomainTrack): String = track.score.toInt().toString()

    override suspend fun update(track: Track, didReadChapter: Boolean): Track {
        if (didReadChapter && track.status != COMPLETED) {
            if (track.total_chapters > 0 && track.last_chapter_read.toLong() == track.total_chapters) {
                track.status = COMPLETED
                track.finished_reading_date = System.currentTimeMillis()
            } else if (track.status != REREADING) {
                track.status = READING
                if (track.started_reading_date == 0L) {
                    track.started_reading_date = System.currentTimeMillis()
                }
            }
        }
        return track
    }

    override suspend fun bind(track: Track, hasReadChapters: Boolean): Track {
        track.status = if (hasReadChapters) READING else PLAN_TO_READ
        return track
    }

    // The search screen binds the result the user picks, so the entry's own title is the only one
    override suspend fun search(query: String): List<TrackSearch> = listOf(
        TrackSearch.create(id).apply {
            title = query
            tracking_url = ""
            score = 0.0
        },
    )

    override suspend fun refresh(track: Track): Track = track

    override suspend fun login(username: String, password: String) = loginNoop()

    // [isLoggedIn] checks for saved credentials, so dummy ones turn the tracker on
    fun loginNoop() = saveCredentials("local", "local")

    override suspend fun updateUserConfig() = Unit

    override suspend fun getMangaMetadata(track: DomainTrack): TrackMangaMetadata? = null
}
