package eu.kanade.domain.track.interactor

import android.content.Context
import dev.zacsweers.metro.Inject
import eu.kanade.domain.track.model.toDbTrack
import eu.kanade.domain.track.model.toDomainTrack
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.data.track.EnhancedTracker
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.interactor.UpsertTrack
import tachiyomi.i18n.tnk.TNKMR

@Inject
class RefreshTracks(
    private val getTracks: GetTracks,
    private val trackerManager: TrackerManager,
    private val upsertTrack: UpsertTrack,
    private val syncChapterProgressWithTrack: SyncChapterProgressWithTrack,
    // TNK -->
    private val context: Context,
    // TNK <--
) {

    /**
     * Fetches updated tracking data from all logged in trackers.
     * With [syncFromTrackers], also marks chapters read up to every tracker's progress, not only enhanced ones.
     *
     * @return Failed updates.
     */
    suspend fun await(
        mangaId: Long,
        // TNK -->
        syncFromTrackers: Boolean = false,
        // TNK <--
    ): List<Pair<Tracker?, Throwable>> {
        val refreshed = supervisorScope {
            getTracks.await(mangaId)
                .mapNotNull { track -> trackerManager.get(track.trackerId)?.takeIf { it.isLoggedIn }?.let { track to it } }
                .map { (track, service) ->
                    async(Dispatchers.IO) {
                        try {
                            val updatedTrack = service.refresh(track.toDbTrack()).toDomainTrack()!!
                            Triple(service, track.lastChapterRead, Result.success(updatedTrack))
                        } catch (e: Throwable) {
                            if (e is CancellationException) throw e
                            Triple(service, track.lastChapterRead, Result.failure(e))
                        }
                    }
                }
                .awaitAll()
        }

        // Apply DB updates and chapter progress sequentially per manga to avoid overlapping chapter writes
        val errors = mutableListOf<Pair<Tracker?, Throwable>>()
        var syncedChapter: Double? = null
        for ((service, previousLastChapterRead, result) in refreshed) {
            result.fold(
                onSuccess = { updatedTrack ->
                    upsertTrack.await(updatedTrack)
                    syncChapterProgressWithTrack.await(mangaId, updatedTrack, service)
                    // TNK -->
                    if (
                        syncFromTrackers &&
                        service !is EnhancedTracker &&
                        updatedTrack.lastChapterRead > previousLastChapterRead
                    ) {
                        syncChapterProgressWithTrack.syncFromTracker(mangaId, updatedTrack)?.let { chapter ->
                            syncedChapter = maxOf(syncedChapter ?: chapter, chapter)
                        }
                    }
                    // TNK <--
                },
                onFailure = { error -> errors += service to error },
            )
        }
        // TNK -->
        syncedChapter?.let { chapter ->
            withContext(Dispatchers.Main) {
                context.toast(
                    context.stringResource(
                        TNKMR.strings.sync_progress_from_trackers_up_to_chapter,
                        formatChapterNumber(chapter),
                    ),
                )
            }
        }
        // TNK <--
        return errors
    }
}
