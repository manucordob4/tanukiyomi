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

    @Test
    fun `keeps only libraries, symbols and build IDs from the tombstone`() {
        val runs = listOf(
            "/data/app/~~x/app.tanukiyomi/lib/arm64/libncnn.so",
            "_ZN4ncnn3Mat6createEv",
            "3f2a9c41d07e5b6a8c9d0e1f2a3b4c5d6e7f8091",
            "Authorization: Bearer secret-token",
            "https://example.com/?password=hunter2",
        )

        runs.filter(NativeCrashReport::isFrameText) shouldBe runs.take(3)
    }
}
