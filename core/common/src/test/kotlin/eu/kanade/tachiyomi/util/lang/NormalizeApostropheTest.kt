package eu.kanade.tachiyomi.util.lang

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class NormalizeApostropheTest {

    @Test
    fun `every kind of apostrophe becomes a plain one`() {
        "Manga’s ʼtwo＇ ‘three".normalizeApostrophe() shouldBe "Manga's 'two' 'three"
    }

    @Test
    fun `text without apostrophes is unchanged`() {
        "One Piece".normalizeApostrophe() shouldBe "One Piece"
    }
}
