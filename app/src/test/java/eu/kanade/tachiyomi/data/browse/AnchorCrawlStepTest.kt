package eu.kanade.tachiyomi.data.browse

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class AnchorCrawlStepTest {

    @Test
    fun `a finished batch ends the crawl even if it fetched nothing`() {
        assertEquals(CrawlStep.Finish, nextCrawlStep(finished = true, fetched = 0, failedBatches = 2))
    }

    @Test
    fun `a batch that fetched pages clears the failures`() {
        assertEquals(CrawlStep.Continue(0), nextCrawlStep(finished = false, fetched = 3, failedBatches = 2))
    }

    @Test
    fun `empty batches count up and pause on the third`() {
        assertEquals(CrawlStep.Continue(1), nextCrawlStep(finished = false, fetched = 0, failedBatches = 0))
        assertEquals(CrawlStep.Continue(2), nextCrawlStep(finished = false, fetched = 0, failedBatches = 1))
        assertEquals(CrawlStep.Pause, nextCrawlStep(finished = false, fetched = 0, failedBatches = 2))
    }
}
