package tachiyomi.domain.track.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.track.model.MangaCommunityStats

/**
 * Tanukiyomi-specific file
 */
interface MangaCommunityStatsRepository {

    suspend fun getByMangaId(mangaId: Long): MangaCommunityStats?

    fun getByMangaIdAsFlow(mangaId: Long): Flow<MangaCommunityStats?>

    suspend fun upsert(stats: MangaCommunityStats)
}
