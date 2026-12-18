package eu.kanade.tachiyomi.data.sync.service

import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupReadingSession
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class ReadingSessionMergeTest {

    @Test
    fun `the kept history gains the other side's sessions once`() {
        val kept = listOf(BackupHistory("/c1", 5, sessions = listOf(session(1), session(2))))
        val other = listOf(BackupHistory("/c1", 4, sessions = listOf(session(2), session(3))))

        kept.withSessionsOf(other).single().sessions.map { it.startedAt } shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)
    }

    @Test
    fun `a chapter only the other side has history for stays out`() {
        val kept = listOf(BackupHistory("/c1", 5, sessions = listOf(session(1))))
        val other = listOf(BackupHistory("/c2", 4, sessions = listOf(session(2))))

        kept.withSessionsOf(other).map { it.url } shouldContainExactly listOf("/c1")
        kept.withSessionsOf(other).single().sessions shouldContainExactly listOf(session(1))
    }

    private fun session(startedAt: Long) = BackupReadingSession(startedAt = startedAt, duration = 1_000)
}
