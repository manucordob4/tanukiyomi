package tachiyomi.source.local.io

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random

/**
 * Tanukiyomi-specific file
 */
class RangeZipTest {

    private val deflated = Random(1).nextBytes(10_000) + ByteArray(50_000) { (it % 7).toByte() }
    private val stored = Random(2).nextBytes(3_000)

    private fun zip(comment: String = ""): ByteArray = ByteArrayOutputStream().also { output ->
        ZipOutputStream(output).use { zip ->
            zip.setComment(comment)
            zip.putNextEntry(ZipEntry("página 01.jpg"))
            zip.write(deflated)
            zip.putNextEntry(
                ZipEntry("02.png").apply {
                    method = ZipEntry.STORED
                    size = stored.size.toLong()
                    crc = CRC32().apply { update(stored) }.value
                },
            )
            zip.write(stored)
        }
    }.toByteArray()

    /** Counts what was read, to check a page doesn't pull the whole file. */
    private class Ranges(private val file: ByteArray) {
        var bytesRead = 0L

        fun read(offset: Long, data: ByteArray, length: Int): Int {
            val count = minOf(length, file.size - offset.toInt())
            file.copyInto(data, 0, offset.toInt(), offset.toInt() + count)
            bytesRead += count
            return count
        }
    }

    @Test
    fun `reads deflated and stored entries by name`() {
        val file = zip(comment = "a comment before the end record")
        val ranges = Ranges(file)
        val zip = RangeZip(ranges::read, file.size.toLong())

        assertEquals(listOf("página 01.jpg", "02.png"), zip.entries.map { it.name })
        assertArrayEquals(deflated, zip.bytes(zip.entries[0]))
        assertArrayEquals(stored, zip.bytes(zip.entries[1]))
    }

    @Test
    fun `a stored page reads little more than itself`() {
        val file = zip()
        val ranges = Ranges(file)
        val zip = RangeZip(ranges::read, file.size.toLong())
        zip.entries
        val before = ranges.bytesRead

        zip.bytes(zip.entries[1])

        assertTrue(ranges.bytesRead - before < stored.size + 100)
    }

    @Test
    fun `an encrypted entry asks for the whole file`() {
        val file = zip()
        // Sets the encrypted flag of the first central directory record
        val signature = byteArrayOf(0x50, 0x4b, 1, 2)
        val central = file.indices.first { at -> signature.indices.all { file.getOrNull(at + it) == signature[it] } }
        file[central + 8] = (file[central + 8].toInt() or 1).toByte()

        assertThrows<RangeZip.UnsupportedZipException> { RangeZip(Ranges(file)::read, file.size.toLong()).entries }
    }
}
