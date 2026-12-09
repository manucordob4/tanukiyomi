package eu.kanade.tachiyomi.data.download

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Tanukiyomi-specific file
 */
class JxlPageCompressorTest {

    @Test
    fun `keeps the smaller encoded page`() {
        val encoded = ByteArray(5)
        JxlPageCompressor.smallerOrNull(10) { encoded } shouldBe encoded
    }

    @Test
    fun `keeps the original when the encoded page isn't smaller`() {
        JxlPageCompressor.smallerOrNull(10) { ByteArray(10) } shouldBe null
        JxlPageCompressor.smallerOrNull(10) { ByteArray(11) } shouldBe null
    }

    @Test
    fun `keeps the original when encoding fails`() {
        JxlPageCompressor.smallerOrNull(10) { throw IllegalStateException() } shouldBe null
        JxlPageCompressor.smallerOrNull(10) { throw OutOfMemoryError() } shouldBe null
        JxlPageCompressor.smallerOrNull(10) { null } shouldBe null
        JxlPageCompressor.smallerOrNull(10) { ByteArray(0) } shouldBe null
    }
}
