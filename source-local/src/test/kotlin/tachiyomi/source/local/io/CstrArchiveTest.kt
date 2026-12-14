package tachiyomi.source.local.io

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Tanukiyomi-specific file
 */
class CstrArchiveTest {

    private val cover = "cover".toByteArray()
    private val first = "page one".toByteArray()
    private val secondTop = "page two, top".toByteArray()
    private val secondBottom = "page two, bottom".toByteArray()
    private val thumbnail = "thumb".toByteArray()
    private val metadata = """{"title":"Test"}""".toByteArray()

    /** Two pages, the second split into two strips, with a cover, metadata and a thumbnail table. */
    private fun cstr(withCover: Boolean = true): ByteArray {
        val chunks = listOf(first to 100, secondTop to 60, secondBottom to 40)
        val indexOffset = 32 + if (withCover) 16 else 0
        val indexSize = 2 * (16 + 16) + chunks.size * 20
        val buffer = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("CSTR".toByteArray()).putShort(1).putShort((if (withCover) 3 else 1).toShort())
            .putInt(2).putInt(chunks.size).putLong(indexOffset.toLong()).putInt(indexSize).putInt(metadata.size)
        if (withCover) {
            buffer.putLong((indexOffset + indexSize + metadata.size).toLong()).putInt(cover.size)
                .putShort(10).putShort(14)
        }
        buffer.putInt(80).putInt(100).putInt(0).putInt(1)
        buffer.putInt(80).putInt(100).putInt(1).putInt(2)
        var offset = 0L
        chunks.forEach { (bytes, height) ->
            buffer.putInt(height).putInt(1).putLong(offset).putInt(bytes.size)
            offset += bytes.size
        }
        repeat(2) { page ->
            buffer.putShort(8).putShort(10).putInt(thumbnail.size).putLong(page * thumbnail.size.toLong())
        }
        buffer.put(metadata)
        if (withCover) buffer.put(cover)
        chunks.forEach { buffer.put(it.first) }
        repeat(2) { buffer.put(thumbnail) }
        return buffer.array().copyOf(buffer.position())
    }

    private fun archive(file: ByteArray) = CstrArchive(
        { offset, data, dataOffset, length ->
            val count = minOf(length, file.size - offset.toInt())
            file.copyInto(data, dataOffset, offset.toInt(), offset.toInt() + count)
            count
        },
        file.size.toLong(),
    )

    @Test
    fun `reads every strip in order and the cover`() {
        val archive = archive(cstr())

        assertEquals(listOf(first, secondTop, secondBottom).map { it.toList() }, archive.strips.map { archive.bytes(it).toList() })
        assertArrayEquals(cover, archive.cover())
    }

    @Test
    fun `falls back to the first strip without a cover`() {
        assertArrayEquals(first, archive(cstr(withCover = false)).cover())
    }

    @Test
    fun `reads from a file channel`() {
        val file = File.createTempFile("test", ".cstr").apply {
            deleteOnExit()
            writeBytes(cstr())
        }
        RandomAccessFile(file, "r").use { input ->
            val archive = CstrArchive.open(input.channel)
            assertArrayEquals(secondBottom, archive.bytes(archive.strips[2]))
        }
    }

    @Test
    fun `rejects a broken or truncated archive`() {
        val file = cstr()
        assertThrows<IOException> { archive(file.copyOf(file.size - 20)) }
        assertThrows<IOException> { archive(file.copyOf().also { it[0] = 'X'.code.toByte() }) }
        assertThrows<IOException> { archive(file.copyOf().also { it[4] = 2 }) }
    }

    @Test
    fun `recognises the extension`() {
        assertTrue(CstrArchive.isCstrName("Chapter 1.CSTR"))
        assertTrue(!CstrArchive.isCstrName("Chapter 1.cbz"))
    }
}
