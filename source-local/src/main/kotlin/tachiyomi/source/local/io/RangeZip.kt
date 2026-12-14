package tachiyomi.source.local.io

import java.io.EOFException
import java.io.IOException
import java.util.zip.DataFormatException
import java.util.zip.Inflater

/**
 * Tanukiyomi-specific file
 * Reads a ZIP through byte ranges, so a remote comic's index and pages come over without the rest of the file.
 * Handles stored and deflated entries of a plain ZIP; anything else throws [UnsupportedZipException], for the
 * caller to download the whole file instead.
 */
class RangeZip(private val read: (offset: Long, data: ByteArray, length: Int) -> Int, private val size: Long) {

    class Entry internal constructor(
        val name: String,
        internal val method: Int,
        internal val compressedSize: Long,
        internal val size: Long,
        internal val headerOffset: Long,
    )

    class UnsupportedZipException(message: String) : IOException(message)

    /** The files of the archive, in the order of its central directory. */
    val entries: List<Entry> by lazy { readCentralDirectory() }

    fun bytes(entry: Entry): ByteArray {
        val header = readFully(entry.headerOffset, LOCAL_HEADER_SIZE)
        if (header.int(0) != LOCAL_HEADER_SIGNATURE) throw IOException("Bad local header for ${entry.name}")
        val dataOffset = entry.headerOffset + LOCAL_HEADER_SIZE + header.short(26) + header.short(28)
        val data = readFully(dataOffset, entry.compressedSize.toInt())
        return if (entry.method == STORED) data else inflate(data, entry)
    }

    private fun readCentralDirectory(): List<Entry> {
        val tailSize = minOf(size, (END_SIZE + MAX_COMMENT).toLong()).toInt()
        val tail = readFully(size - tailSize, tailSize)
        // The comment must end the file, which tells the record apart from its signature inside the comment
        val end = (tailSize - END_SIZE downTo 0).firstOrNull {
            tail.int(it) == END_SIGNATURE && it + END_SIZE + tail.short(it + 20) <= tailSize
        } ?: throw IOException("Not a ZIP file")
        val count = tail.short(end + 10)
        val directorySize = tail.uint(end + 12)
        val directoryOffset = tail.uint(end + 16)
        if (count == 0xFFFF || directorySize == 0xFFFFFFFFL || directoryOffset == 0xFFFFFFFFL) {
            throw UnsupportedZipException("ZIP64 archive")
        }
        if (directorySize > MAX_DIRECTORY_SIZE || directoryOffset + directorySize > size - tailSize + end) {
            throw IOException("Bad central directory size")
        }
        val directory = readFully(directoryOffset, directorySize.toInt())
        var at = 0
        return List(count) {
            if (at + CENTRAL_HEADER_SIZE > directory.size || directory.int(at) != CENTRAL_SIGNATURE) {
                throw IOException("Bad central directory")
            }
            val flags = directory.short(at + 8)
            if (flags and 1 != 0) throw UnsupportedZipException("Encrypted archive")
            val nameLength = directory.short(at + 28)
            val recordSize = CENTRAL_HEADER_SIZE + nameLength + directory.short(at + 30) + directory.short(at + 32)
            if (at + recordSize > directory.size) throw IOException("Bad central directory")
            val entry = Entry(
                name = String(
                    directory,
                    at + CENTRAL_HEADER_SIZE,
                    nameLength,
                    if (flags and UTF8 != 0) Charsets.UTF_8 else Charsets.ISO_8859_1,
                ),
                method = directory.short(at + 10),
                compressedSize = directory.uint(at + 20),
                size = directory.uint(at + 24),
                headerOffset = directory.uint(at + 42),
            )
            if (entry.compressedSize == 0xFFFFFFFFL || entry.size == 0xFFFFFFFFL || entry.headerOffset == 0xFFFFFFFFL) {
                throw UnsupportedZipException("ZIP64 entry ${entry.name}")
            }
            if (entry.method != STORED && entry.method != DEFLATED) {
                throw UnsupportedZipException("Compression method ${entry.method} in ${entry.name}")
            }
            if (entry.compressedSize > MAX_ENTRY_SIZE || entry.size > MAX_ENTRY_SIZE) {
                throw IOException("${entry.name} is too large")
            }
            at += recordSize
            entry
        }
    }

    private fun inflate(data: ByteArray, entry: Entry): ByteArray {
        val inflater = Inflater(true)
        try {
            inflater.setInput(data)
            val output = ByteArray(entry.size.toInt())
            var filled = 0
            while (filled < output.size) {
                val count = inflater.inflate(output, filled, output.size - filled)
                if (count == 0 && (inflater.finished() || inflater.needsInput())) break
                filled += count
            }
            if (filled != output.size) throw IOException("${entry.name} is truncated")
            return output
        } catch (e: DataFormatException) {
            throw IOException("${entry.name} is corrupt", e)
        } finally {
            inflater.end()
        }
    }

    private fun readFully(offset: Long, length: Int): ByteArray {
        if (offset < 0 || offset + length > size) throw EOFException("Range past the end of the ZIP")
        val data = ByteArray(length)
        var filled = 0
        while (filled < length) {
            val chunk = ByteArray(length - filled)
            val count = read(offset + filled, chunk, chunk.size)
            if (count <= 0) throw EOFException("ZIP ended early")
            chunk.copyInto(data, filled, 0, count)
            filled += count
        }
        return data
    }

    private fun ByteArray.short(at: Int) = (this[at].toInt() and 0xFF) or ((this[at + 1].toInt() and 0xFF) shl 8)

    private fun ByteArray.int(at: Int) = short(at) or (short(at + 2) shl 16)

    private fun ByteArray.uint(at: Int) = int(at).toLong() and 0xFFFFFFFFL

    private companion object {
        const val LOCAL_HEADER_SIGNATURE = 0x04034b50
        const val CENTRAL_SIGNATURE = 0x02014b50
        const val END_SIGNATURE = 0x06054b50
        const val LOCAL_HEADER_SIZE = 30
        const val CENTRAL_HEADER_SIZE = 46
        const val END_SIZE = 22
        const val MAX_COMMENT = 0xFFFF
        const val MAX_DIRECTORY_SIZE = 16L * 1024 * 1024

        /** Bounds what a page may allocate, as its sizes come from the file. */
        const val MAX_ENTRY_SIZE = 128L * 1024 * 1024
        const val STORED = 0
        const val DEFLATED = 8
        const val UTF8 = 1 shl 11
    }
}
