package tachiyomi.domain.history.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryReadState
import tachiyomi.domain.history.model.HistoryUpdate
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.model.PendingHistoryDeletion
import kotlin.time.Instant

interface HistoryRepository {

    /** A negative [limit] returns every entry. */
    fun getHistory(query: String, /* TNK --> */ limit: Long = -1 /* TNK <-- */): Flow<List<HistoryWithRelations>>

    suspend fun getLastHistory(): HistoryWithRelations?

    suspend fun getTotalReadDuration(): Long

    suspend fun getHistoryByMangaId(mangaId: Long): List<History>

    suspend fun getHistoryByMangaIds(mangaIds: List<Long>): Map<Long, List<History>>

    suspend fun resetHistory(
        historyId: Long,
        // SY -->
        removedAtMs: Long?,
        // SY <--
    )

    suspend fun resetHistoryByMangaId(
        mangaId: Long,
        // SY -->
        removedAtMs: Long?,
        // SY <--
    )

    suspend fun deleteAllHistory(
        // SY -->
        removedAtMs: Long?,
        // SY <--
    ): Boolean

    suspend fun deleteResetHistory()

    suspend fun upsertHistory(historyUpdate: HistoryUpdate)

    // SY -->
    suspend fun upsertAllHistory(historyUpdate: List<HistoryUpdate>)

    suspend fun getPendingHistoryDeletions(): List<PendingHistoryDeletion>

    suspend fun clearPendingHistoryDeletion(ids: Collection<Long>)

    suspend fun clearAllPendingHistoryDeletions()

    suspend fun deleteHistory(chapterIds: Collection<Long>, actionTimeSeconds: Long?)
    // SY <--

    // TNK -->

    /** Read state of each chapter in the history, by chapter id. */
    fun getReadStates(): Flow<Map<Long, HistoryReadState>>
    // TNK <--
}
