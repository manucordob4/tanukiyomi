package eu.kanade.tachiyomi.data.sync.service

import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.buffer
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException

/**
 * Tanukiyomi-specific file
 */
class WebDavSyncTest {

    private val local = SyncData(backup = Backup(listOf(BackupManga(source = 1, url = "local"))))
    private val remote = SyncData(backup = Backup(listOf(BackupManga(source = 1, url = "remote"))))
    private val merged = SyncData(backup = Backup(emptyList()))

    private class Server(private val answers: ArrayDeque<String?>, private val file: RemoteSyncFile) {
        val downloads = mutableListOf<String>()
        val uploads = mutableListOf<Pair<SyncData, Pair<String, String>?>>()

        suspend fun download(ifNoneMatch: String): RemoteSyncFile = file.also { downloads += ifNoneMatch }

        suspend fun upload(data: SyncData, precondition: Pair<String, String>?): String? {
            uploads += data to precondition
            return answers.removeFirst()
        }
    }

    private suspend fun Server.sync(lastEtag: String) =
        syncThroughFile(local, lastEtag, ::download, ::upload, merge = { _, _ -> merged })

    @Test
    fun `merges a file another device wrote and uploads it on its ETag`() = runTest {
        val server = Server(ArrayDeque(listOf("\"2\"")), RemoteSyncFile.Found(remote, "\"1\""))

        val outcome = server.sync(lastEtag = "\"0\"")!!

        outcome.data shouldBe merged
        outcome.changed shouldBe true
        outcome.etag shouldBe "\"2\""
        server.uploads.single() shouldBe (merged to ("If-Match" to "\"1\""))
    }

    @Test
    fun `creates a missing file only if it is still missing`() = runTest {
        val server = Server(ArrayDeque(listOf("\"1\"")), RemoteSyncFile.Missing)

        val outcome = server.sync(lastEtag = "")!!

        outcome.changed shouldBe false
        server.uploads.single() shouldBe (local to ("If-None-Match" to "*"))
    }

    @Test
    fun `uploads the local library unmerged over the file this device wrote last`() = runTest {
        val unchanged = Server(ArrayDeque(listOf("\"2\"")), RemoteSyncFile.Unchanged)
        unchanged.sync(lastEtag = "\"1\"")!!.changed shouldBe false
        unchanged.downloads.single() shouldBe "\"1\""
        unchanged.uploads.single() shouldBe (local to ("If-Match" to "\"1\""))

        // A server that ignores If-None-Match
        val ignoring = Server(ArrayDeque(listOf("\"2\"")), RemoteSyncFile.Found(remote, "\"1\""))
        ignoring.sync(lastEtag = "\"1\"")!!.data shouldBe local
    }

    @Test
    fun `starts over after a failed precondition and gives up after the last attempt`() = runTest {
        val retried = Server(ArrayDeque(listOf(null, "\"3\"")), RemoteSyncFile.Found(remote, "\"1\""))
        retried.sync(lastEtag = "")!!.etag shouldBe "\"3\""
        retried.downloads.size shouldBe 2

        val lost = Server(ArrayDeque(List(MAX_SYNC_ATTEMPTS) { null }), RemoteSyncFile.Found(remote, "\"1\""))
        lost.sync(lastEtag = "") shouldBe null
        lost.uploads.size shouldBe MAX_SYNC_ATTEMPTS
    }

    @Test
    fun `uploads without a condition when the server only has a weak ETag`() = runTest {
        val server = Server(ArrayDeque(listOf("")), RemoteSyncFile.Found(remote, "W/\"1\""))

        server.sync(lastEtag = "")

        server.uploads.single().second shouldBe null
    }

    @Test
    fun `stops reading past the size cap`() {
        val source = Buffer().write(ByteArray(10))

        Buffer().write(ByteArray(10)).capped(10) { IOException("too large") }.buffer().readByteArray().size shouldBe 10
        assertThrows<IOException> { source.capped(9) { IOException("too large") }.buffer().readByteArray() }
    }
}
