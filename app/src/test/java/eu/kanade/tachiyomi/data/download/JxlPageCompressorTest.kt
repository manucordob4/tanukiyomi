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

    @Test
    fun `readPngFlags detects acTL and eXIf chunks without false positives in payload`() {
        fun chunk(type: String, data: ByteArray = ByteArray(0)): ByteArray {
            val len = data.size
            val out = ByteArray(12 + len)
            out[0] = ((len ushr 24) and 0xFF).toByte()
            out[1] = ((len ushr 16) and 0xFF).toByte()
            out[2] = ((len ushr 8) and 0xFF).toByte()
            out[3] = (len and 0xFF).toByte()
            type.toByteArray().copyInto(out, 4)
            data.copyInto(out, 8)
            return out
        }

        fun png(vararg chunks: ByteArray): ByteArray {
            val sig = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
            return chunks.fold(sig) { acc, c -> acc + c }
        }

        val normal = png(chunk("IHDR", ByteArray(13)), chunk("IDAT", ByteArray(4)), chunk("IEND"))
        JxlPageCompressor.readPngFlags(normal) shouldBe JxlPageCompressor.PngFlags(valid = true)

        val apng = png(chunk("IHDR", ByteArray(13)), chunk("acTL", ByteArray(8)), chunk("IDAT", ByteArray(4)))
        JxlPageCompressor.readPngFlags(apng) shouldBe JxlPageCompressor.PngFlags(valid = true, hasAcTL = true)

        val exif = png(chunk("IHDR", ByteArray(13)), chunk("eXIf", ByteArray(4)), chunk("IDAT", ByteArray(4)))
        JxlPageCompressor.readPngFlags(exif) shouldBe JxlPageCompressor.PngFlags(valid = true, hasExif = true)

        val actlInsideText = png(chunk("IHDR", ByteArray(13)), chunk("tEXt", "acTL".toByteArray()), chunk("IDAT"))
        JxlPageCompressor.readPngFlags(actlInsideText) shouldBe JxlPageCompressor.PngFlags(valid = true)

        JxlPageCompressor.readPngFlags(byteArrayOf(1, 2, 3, 4)) shouldBe JxlPageCompressor.PngFlags(valid = false)
        JxlPageCompressor.readPngFlags(png(chunk("IHDR", ByteArray(13))).dropLast(4).toByteArray()) shouldBe
            JxlPageCompressor.PngFlags(valid = false)
    }
}
