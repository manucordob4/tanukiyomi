package eu.kanade.domain.track.interactor

import android.content.Context
import dev.zacsweers.metro.Inject
import eu.kanade.domain.track.model.toDbTrack
import eu.kanade.domain.track.model.toDomainTrack
import eu.kanade.tachiyomi.data.track.EnhancedTracker
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.util.system.toast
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
        return supervisorScope {
            return@supervisorScope getTracks.await(mangaId)
                .map { it to trackerManager.get(it.trackerId) }
                .filter { (_, service) -> service?.isLoggedIn == true }
                .map { (track, service) ->
                    async(Dispatchers.IO) {
                        return@async try {
                            val updatedTrack = service!!.refresh(track.toDbTrack()).toDomainTrack()!!
                            upsertTrack.await(updatedTrack)
                            syncChapterProgressWithTrack.await(mangaId, updatedTrack, service)
                            // TNK -->
                            if (syncFromTrackers && service !is EnhancedTracker) {
                                syncChapterProgressWithTrack.syncFromTracker(mangaId, updatedTrack)?.let { chapter ->
                                    withContext(Dispatchers.Main) {
                                        context.toast(
                                            context.stringResource(
                                                TNKMR.strings.sync_progress_from_trackers_up_to_chapter,
                                                chapter,
                                            ),
                                        )
                                    }
                                }
                            }
                            // TNK <--
                            null
                        } catch (e: Throwable) {
                            service to e
                        }
                    }
                }
                .awaitAll()
                .filterNotNull()
        }
    }
}
