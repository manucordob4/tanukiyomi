package tachiyomi.domain.track.service

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class TitleMatchTest {

    private fun List<String>.match(title: String) = singleExactTitleMatch(title) { it }

    @Test
    fun `ignores case, outer spaces and punctuation`() {
        normalizeTitle("  Re:Zero -  Starting Life in Another World!  ") shouldBe
            "re zero starting life in another world"
        normalizeTitle("Re: ZERO — starting life in another world") shouldBe
            "re zero starting life in another world"
    }

    @Test
    fun `keeps letters of other scripts`() {
        normalizeTitle("進撃の巨人、") shouldBe "進撃の巨人"
    }

    @Test
    fun `picks the one result with the same title`() {
        listOf("One Piece Party", "ONE PIECE", "One-Punch Man").match("one piece") shouldBe "ONE PIECE"
    }

    @Test
    fun `rejects a title that is only contained in a result`() {
        listOf("One Piece Party", "One Piece: Strong World").match("One Piece") shouldBe null
    }

    @Test
    fun `rejects several results with the same title`() {
        listOf("Monster", "Monster!", "Berserk").match("Monster") shouldBe null
    }

    @Test
    fun `rejects a title with nothing but punctuation`() {
        listOf("!!!", "...").match("???") shouldBe null
    }
}
