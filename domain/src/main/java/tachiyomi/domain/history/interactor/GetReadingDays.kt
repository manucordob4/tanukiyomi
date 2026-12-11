package tachiyomi.domain.history.interactor

import dev.zacsweers.metro.Inject
import kotlinx.datetime.TimeZone
import tachiyomi.domain.history.model.ReadingDay
import tachiyomi.domain.history.model.toReadingDays
import tachiyomi.domain.history.repository.ReadingSessionRepository
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 */
@Inject
class GetReadingDays(
    private val repository: ReadingSessionRepository,
) {

    /** The days with reading from [from] up to, but not at, [until], oldest first. Days without reading are left out. */
    suspend fun await(
        from: Instant,
        until: Instant,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): List<ReadingDay> {
        return repository.getBetween(from, until).toReadingDays(timeZone)
    }
}
