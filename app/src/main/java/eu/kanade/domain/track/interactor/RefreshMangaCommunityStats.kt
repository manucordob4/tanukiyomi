package eu.kanade.domain.track.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.interactor.GetIncognitoState
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.model.MangaCommunityStats
import tachiyomi.domain.track.repository.MangaCommunityStatsRepository
import tachiyomi.domain.track.service.singleExactTitleMatch
import tachiyomi.source.local.isLocal
import kotlin.time.Duration.Companion.days

/**
 * Tanukiyomi-specific file
 * Keeps the community stats snapshot of a manga, taken from MyAnimeList or else AniList with the user's session.
 * Nothing here throws: a failed fetch is logged and the old snapshot stays.
 */
@Inject
class RefreshMangaCommunityStats(
    private val repository: MangaCommunityStatsRepository,
    private val getTracks: GetTracks,
    private val trackerManager: TrackerManager,
    private val getIncognitoState: GetIncognitoState,
) {

    // Adding many manga at once would otherwise search the tracker for all of them at the same time
    private val titleSearch = Mutex()

    private fun loggedInStatsTrackers(): List<Tracker> {
        return listOf(trackerManager.myAnimeList, trackerManager.aniList).filter { it.isLoggedIn }
    }

    /**
     * Fetches a new snapshot from the entry the manga tracks or, without a track, from the entry its snapshot
     * already points at. Does nothing when there is neither.
     */
    suspend fun await(mangaId: Long) {
        val statsTrackers = loggedInStatsTrackers()
        val tracks = getTracks.await(mangaId)
        val trackedEntry = statsTrackers.firstNotNullOfOrNull { tracker ->
            tracks.find { it.trackerId == tracker.id }?.let { tracker to it.remoteId }
        }
        val (tracker, remoteId) = trackedEntry
            ?: repository.getByMangaId(mangaId)?.let { snapshot ->
                statsTrackers.find { it.id == snapshot.trackerId }?.let { it to snapshot.remoteId }
            }
            ?: return
        logFailure(mangaId) { store(mangaId, tracker, remoteId) }
    }

    suspend fun awaitIfStale(mangaId: Long) {
        val snapshot = repository.getByMangaId(mangaId)
        if (snapshot != null && System.currentTimeMillis() - snapshot.fetchedAt < MAX_AGE.inWholeMilliseconds) return
        await(mangaId)
    }

    /**
     * Takes the snapshot of a manga that enters the library. A manga without a track gets one only when the
     * tracker's search has a single result with the same title, so a wrong series is never shown.
     */
    suspend fun awaitForNewLibraryManga(manga: Manga) {
        // An unasked search would send the title of what is being read to the tracker
        if (getIncognitoState.await(manga.source)) return
        // A local title is a folder name, which says nothing a tracker could match
        if (manga.isLocal()) return

        val statsTrackers = loggedInStatsTrackers()
        val isTracked = getTracks.await(manga.id).any { track -> statsTrackers.any { it.id == track.trackerId } }
        if (isTracked) return awaitIfStale(manga.id)

        val tracker = statsTrackers.firstOrNull() ?: return
        titleSearch.withLock {
            logFailure(manga.id) {
                val match = tracker.search(manga.title).singleExactTitleMatch(manga.title) { it.title }
                if (match != null) store(manga.id, tracker, match.remote_id)
            }
        }
    }

    private suspend fun store(mangaId: Long, tracker: Tracker, remoteId: Long) {
        val stats = tracker.getCommunityStats(remoteId) ?: return
        repository.upsert(
            MangaCommunityStats(
                mangaId = mangaId,
                trackerId = tracker.id,
                remoteId = remoteId,
                score = stats.score,
                rank = stats.rank,
                members = stats.members,
                fetchedAt = System.currentTimeMillis(),
            ),
        )
    }

    private suspend fun logFailure(mangaId: Long, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.WARN, e) { "Could not fetch community stats for mangaId=$mangaId" }
        }
    }

    companion object {
        private val MAX_AGE = 7.days
    }
}
