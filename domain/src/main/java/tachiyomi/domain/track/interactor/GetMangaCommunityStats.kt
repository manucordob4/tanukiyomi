package tachiyomi.domain.track.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.track.model.MangaCommunityStats
import tachiyomi.domain.track.repository.MangaCommunityStatsRepository

/**
 * Tanukiyomi-specific file
 */
@Inject
class GetMangaCommunityStats(
    private val repository: MangaCommunityStatsRepository,
) {

    suspend fun await(mangaId: Long): MangaCommunityStats? {
        return repository.getByMangaId(mangaId)
    }

    fun subscribe(mangaId: Long): Flow<MangaCommunityStats?> {
        return repository.getByMangaIdAsFlow(mangaId)
    }
}
