// Adapted from https://github.com/HaoweiLi97/mihon_img_upscale
// Copyright HaoweiLi97, Apache-2.0
package tachiyomi.source.local.io

import android.content.Context
import android.os.ParcelFileDescriptor
import com.hippo.unifile.UniFile
import java.io.EOFException
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/**
 * Tanukiyomi-specific file
 * Reads a CSTR archive, the comic format of mihon_img_upscale: a little-endian index of pages, each made of
 * one or more stacked image strips (WebP, AVIF, PNG or JPEG), plus an optional cover. Only reading is supported.
 */
class CstrArchive(private val read: (offset: Long, data: ByteArray, length: Int) -> Int, private val size: Long) {

    /** An independently decodable image; a page taller than one image can hold is split into several. */
    class Strip internal constructor(internal val offset: Long, internal val size: Int)

    /** The strips of every page, top to bottom and page after page. */
    val strips: List<Strip>

    private val cover: Strip?

    init {
        val header = readFully(0, HEADER_SIZE)
        requireValid(header.int(0) == MAGIC && header.short(4) == 1)
        val flags = header.short(6)
        requireValid(flags and (FLAG_THUMBNAILS or FLAG_COVER).inv() == 0)
        val hasCover = flags and FLAG_COVER != 0
        val pageCount = header.int(8)
        val chunkCount = header.int(12)
        val indexOffset = header.long(16)
        val indexSize = header.int(24)
        val metadataSize = header.int(28).toLong() and 0xFFFFFFFFL
        val pageRecordSize = PAGE_SIZE + if (flags and FLAG_THUMBNAILS != 0) THUMBNAIL_SIZE else 0
        val expectedIndexOffset = HEADER_SIZE + if (hasCover) COVER_SIZE else 0
        requireValid(
            pageCount > 0 && chunkCount >= pageCount &&
                indexOffset == expectedIndexOffset.toLong() &&
                indexSize in 1..MAX_INDEX_SIZE &&
                indexSize.toLong() == pageCount.toLong() * pageRecordSize + chunkCount.toLong() * CHUNK_SIZE,
        )
        var payloadStart = indexOffset + indexSize + metadataSize
        cover = if (hasCover) {
            val descriptor = readFully(HEADER_SIZE.toLong(), COVER_SIZE)
            val coverSize = descriptor.int(8)
            requireValid(descriptor.long(0) == payloadStart && coverSize in 1..MAX_COVER_SIZE)
            Strip(payloadStart, coverSize).also { payloadStart += coverSize }
        } else {
            null
        }

        val index = readFully(indexOffset, indexSize)
        var nextChunk = 0
        repeat(pageCount) { page ->
            val at = page * PAGE_SIZE
            requireValid(index.int(at) > 0 && index.int(at + 4) > 0 && index.int(at + 8) == nextChunk)
            val pageChunks = index.int(at + 12)
            requireValid(pageChunks in 1..chunkCount - nextChunk)
            nextChunk += pageChunks
        }
        requireValid(nextChunk == chunkCount)
        val chunkTable = pageCount * PAGE_SIZE
        var nextOffset = 0L
        strips = List(chunkCount) { chunk ->
            val at = chunkTable + chunk * CHUNK_SIZE
            val chunkSize = index.int(at + 16)
            requireValid(
                index.int(at) > 0 && index.int(at + 4) in 1..CODECS && index.long(at + 8) == nextOffset &&
                    chunkSize in 1..MAX_CHUNK_SIZE,
            )
            Strip(payloadStart + nextOffset, chunkSize).also { nextOffset += chunkSize }
        }
        requireValid(payloadStart + nextOffset <= size)
    }

    fun bytes(strip: Strip): ByteArray = readFully(strip.offset, strip.size)

    /** The embedded cover, or else the top of the first page. */
    fun cover(): ByteArray = bytes(cover ?: strips.first())

    private fun readFully(offset: Long, length: Int): ByteArray {
        if (offset < 0 || offset + length > size) throw EOFException("Range past the end of the CSTR archive")
        val data = ByteArray(length)
        var filled = 0
        while (filled < length) {
            val chunk = ByteArray(length - filled)
            val count = read(offset + filled, chunk, chunk.size)
            if (count <= 0) throw EOFException("CSTR archive ended early")
            chunk.copyInto(data, filled, 0, count)
            filled += count
        }
        return data
    }

    private fun requireValid(valid: Boolean) {
        if (!valid) throw IOException("Invalid or unsupported CSTR archive")
    }

    private fun ByteArray.order() = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN)

    private fun ByteArray.short(at: Int) = order().getShort(at).toInt() and 0xFFFF

    private fun ByteArray.int(at: Int) = order().getInt(at)

    private fun ByteArray.long(at: Int) = order().getLong(at)

    companion object {
        const val EXTENSION = "cstr"

        private const val MAGIC = 0x52545343 // "CSTR"
        private const val HEADER_SIZE = 32
        private const val COVER_SIZE = 16
        private const val PAGE_SIZE = 16
        private const val CHUNK_SIZE = 20
        private const val THUMBNAIL_SIZE = 16
        private const val FLAG_THUMBNAILS = 1
        private const val FLAG_COVER = 2
        private const val CODECS = 4
        private const val MAX_INDEX_SIZE = 8 * 1024 * 1024
        private const val MAX_CHUNK_SIZE = 32 * 1024 * 1024
        private const val MAX_COVER_SIZE = 2 * 1024 * 1024

        fun isCstrName(name: String?): Boolean = name?.substringAfterLast('.', "").equals(EXTENSION, true)

        /** Positional reads, so pages can be read from several threads at once. */
        fun open(channel: FileChannel): CstrArchive =
            CstrArchive({ offset, data, length -> channel.read(ByteBuffer.wrap(data, 0, length), offset) }, channel.size())
    }
}

/** Opens a CSTR archive; the stream keeps the file open until it's closed. */
fun UniFile.openCstr(context: Context): ParcelFileDescriptor.AutoCloseInputStream =
    ParcelFileDescriptor.AutoCloseInputStream(
        context.contentResolver.openFileDescriptor(uri, "r") ?: throw IOException("Cannot open $name"),
    )
