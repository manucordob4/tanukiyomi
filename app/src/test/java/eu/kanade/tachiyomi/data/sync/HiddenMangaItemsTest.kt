package eu.kanade.tachiyomi.data.sync

import eu.kanade.tachiyomi.data.backup.models.BackupHiddenManga
import eu.kanade.tachiyomi.data.backup.models.BackupSyncItem
import io.kotest.matchers.shouldBe
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class HiddenMangaItemsTest {

    @Test
    fun `a hidden series survives the trip through sync items`() {
        val hidden = BackupHiddenManga(source = 1, url = "/a", title = "A", lastModifiedAt = 1_700_000_000_123)

        val items = hiddenMangaItems(listOf(hidden), ProtoBuf)

        items.single().version shouldBe hidden.lastModifiedAt
        hiddenMangaFromItems(items + BackupSyncItem(kind = "other"), ProtoBuf) shouldBe listOf(hidden)
    }

    @Test
    fun `merging keeps the hide or show made last, and the show on a tie`() {
        val hidden = BackupHiddenManga(source = 1, url = "/a", title = "A", lastModifiedAt = 1)
        val shown = hidden.copy(lastModifiedAt = 2, deleted = true)
        val other = BackupHiddenManga(source = 2, url = "/a", title = "A", lastModifiedAt = 3)
        val otherShownSameTime = other.copy(deleted = true)

        mergeHiddenManga(listOf(hidden, other), listOf(shown, otherShownSameTime)) shouldBe listOf(shown, otherShownSameTime)
    }
}
