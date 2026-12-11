package eu.kanade.tachiyomi.crash

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class NativeCrashReportTest {

    @Test
    fun `keeps text runs of the tombstone and drops short or repeated ones`() {
        val bytes = byteArrayOf(0x0A, 0x12) + "libncnn.so".toByteArray() + byteArrayOf(0x00, 0x7F) + "abc".toByteArray() +
            byteArrayOf(0x01) + "libncnn.so".toByteArray() + byteArrayOf(0x02) + "SIGSEGV".toByteArray()

        NativeCrashReport.printableRuns(bytes) shouldBe listOf("libncnn.so", "SIGSEGV")
    }
}
