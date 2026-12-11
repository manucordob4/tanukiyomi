package tachiyomi.data.track

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import tachiyomi.data.Database
import tachiyomi.data.subscribeToOneOrNull
import tachiyomi.domain.track.model.MangaCommunityStats
import tachiyomi.domain.track.repository.MangaCommunityStatsRepository

/**
 * Tanukiyomi-specific file
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class MangaCommunityStatsRepositoryImpl(
    private val database: Database,
) : MangaCommunityStatsRepository {

    override suspend fun getByMangaId(mangaId: Long): MangaCommunityStats? {
        return database.manga_community_statsQueries
            .getByMangaId(mangaId, ::MangaCommunityStats)
            .awaitAsOneOrNull()
    }

    override fun getByMangaIdAsFlow(mangaId: Long): Flow<MangaCommunityStats?> {
        return database.manga_community_statsQueries
            .getByMangaId(mangaId, ::MangaCommunityStats)
            .subscribeToOneOrNull()
    }

    override suspend fun upsert(stats: MangaCommunityStats) {
        database.manga_community_statsQueries.upsert(
            mangaId = stats.mangaId,
            trackerId = stats.trackerId,
            remoteId = stats.remoteId,
            score = stats.score,
            rank = stats.rank,
            members = stats.members,
            fetchedAt = stats.fetchedAt,
        )
    }
}
