package tachiyomi.domain.source.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class SourceCategoryPriorityTest {

    @Test
    fun `uses the first category of each source and skips unknown ones`() {
        val categories = listOf(
            SourceCategory(id = 10, name = "Main", order = 0),
            SourceCategory(id = 20, name = "Backup", order = 1),
        )
        val assignments = mapOf(
            1L to setOf(20L, 10L),
            2L to setOf(20L),
            3L to setOf(99L),
        )

        sourceCategoryPriority(categories, assignments) shouldBe mapOf(1L to 0L, 2L to 1L)
    }
}
