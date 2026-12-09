package tachiyomi.domain.hiddenmanga.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

/**
 * Tanukiyomi-specific file
 */
class HiddenMangaTest {

    private fun manga(source: Long, url: String) = Manga.create().copy(source = source, url = url)

    @Test
    fun `drops only entries hidden in the same source`() {
        val kept = manga(source = 2, url = "/a")
        val other = manga(source = 1, url = "/b")
        val hidden = listOf(HiddenManga(source = 1, url = "/a", title = "A"))

        listOf(manga(source = 1, url = "/a"), kept, other).withoutHidden(hidden) shouldBe listOf(kept, other)
    }

    @Test
    fun `takes the newer hide or show and skips shows of entries never hidden here`() {
        val hiddenHere = HiddenManga(source = 1, url = "/a", title = "A", lastModifiedAt = 10)
        val shownLater = hiddenHere.copy(lastModifiedAt = 20, deleted = true)
        val hiddenElsewhere = HiddenManga(source = 1, url = "/b", title = "B", lastModifiedAt = 5)
        val shownElsewhere = HiddenManga(source = 1, url = "/c", title = "C", lastModifiedAt = 5, deleted = true)
        val olderHide = hiddenHere.copy(lastModifiedAt = 1)

        hiddenMangaNewerThanLocal(
            local = listOf(hiddenHere),
            incoming = listOf(shownLater, hiddenElsewhere, shownElsewhere),
        ) shouldBe listOf(shownLater, hiddenElsewhere)
        hiddenMangaNewerThanLocal(local = listOf(hiddenHere), incoming = listOf(olderHide)) shouldBe emptyList()

        // On a timestamp tie, deleted = true (shown) wins
        val shownTie = hiddenHere.copy(deleted = true)
        hiddenMangaNewerThanLocal(local = listOf(hiddenHere), incoming = listOf(hiddenHere, shownTie)) shouldBe listOf(shownTie)
    }
}
