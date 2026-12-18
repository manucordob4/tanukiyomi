package eu.kanade.tachiyomi.data.cache

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class LastPageThumbnailsTest {

    @Test
    fun `one file per entry, so a new save replaces the old one`() {
        thumbnailFileName(42) shouldBe "42.jpg"
        thumbnailFileName(42) shouldBe thumbnailFileName(42)
    }

    @Test
    fun `sample size keeps the long side at or above the cap`() {
        thumbnailSampleSize(300, 400, 480) shouldBe 1
        thumbnailSampleSize(960, 1360, 480) shouldBe 2
        thumbnailSampleSize(1400, 2000, 480) shouldBe 4
        thumbnailSampleSize(2000, 1400, 480) shouldBe 4
    }

    @Test
    fun `a long strip keeps only its top`() {
        thumbnailRegionHeight(800, 1200) shouldBe 1200
        thumbnailRegionHeight(800, 12000) shouldBe 1600
    }
}
