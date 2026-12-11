package eu.kanade.tachiyomi.data.track.model

/**
 * Tanukiyomi-specific file
 * How a tracker's whole community rates one of its entries.
 *
 * @param score on a 0-10 scale.
 * @param members how many users have the entry on their list.
 */
data class TrackCommunityStats(
    val score: Double?,
    val rank: Long?,
    val members: Long?,
)
