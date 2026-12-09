package eu.kanade.tachiyomi.data.backup

import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupReadingList
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlinx.serialization.SerializationException
import kotlinx.serialization.protobuf.ProtoBuf
import okio.Buffer
import okio.Source
import okio.Timeout
import okio.buffer
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException

/**
 * Tanukiyomi-specific file
 */
class DecodeBackupTest {

    private val parser = ProtoBuf

    @Test
    fun `a large library is decoded from a stream that never holds it whole`() {
        val entryCount = 20_000
        val source = LazyBackupSource(entryCount, chaptersPerEntry = 20, metadata = metadata())

        val backup = decodeBackup(source.buffer(), parser)

        backup.backupManga.size shouldBe entryCount
        backup.backupManga.last().url shouldBe "/manga/${entryCount - 1}"
        backup.backupManga.last().chapters.size shouldBe 20
        backup.backupCategories.map { it.name } shouldBe listOf("Reading")
        backup.backupReadingLists.map { it.name } shouldBe listOf("Saga")
        // Each pull asks for at most one entry's bytes, far less than the whole payload
        source.largestChunk shouldBeLessThan 64L * 1024
    }

    @Test
    fun `decoding a stream gives the same backup as decoding its bytes`() {
        val backup = metadata().copy(backupManga = (0 until 3).map(::entry))
        val bytes = parser.encodeToByteArray(Backup.serializer(), backup)

        val streamed = decodeBackup(Buffer().write(bytes), parser)

        parser.encodeToByteArray(Backup.serializer(), streamed) shouldBe bytes
    }

    @Test
    fun `content that isn't a backup is a serialization error`() {
        // An entry whose bytes are not a manga
        val notABackup = Buffer().writeByte(0x0A).writeByte(2).writeByte(0xFF).writeByte(0xFF)
        val html = Buffer().writeUtf8("<html><body>Error</body></html>")
        val json = Buffer().writeUtf8("""{"error":"bad request"}""")
        val zeroField = Buffer().writeByte(0x00)
        // Entry tag (0x0A) with length > 64 MiB (varint 128 MiB)
        val hugeLength = Buffer().writeByte(0x0A).writeByte(0x80).writeByte(0x80).writeByte(0x80).writeByte(0x40)

        assertThrows<SerializationException> { decodeBackup(notABackup, parser) }
        assertThrows<SerializationException> { decodeBackup(html, parser) }
        assertThrows<SerializationException> { decodeBackup(json, parser) }
        assertThrows<SerializationException> { decodeBackup(zeroField, parser) }
        assertThrows<SerializationException> { decodeBackup(hugeLength, parser) }
    }

    @Test
    fun `a stream cut short is a read failure, not bad content`() {
        val bytes = parser.encodeToByteArray(Backup.serializer(), metadata().copy(backupManga = listOf(entry(0))))
        // Inside the reading list, the last field
        val cut = Buffer().write(bytes, 0, bytes.size - 3)

        // An IOException, which SerializationException is not, so sync doesn't take it for bad content
        assertThrows<IOException> { decodeBackup(cut, parser) }
    }

    private fun metadata() = Backup(
        backupCategories = listOf(BackupCategory(name = "Reading", order = 1)),
        backupReadingLists = listOf(BackupReadingList(uid = 1, name = "Saga", lastModifiedAt = 1)),
    )

    private fun entry(index: Int, chapters: Int = 2) = BackupManga(
        source = 1,
        url = "/manga/$index",
        title = "Manga $index",
        description = "A description long enough to make the entry weigh something. ".repeat(4),
        chapters = (0 until chapters).map { BackupChapter(url = "/manga/$index/$it", name = "Chapter $it") },
    )

    /** Encodes the entries only as they are read, like a response body arriving from the network. */
    private inner class LazyBackupSource(
        private val entryCount: Int,
        private val chaptersPerEntry: Int,
        private val metadata: Backup,
    ) : Source {
        private val pending = Buffer()
        private var nextEntry = 0
        private var metadataWritten = false
        var largestChunk = 0L
            private set

        override fun read(sink: Buffer, byteCount: Long): Long {
            if (pending.exhausted()) refill()
            if (pending.exhausted()) return -1
            return pending.read(sink, byteCount)
        }

        private fun refill() {
            val writer = BackupWriter(pending, parser)
            when {
                nextEntry < entryCount -> writer.writeEntry(entry(nextEntry++, chaptersPerEntry))
                !metadataWritten -> {
                    writer.writeMetadata(metadata)
                    metadataWritten = true
                }
            }
            largestChunk = maxOf(largestChunk, pending.size)
        }

        override fun timeout() = Timeout.NONE

        override fun close() {}
    }
}
