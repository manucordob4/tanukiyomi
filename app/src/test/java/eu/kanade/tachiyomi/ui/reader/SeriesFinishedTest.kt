package eu.kanade.tachiyomi.ui.reader

import eu.kanade.tachiyomi.source.model.SManga
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter

/**
 * Tanukiyomi-specific file
 */
class SeriesFinishedTest {

    private val read = Chapter.create().copy(read = true)
    private val unread = Chapter.create()

    @Test
    fun `a finished entry with every chapter read is finished`() {
        isSeriesFinished(SManga.COMPLETED.toLong(), listOf(read, read)) shouldBe true
        isSeriesFinished(SManga.PUBLISHING_FINISHED.toLong(), listOf(read)) shouldBe true
    }

    @Test
    fun `an unread chapter left keeps it unfinished`() {
        isSeriesFinished(SManga.COMPLETED.toLong(), listOf(read, unread)) shouldBe false
    }

    @Test
    fun `an entry still publishing or without chapters is not finished`() {
        isSeriesFinished(SManga.ONGOING.toLong(), listOf(read)) shouldBe false
        isSeriesFinished(SManga.CANCELLED.toLong(), listOf(read)) shouldBe false
        isSeriesFinished(SManga.COMPLETED.toLong(), emptyList()) shouldBe false
    }
}
