package eu.kanade.tachiyomi.ui.library

import com.aallam.similarity.NormalizedLevenshtein
import eu.kanade.tachiyomi.data.track.model.TrackSearch
import mihon.feature.migration.list.search.BaseSmartSearchEngine
import mihon.feature.migration.list.search.SearchAction

/**
 * Tanukiyomi-specific file
 *
 * Picks the tracker search result whose title is closest to an entry's, with one search per entry.
 */
class TrackerSmartSearchEngine : BaseSmartSearchEngine<TrackSearch>() {

    private val similarity = NormalizedLevenshtein()

    override fun getTitle(result: TrackSearch) = result.title.lowercase()

    // Compared lowercased since trackers often differ only in case, but searched as is so the
    // Local tracker, which returns the query as its result, keeps the entry's title.
    suspend fun smartSearch(search: SearchAction<TrackSearch>, title: String): TrackSearch? {
        val normalizedQuery = title.lowercase()
        val match = regularSearch({ search(title) }, normalizedQuery) ?: return null
        // BaseSmartSearchEngine accepts a sole candidate without checking similarity, which would bind unrelated titles
        return match.takeIf { similarity.similarity(normalizedQuery, getTitle(it)) >= MIN_ELIGIBLE_THRESHOLD }
    }
}
