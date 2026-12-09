package eu.kanade.tachiyomi.ui.library

import eu.kanade.tachiyomi.data.track.model.TrackSearch
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class TrackerSmartSearchEngineTest {

    private fun result(title: String) = TrackSearch.create(1L).apply {
        this.title = title
        tracking_url = ""
    }

    @Test
    fun `picks the closest title ignoring case`() = runTest {
        val results = listOf(result("One Piece Party"), result("ONE PIECE"), result("Two Pieces"))

        TrackerSmartSearchEngine().smartSearch({ results }, "One Piece")?.title shouldBe "ONE PIECE"
    }

    @Test
    fun `returns null when no result is close enough`() = runTest {
        val results = listOf(result("Berserk"), result("Vagabond"))

        TrackerSmartSearchEngine().smartSearch({ results }, "One Piece") shouldBe null
    }

    @Test
    fun `rejects an unrelated single result`() = runTest {
        TrackerSmartSearchEngine().smartSearch({ listOf(result("Completely Different Manga")) }, "One Piece") shouldBe
            null
        TrackerSmartSearchEngine().smartSearch({ listOf(result("ONE PIECE")) }, "One Piece")?.title shouldBe "ONE PIECE"
    }

    @Test
    fun `searches with the original title`() = runTest {
        var query: String? = null

        TrackerSmartSearchEngine().smartSearch({
            query = it
            emptyList()
        }, "One Piece")

        query shouldBe "One Piece"
    }
}
