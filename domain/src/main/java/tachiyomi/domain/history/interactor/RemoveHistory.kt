package tachiyomi.domain.history.interactor

import dev.zacsweers.metro.Inject
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.history.repository.ReadingSessionRepository
import tachiyomi.domain.history.service.HistoryTombstones

@Inject
class RemoveHistory(
    private val repository: HistoryRepository,
    // SY -->
    private val historyTombstones: HistoryTombstones,
    // SY <--
    // TNK -->
    private val readingSessionRepository: ReadingSessionRepository,
    // TNK <--
) {

    suspend fun awaitAll(): Boolean {
        val removed = repository.deleteAllHistory(/* SY --> */ historyTombstones.removalTimeMsToQueueOrNull() /* SY <-- */)
        // TNK -->
        if (removed) readingSessionRepository.deleteAll()
        // TNK <--
        return removed
    }

    suspend fun await(history: HistoryWithRelations) {
        repository.resetHistory(history.id, /* SY --> */ historyTombstones.removalTimeMsToQueueOrNull() /* SY <-- */)
        // TNK -->
        readingSessionRepository.deleteByChapterId(history.chapterId)
        // TNK <--
    }

    suspend fun await(mangaId: Long) {
        repository.resetHistoryByMangaId(mangaId, /* SY --> */ historyTombstones.removalTimeMsToQueueOrNull() /* SY <-- */)
        // TNK -->
        readingSessionRepository.deleteByMangaId(mangaId)
        // TNK <--
    }

    // SY -->
    suspend fun awaitById(historyId: Long) {
        repository.resetHistory(historyId, removedAtMs = null)
    }
    // SY <--
}
