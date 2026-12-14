package eu.kanade.tachiyomi.data.saver

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class SharpenedWebpTest {

    private fun gray(value: Int) = (0xFF shl 24) or (value shl 16) or (value shl 8) or value

    @Test
    fun `flat image stays the same`() {
        val pixels = IntArray(5 * 4) { gray(100) }

        sharpen(pixels, 5, 4)

        pixels.toList() shouldBe List(20) { gray(100) }
    }

    @Test
    fun `each pixel is sharpened against its original neighbours`() {
        // A bright column: every pixel of it must be compared with its unsharpened neighbours above and below
        val w = 5
        val h = 5
        val pixels = IntArray(w * h) { index -> if (index % w == 2) gray(200) else gray(100) }

        sharpen(pixels, w, h)

        // 200 + (200 - average(200, 200, 100, 100)) * 0.3 = 215; 100 + (100 - 125) * 0.3 = 92.5, truncated to 93
        for (y in 1 until h - 1) {
            pixels[y * w + 2] shouldBe gray(215)
            pixels[y * w + 1] shouldBe gray(93)
        }
        // Edges are left as they are
        pixels[2] shouldBe gray(200)
        pixels[0] shouldBe gray(100)
    }
}
