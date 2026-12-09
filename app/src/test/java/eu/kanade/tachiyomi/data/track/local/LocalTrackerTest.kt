package eu.kanade.tachiyomi.data.track.local

import eu.kanade.tachiyomi.data.database.models.Track
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class LocalTrackerTest {

    private val tracker = LocalTracker(mockk(relaxed = true))

    private fun track(status: Long, lastRead: Double = 0.0, total: Long = 0) = Track.create(LocalTracker.ID).apply {
        this.status = status
        last_chapter_read = lastRead
        total_chapters = total
    }

    @Test
    fun `reading a chapter starts a planned entry`() = runTest {
        val updated = tracker.update(track(LocalTracker.PLAN_TO_READ, lastRead = 1.0), didReadChapter = true)

        updated.status shouldBe LocalTracker.READING
        updated.started_reading_date shouldNotBe 0L
    }

    @Test
    fun `reading the last chapter completes the entry`() = runTest {
        val updated = tracker.update(track(LocalTracker.READING, lastRead = 10.0, total = 10), didReadChapter = true)

        updated.status shouldBe LocalTracker.COMPLETED
        updated.finished_reading_date shouldNotBe 0L

        val overshoot = tracker.update(track(LocalTracker.READING, lastRead = 12.5, total = 12), didReadChapter = true)
        overshoot.status shouldBe LocalTracker.COMPLETED
    }

    @Test
    fun `a manual update and a reread keep their status`() = runTest {
        tracker.update(track(LocalTracker.DROPPED, lastRead = 3.0)).status shouldBe LocalTracker.DROPPED
        tracker.update(track(LocalTracker.REREADING, lastRead = 3.0), didReadChapter = true)
            .status shouldBe LocalTracker.REREADING
    }

    @Test
    fun `binding sets the status from the read chapters`() = runTest {
        tracker.bind(track(0), hasReadChapters = true).status shouldBe LocalTracker.READING
        tracker.bind(track(0), hasReadChapters = false).status shouldBe LocalTracker.PLAN_TO_READ
    }
}
