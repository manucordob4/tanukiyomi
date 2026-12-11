package tachiyomi.domain.history.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryReadState
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.repository.HistoryRepository
import kotlin.time.Instant

@Inject
class GetHistory(
    private val repository: HistoryRepository,
) {

    suspend fun await(mangaId: Long): List<History> {
        return repository.getHistoryByMangaId(mangaId)
    }

    fun subscribe(query: String): Flow<List<HistoryWithRelations>> {
        return repository.getHistory(query)
    }

    // TNK -->
    fun subscribeReadStates(): Flow<Map<Long, HistoryReadState>> {
        return repository.getReadStates()
    }

    suspend fun awaitReadTimes(): List<Pair<Long, Instant>> {
        return repository.getReadTimes()
    }
    // TNK <--
}
