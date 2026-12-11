package tachiyomi.domain.history.interactor

import dev.zacsweers.metro.Inject
import tachiyomi.domain.history.repository.ReadingSessionRepository
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 */
@Inject
class AddReadingSession(
    private val repository: ReadingSessionRepository,
) {

    /** [duration] is in milliseconds. A session with no reading time isn't kept. */
    suspend fun await(chapterId: Long, startedAt: Instant, duration: Long) {
        if (duration <= 0) return
        repository.insert(chapterId, startedAt, duration)
    }
}
