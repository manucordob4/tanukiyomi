package eu.kanade.tachiyomi.data.sync

import eu.kanade.tachiyomi.data.backup.models.BackupReadingList
import eu.kanade.tachiyomi.data.backup.models.BackupReadingListEntry
import eu.kanade.tachiyomi.data.backup.models.BackupSyncItem
import io.kotest.matchers.shouldBe
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class ReadingListItemsTest {

    @Test
    fun `a list survives the trip through sync items`() {
        val list = BackupReadingList(
            uid = 7,
            name = "Saga",
            lastModifiedAt = 1_700_000_000_123,
            entries = listOf(BackupReadingListEntry(1, "/a"), BackupReadingListEntry(2, "/b")),
        )

        val items = readingListItems(listOf(list), ProtoBuf)

        items.single().version shouldBe list.lastModifiedAt
        readingListsFromItems(items + BackupSyncItem(kind = "other"), ProtoBuf) shouldBe listOf(list)
    }

    @Test
    fun `an unreadable item is skipped`() {
        val broken = BackupSyncItem(kind = ITEM_KIND_READING_LIST, key = "uid:1", payload = byteArrayOf(0x7F))

        readingListsFromItems(listOf(broken), ProtoBuf) shouldBe emptyList()
    }

    @Test
    fun `merging keeps the copy of each list changed last`() {
        val older = BackupReadingList(uid = 1, name = "old", lastModifiedAt = 1)
        val newer = BackupReadingList(uid = 1, name = "new", lastModifiedAt = 2)
        val other = BackupReadingList(uid = 2, name = "other", lastModifiedAt = 1)

        mergeReadingLists(listOf(newer, other), listOf(older)) shouldBe listOf(newer, other)
    }

    @Test
    fun `on a tie the copy with more entries wins over one a device trimmed`() {
        val full = BackupReadingList(uid = 1, lastModifiedAt = 5, entries = listOf(BackupReadingListEntry(1, "/a"), BackupReadingListEntry(1, "/b")))
        val trimmed = full.copy(entries = full.entries.take(1))

        mergeReadingLists(listOf(trimmed), listOf(full)) shouldBe listOf(full)
    }
}
