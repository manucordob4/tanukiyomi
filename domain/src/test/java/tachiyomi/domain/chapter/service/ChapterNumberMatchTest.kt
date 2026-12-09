package tachiyomi.domain.chapter.service

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode

/**
 * Tanukiyomi-specific file
 */
@Execution(ExecutionMode.CONCURRENT)
class ChapterNumberMatchTest {

    private val numbers = listOf(-1.0, 115.0, 15.5, 15.0, 1.0, 16.1)

    private fun find(query: String) = numbers.indexOfChapterNumber(query) { it }

    @Test
    fun `matches the exact number, not one that contains it`() {
        find("15") shouldBe 3
        find("15.5") shouldBe 2
        find("15,5") shouldBe 2
    }

    @Test
    fun `whole number falls back to the lowest sub-chapter and handles float noise`() {
        find("16") shouldBe 5

        val descendingAndFloat = listOf(17.5, 17.10000038, 15.10000038)
        descendingAndFloat.indexOfChapterNumber("17") { it } shouldBe 1
        descendingAndFloat.indexOfChapterNumber("15.1") { it } shouldBe 2
    }

    @Test
    fun `no match for missing, negative or non-numeric input`() {
        find("16.5") shouldBe -1
        find("-1") shouldBe -1
        find("abc") shouldBe -1
        find("") shouldBe -1
    }
}
