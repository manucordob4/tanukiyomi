package tachiyomi.domain.history.interactor

import dev.zacsweers.metro.Inject
import kotlinx.datetime.TimeZone
import tachiyomi.domain.history.model.MangaReadingTotals
import tachiyomi.domain.history.model.toMangaReadingTotals
import tachiyomi.domain.history.repository.ReadingSessionRepository

/**
 * Tanukiyomi-specific file
 */
@Inject
class GetMangaReadingTotals(
    private val repository: ReadingSessionRepository,
) {

    suspend fun await(
        mangaId: Long,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): MangaReadingTotals {
        return repository.getByMangaId(mangaId).toMangaReadingTotals(timeZone)
    }
}
