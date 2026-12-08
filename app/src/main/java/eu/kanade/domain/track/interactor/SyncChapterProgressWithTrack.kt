package eu.kanade.domain.track.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.domain.track.model.toDbTrack
import eu.kanade.domain.track.model.toDomainTrack
import eu.kanade.tachiyomi.data.track.EnhancedTracker
import eu.kanade.tachiyomi.data.track.Tracker
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.UpdateChapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.track.interactor.UpsertTrack
import tachiyomi.domain.track.model.Track
import kotlin.math.max

@Inject
class SyncChapterProgressWithTrack(
    private val updateChapter: UpdateChapter,
    private val upsertTrack: UpsertTrack,
    private val getChaptersByMangaId: GetChaptersByMangaId,
) {

    suspend fun await(
        mangaId: Long,
        remoteTrack: Track,
        tracker: Tracker,
    ) {
        if (tracker !is EnhancedTracker) {
            return
        }

        val sortedChapters = getChaptersByMangaId.await(mangaId)
            .sortedBy { it.chapterNumber }
            .filter { it.isRecognizedNumber }

        val chapterUpdates = sortedChapters
            .filter { chapter -> chapter.chapterNumber <= remoteTrack.lastChapterRead && !chapter.read }
            .map { ChapterUpdate(it.id) { read = true } }

        // only take into account continuous reading
        val localLastRead = sortedChapters.takeWhile { it.read }.lastOrNull()?.chapterNumber ?: 0F
        val lastRead = max(remoteTrack.lastChapterRead, localLastRead.toDouble())
        val updatedTrack = remoteTrack.copy(lastChapterRead = lastRead).toDbTrack()

        try {
            // Trackers apply changes such as the status to this track; some return a search result
            tracker.update(updatedTrack)
            updateChapter.awaitAll(chapterUpdates)
            upsertTrack.await(updatedTrack.toDomainTrack(idRequired = false)!!)
        } catch (e: Throwable) {
            logcat(LogPriority.WARN, e)
        }
    }

    // TNK -->

    /**
     * Marks chapters read up to [remoteTrack]'s last read chapter, for any tracker.
     *
     * @return the tracker's last read chapter, or null when no chapter changed.
     */
    suspend fun syncFromTracker(mangaId: Long, remoteTrack: Track): Int? {
        // A tracker without progress would otherwise mark a chapter 0 read
        if (remoteTrack.lastChapterRead <= 0) return null

        var previousNumber = Double.NEGATIVE_INFINITY
        val chapterUpdates = getChaptersByMangaId.await(mangaId)
            .filter { it.isRecognizedNumber }
            // Oldest first by source order: chapter numbers can restart, e.g. in a new volume, and stop the sync there
            .sortedByDescending { it.sourceOrder }
            .takeWhile { chapter ->
                val inOrder = chapter.chapterNumber >= previousNumber
                previousNumber = chapter.chapterNumber
                inOrder && chapter.chapterNumber <= remoteTrack.lastChapterRead
            }
            .filterNot { it.read }
            .map { ChapterUpdate(it.id) { read = true } }
        if (chapterUpdates.isEmpty()) return null

        updateChapter.awaitAll(chapterUpdates)
        return remoteTrack.lastChapterRead.toInt()
    }
    // TNK <--
}
