package eu.kanade.tachiyomi.ui.reader.setting

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class ReadingModeResolutionTest {

    private val unset = ReadingMode.DEFAULT.flagValue
    private val ltr = ReadingMode.LEFT_TO_RIGHT.flagValue
    private val vertical = ReadingMode.VERTICAL.flagValue
    private val webtoon = ReadingMode.WEBTOON.flagValue
    private val rtl = ReadingMode.RIGHT_TO_LEFT.flagValue

    @Test
    fun `entry mode wins over everything`() {
        resolveReadingMode(ltr, vertical, { webtoon }, rtl) shouldBe ltr
    }

    @Test
    fun `source mode comes before the detected and the global one`() {
        resolveReadingMode(unset, vertical, { webtoon }, rtl) shouldBe vertical
    }

    @Test
    fun `detected mode comes before the global one`() {
        resolveReadingMode(unset, unset, { webtoon }, rtl) shouldBe webtoon
        resolveReadingMode(unset, unset, { null }, rtl) shouldBe rtl
    }
}
