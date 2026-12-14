package tachiyomi.source.local.io

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayOutputStream
import java.io.IOException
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
    private class Ranges(private val file: ByteArray, private val maxRead: Int = Int.MAX_VALUE) {
        var bytesRead = 0L

        fun read(offset: Long, data: ByteArray, dataOffset: Int, length: Int): Int {
            val count = minOf(length, file.size - offset.toInt(), maxRead)
            file.copyInto(data, dataOffset, offset.toInt(), offset.toInt() + count)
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
    fun `reads entries that come in short reads`() {
        val file = zip()
        val zip = RangeZip(Ranges(file, maxRead = 777)::read, file.size.toLong())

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
        val central = file.find(CENTRAL)
        file[central + 8] = (file[central + 8].toInt() or 1).toByte()

        assertThrows<RangeZip.UnsupportedZipException> { file.entries() }
    }

    @Test
    fun `an unknown compression method asks for the whole file`() {
        val file = zip()
        file.putShort(file.find(CENTRAL) + 10, 12)

        assertThrows<RangeZip.UnsupportedZipException> { file.entries() }
    }

    @Test
    fun `an oversized entry is refused before it is read`() {
        val file = zip()
        file.putInt(file.find(CENTRAL) + 24, -2)

        assertThrows<IOException> { file.entries() }
    }

    @Test
    fun `an oversized central directory is refused`() {
        val file = zip()
        file.putInt(file.find(END) + 12, 0x7FFFFFFE)

        assertThrows<IOException> { file.entries() }
    }

    @Test
    fun `a central directory with fewer records than counted is refused`() {
        val file = zip()
        val end = file.find(END)
        file.putShort(end + 8, 3)
        file.putShort(end + 10, 3)

        assertThrows<IOException> { file.entries() }
    }

    @Test
    fun `a record running past the central directory is refused`() {
        val file = zip()
        file.putShort(file.find(CENTRAL) + 28, 0xFFFF)

        assertThrows<IOException> { file.entries() }
    }

    @Test
    fun `an end record whose comment runs past the file is not one`() {
        val file = zip()
        file.putShort(file.find(END) + 20, 10)

        assertThrows<IOException> { file.entries() }
    }

    @Test
    fun `a truncated file is refused`() {
        val file = zip()
        val truncated = file.copyOfRange(file.find(LOCAL) + 100, file.size)

        assertThrows<IOException> { truncated.entries() }
    }

    private fun ByteArray.entries() = RangeZip(Ranges(this)::read, size.toLong()).entries

    private fun ByteArray.find(signature: ByteArray) =
        indices.first { at -> signature.indices.all { getOrNull(at + it) == signature[it] } }

    private fun ByteArray.putShort(at: Int, value: Int) {
        this[at] = value.toByte()
        this[at + 1] = (value shr 8).toByte()
    }

    private fun ByteArray.putInt(at: Int, value: Int) {
        putShort(at, value and 0xFFFF)
        putShort(at + 2, value ushr 16)
    }

    private companion object {
        val LOCAL = byteArrayOf(0x50, 0x4b, 3, 4)
        val CENTRAL = byteArrayOf(0x50, 0x4b, 1, 2)
        val END = byteArrayOf(0x50, 0x4b, 5, 6)
    }
}
