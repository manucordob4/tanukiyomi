package eu.kanade.tachiyomi.ui.reader.viewer.pager

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class FitsDoublePagesTest {

    @Test
    fun `landscape windows fit double pages`() {
        fitsDoublePages(1280, 800) shouldBe true
    }

    @Test
    fun `unfolded foldables in portrait fit double pages`() {
        fitsDoublePages(841, 939) shouldBe true
        fitsDoublePages(673, 841) shouldBe true
    }

    @Test
    fun `portrait phones and tablets don't`() {
        fitsDoublePages(411, 891) shouldBe false
        fitsDoublePages(800, 1280) shouldBe false
        fitsDoublePages(768, 1024) shouldBe false
    }
}
