package tachiyomi.domain.readinglist.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.readinglist.model.ReadingList
import tachiyomi.domain.readinglist.repository.ReadingListRepository
import tachiyomi.domain.readinglist.service.ReadingListPreferences

/**
 * Tanukiyomi-specific file
 * The list marked active, with the entry to read next.
 */
@Inject
class GetActiveReadingList(
    private val readingListRepository: ReadingListRepository,
    private val readingListPreferences: ReadingListPreferences,
    private val getNextChapters: GetNextChapters,
) {

    /** Doesn't follow chapters being read: collect it again to see newer progress. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun subscribe(): Flow<ActiveReadingList?> {
        return combine(
            readingListPreferences.activeListUid.changes(),
            readingListRepository.subscribeLists(),
        ) { uid, lists -> lists.find { it.uid == uid } }
            .distinctUntilChanged()
            .flatMapLatest { list ->
                if (list == null) return@flatMapLatest flowOf(null)
                readingListRepository.subscribeEntries(list.id).mapLatest { entries ->
                    // The list is read in order, so the entries before the first one with an unread chapter are done.
                    // No chapter filter: it never hides every unread chapter, so it can't change which entry that is.
                    val nextIndex = entries.indexOfFirst { manga ->
                        getNextChapters.await(manga.id, onlyUnread = true).isNotEmpty()
                    }
                    ActiveReadingList(list, entries, nextIndex.takeIf { it >= 0 })
                }
            }
    }
}

/** [nextIndex] is null once every entry is read. */
data class ActiveReadingList(
    val list: ReadingList,
    val entries: List<Manga>,
    val nextIndex: Int?,
)
