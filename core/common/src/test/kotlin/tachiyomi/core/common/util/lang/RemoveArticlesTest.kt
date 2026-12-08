package tachiyomi.core.common.util.lang

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class RemoveArticlesTest {

    @Test
    fun `strips a leading english article in any case`() {
        "The Promised Neverland".removeArticles() shouldBe "Promised Neverland"
        "a silent voice".removeArticles() shouldBe "silent voice"
        "AN Archdemon's Dilemma".removeArticles() shouldBe "Archdemon's Dilemma"
    }

    @Test
    fun `keeps titles without a leading article`() {
        "Theater".removeArticles() shouldBe "Theater"
        "Another".removeArticles() shouldBe "Another"
        "Berserk".removeArticles() shouldBe "Berserk"
        "The".removeArticles() shouldBe "The"
    }
}
