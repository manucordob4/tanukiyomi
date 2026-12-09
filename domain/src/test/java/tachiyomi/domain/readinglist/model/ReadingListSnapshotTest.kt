package tachiyomi.domain.readinglist.model

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class ReadingListSnapshotTest {

    @Test
    fun `a list changed later elsewhere replaces the local one`() {
        val remote = list(uid = 1, at = 20, name = "remote")

        newerThanLocal(listOf(list(uid = 1, at = 10)), listOf(remote)) shouldBe listOf(remote)
    }

    @Test
    fun `a list changed later here is kept`() {
        newerThanLocal(listOf(list(uid = 1, at = 20)), listOf(list(uid = 1, at = 10))).shouldBeEmpty()
    }

    @Test
    fun `the same list seen again is no change`() {
        newerThanLocal(listOf(list(uid = 1, at = 10)), listOf(list(uid = 1, at = 10))).shouldBeEmpty()
    }

    @Test
    fun `a deletion made later elsewhere wins over the local list`() {
        val deletion = list(uid = 1, at = 20, deleted = true)

        newerThanLocal(listOf(list(uid = 1, at = 10)), listOf(deletion)) shouldBe listOf(deletion)
    }

    @Test
    fun `a list this device never had arrives unless it was deleted`() {
        val added = list(uid = 2, at = 5)

        newerThanLocal(emptyList(), listOf(added, list(uid = 3, at = 5, deleted = true))) shouldBe listOf(added)
    }

    @Test
    fun `of two copies of a list the later one counts`() {
        val later = list(uid = 1, at = 30, name = "later")

        newerThanLocal(listOf(list(uid = 1, at = 10)), listOf(list(uid = 1, at = 20), later)) shouldBe listOf(later)
    }

    @Test
    fun `on a timestamp tie the copy with more entries wins`() {
        val fuller = ReadingListSnapshot(
            uid = 1,
            name = "l",
            lastModifiedAt = 10,
            deleted = false,
            entries = listOf(ReadingListEntryKey(1, "/a"), ReadingListEntryKey(1, "/b")),
        )
        val local = fuller.copy(entries = listOf(ReadingListEntryKey(1, "/a")))

        newerThanLocal(listOf(local), listOf(local, fuller)) shouldBe listOf(fuller)
    }

    private fun list(uid: Long, at: Long, name: String = "l", deleted: Boolean = false) = ReadingListSnapshot(
        uid = uid,
        name = name,
        lastModifiedAt = at,
        deleted = deleted,
        entries = emptyList(),
    )
}
