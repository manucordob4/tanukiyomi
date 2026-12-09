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
}
