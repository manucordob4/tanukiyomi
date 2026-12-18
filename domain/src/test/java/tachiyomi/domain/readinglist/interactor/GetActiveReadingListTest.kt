package tachiyomi.domain.readinglist.interactor

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.readinglist.model.ReadingList
import tachiyomi.domain.readinglist.repository.ReadingListRepository
import tachiyomi.domain.readinglist.service.ReadingListPreferences

/**
 * Tanukiyomi-specific file
 */
class GetActiveReadingListTest {

    private val entries = listOf(1L, 2L, 3L).map { Manga.create().copy(id = it) }

    private fun subject(activeUid: Long, unreadMangaIds: Set<Long>): GetActiveReadingList {
        val repository = mockk<ReadingListRepository>()
        // The local id differs from the uid, as on a device the list was synced to
        every { repository.subscribeLists() } returns flowOf(
            listOf(ReadingList(id = 7, uid = 1234, name = "Next", entryCount = 3)),
        )
        every { repository.subscribeEntries(7) } returns flowOf(entries)
        val getNextChapters = mockk<GetNextChapters>()
        coEvery { getNextChapters.await(any<Long>(), true, null) } answers {
            if (firstArg<Long>() in unreadMangaIds) listOf(Chapter.create()) else emptyList()
        }
        val preferences = ReadingListPreferences(InMemoryPreferenceStore())
        preferences.activeListUid.set(activeUid)
        return GetActiveReadingList(repository, preferences, getNextChapters)
    }

    @Test
    fun `The next entry is the first one with an unread chapter`() = runTest {
        val active = subject(activeUid = 1234, unreadMangaIds = setOf(2, 3)).subscribe().first()

        active?.list?.id shouldBe 7L
        active?.nextIndex shouldBe 1
    }

    @Test
    fun `A list read to its end has no next entry`() = runTest {
        subject(activeUid = 1234, unreadMangaIds = emptySet()).subscribe().first()?.nextIndex shouldBe null
    }

    @Test
    fun `No list matches an unknown or unset uid`() = runTest {
        subject(activeUid = 7, unreadMangaIds = setOf(1)).subscribe().first() shouldBe null
        subject(activeUid = ReadingListPreferences.NO_ACTIVE_LIST, unreadMangaIds = setOf(1)).subscribe().first() shouldBe null
    }
}
