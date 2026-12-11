package tachiyomi.domain.track.model

/**
 * Tanukiyomi-specific file
 * How a tracker's whole community rates a manga, as last fetched.
 *
 * @param score on a 0-10 scale, whatever scale the tracker uses.
 * @param members how many users have the manga on their list.
 * @param fetchedAt epoch milliseconds.
 */
data class MangaCommunityStats(
    val mangaId: Long,
    val trackerId: Long,
    val remoteId: Long,
    val score: Double?,
    val rank: Long?,
    val members: Long?,
    val fetchedAt: Long,
)
