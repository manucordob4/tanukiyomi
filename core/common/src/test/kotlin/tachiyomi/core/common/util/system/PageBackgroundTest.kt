package tachiyomi.core.common.util.system

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class PageBackgroundTest {

    private val grey = 0xFF808080.toInt()
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    @Test
    fun `grey border with a panel touching one edge is still grey`() {
        val color = PageBackground.dominantEdgeColor(800, 1200, PageBackground.Edge.entries) { x, y ->
            if (x < 100 && y < 300) black else grey
        }
        color shouldBe grey
    }

    @Test
    fun `border split between two colours has no dominant colour`() {
        val color = PageBackground.dominantEdgeColor(800, 1200, PageBackground.Edge.entries) { x, _ ->
            if (x < 400) black else white
        }
        color shouldBe null
    }

    @Test
    fun `outer edge alone decides when only that edge is sampled`() {
        val color = PageBackground.dominantEdgeColor(800, 1200, listOf(PageBackground.Edge.LEFT)) { x, _ ->
            if (x < 60) grey else white
        }
        color shouldBe grey
    }

    @Test
    fun `screentone dots average out to grey`() {
        val color = PageBackground.dominantEdgeColor(800, 1200, PageBackground.Edge.entries) { x, y ->
            if ((x + y) % 2 == 0) black else white
        }
        color shouldBe 0xFF7F7F7F.toInt()
    }

    @Test
    fun `thin white margin around toned art on two pages is white`() {
        val color = PageBackground.dominantEdgeColor(1600, 1200, listOf(PageBackground.Edge.LEFT)) { x, y ->
            if (x < 24) {
                white
            } else if ((x + y) % 2 == 0) {
                black
            } else {
                white
            }
        }
        color shouldBe white
    }
}
