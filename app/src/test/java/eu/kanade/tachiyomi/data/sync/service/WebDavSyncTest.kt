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

    private class Server(private val accepted: ArrayDeque<Boolean>, private val file: RemoteSyncFile) {
        var downloads = 0
        val uploads = mutableListOf<Pair<SyncData, Pair<String, String>?>>()

        suspend fun download(): RemoteSyncFile = file.also { downloads++ }

        suspend fun upload(data: SyncData, precondition: Pair<String, String>?): Boolean {
            uploads += data to precondition
            return accepted.removeFirst()
        }
    }

    private suspend fun Server.sync() = syncThroughFile(local, ::download, ::upload, merge = { _, _ -> merged })

    @Test
    fun `merges the remote file and uploads it on its ETag`() = runTest {
        val server = Server(ArrayDeque(listOf(true)), RemoteSyncFile.Found(remote, "\"1\""))

        val outcome = server.sync()!!

        outcome.data shouldBe merged
        outcome.changed shouldBe true
        server.uploads.single() shouldBe (merged to ("If-Match" to "\"1\""))
    }

    @Test
    fun `creates a missing file only if it is still missing`() = runTest {
        val server = Server(ArrayDeque(listOf(true)), RemoteSyncFile.Missing)

        val outcome = server.sync()!!

        outcome.changed shouldBe false
        server.uploads.single() shouldBe (local to ("If-None-Match" to "*"))
    }

    @Test
    fun `starts over after a failed precondition and gives up after the last attempt`() = runTest {
        val retried = Server(ArrayDeque(listOf(false, true)), RemoteSyncFile.Found(remote, "\"1\""))
        retried.sync()!!.data shouldBe merged
        retried.downloads shouldBe 2

        val lost = Server(ArrayDeque(List(MAX_SYNC_ATTEMPTS) { false }), RemoteSyncFile.Found(remote, "\"1\""))
        lost.sync() shouldBe null
        lost.uploads.size shouldBe MAX_SYNC_ATTEMPTS
    }

    @Test
    fun `uploads without a condition when the server only has a weak ETag`() = runTest {
        val server = Server(ArrayDeque(listOf(true)), RemoteSyncFile.Found(remote, "W/\"1\""))

        server.sync()

        server.uploads.single().second shouldBe null
    }

    @Test
    fun `stops reading past the size cap`() {
        val source = Buffer().write(ByteArray(10))

        Buffer().write(ByteArray(10)).capped(10) { IOException("too large") }.buffer().readByteArray().size shouldBe 10
        assertThrows<IOException> { source.capped(9) { IOException("too large") }.buffer().readByteArray() }
    }
}
