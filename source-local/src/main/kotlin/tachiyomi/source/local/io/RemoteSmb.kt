// Adapted from https://github.com/HaoweiLi97/mihon_img_upscale
// Copyright HaoweiLi97, Apache-2.0
package tachiyomi.source.local.io

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mserref.NtStatus
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2Dialect
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.mssmb2.SMBApiException
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.auth.NtlmAuthenticator
import com.hierynomus.smbj.common.SMBRuntimeException
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.smbj.share.File
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.util.EnumSet
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * Tanukiyomi-specific file
 */

internal class RemoteSmb {
    private val client by lazy { createClient(socketTimeoutSeconds = 25) }

    private fun createClient(socketTimeoutSeconds: Long): SMBClient =
        SMBClient(
            SmbConfig.builder()
                .withDialects(
                    SMB2Dialect.SMB_2_0_2,
                    SMB2Dialect.SMB_2_1,
                    SMB2Dialect.SMB_3_0,
                    SMB2Dialect.SMB_3_0_2,
                    SMB2Dialect.SMB_3_1_1,
                )
                .withMultiProtocolNegotiate(false)
                .withAuthenticators(NtlmAuthenticator.Factory())
                .withEncryptData(true)
                .withTimeout(20, TimeUnit.SECONDS)
                .withSoTimeout(socketTimeoutSeconds, TimeUnit.SECONDS)
                .build(),
        )

    private val sharesLock = Any()
    private val shares = HashMap<String, SmbResources>()

    /**
     * Runs [block] on the one session kept per share for listings and short reads, opening it again if it
     * dropped: a session per call slowed thumbnails down, and some servers stall on many sessions at once.
     */
    private fun <T> withShare(settings: RemoteComicConnection, block: (DiskShare) -> T): T {
        val resources = sharedShare(settings)
        return try {
            block(resources.share)
        } catch (error: SMBRuntimeException) {
            if (!error.dropsSession()) throw error
            synchronized(sharesLock) { shares.remove(settings.shareKey(), resources) }
            runCatching { resources.close() }
            block(sharedShare(settings).share)
        }
    }

    private fun sharedShare(settings: RemoteComicConnection): SmbResources {
        val key = settings.shareKey()
        synchronized(sharesLock) { shares[key]?.takeIf { it.share.isConnected }?.let { return it } }
        // Connecting and signing in talk to the server, so they run outside the lock
        val opened = SmbResources().open(settings)
        val (kept, unused) = synchronized(sharesLock) {
            val current = shares[key]?.takeIf { it.share.isConnected }
            if (current != null) current to opened else opened to shares.put(key, opened)
        }
        unused?.let { runCatching { it.close() } }
        return kept
    }

    /** Signs out of the shares kept for listings, after their connection was changed or removed. */
    fun closeShares() {
        val closing = synchronized(sharesLock) { shares.values.toList().also { shares.clear() } }
        closing.forEach { runCatching { it.close() } }
    }

    // The password is part of it, so a changed one opens a new session
    private fun RemoteComicConnection.shareKey() = "$id:${password.hashCode()}"

    /** A request the server refused, such as for a missing file, leaves the session usable. */
    private fun SMBRuntimeException.dropsSession() = this !is SMBApiException || status in lostSession

    fun list(connection: RemoteComicConnection, path: List<String>): List<RemoteComicEntry> =
        withShare(connection) { share ->
            share.list(connection.sharePath(path)).map { file ->
                RemoteComicEntry(
                    file.fileName,
                    file.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value != 0L,
                    file.lastWriteTime.toEpochMillis(),
                )
            }
        }

    fun open(connection: RemoteComicConnection, path: List<String>): InputStream {
        val file = withShare(connection) { share -> share.openRead(connection.sharePath(path)) }
        val fileSize = try {
            file.fileInformation.standardInformation.endOfFile
        } catch (error: Throwable) {
            runCatching { file.close() }.exceptionOrNull()?.let(error::addSuppressed)
            throw error
        }
        // Positional reads, as the archive session does: smbj's own read-ahead stream stalled against some servers
        return object : InputStream() {
            private val size = fileSize
            private var position = 0L

            override fun read(): Int {
                val byte = ByteArray(1)
                return if (read(byte, 0, 1) == 1) byte[0].toInt() and 0xFF else -1
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (length == 0) return 0
                if (position >= size) return -1
                val count = try {
                    file.read(buffer, position, offset, minOf(length.toLong(), size - position).toInt())
                } catch (error: SMBRuntimeException) {
                    throw IOException("SMB read failed", error)
                }
                if (count <= 0) throw EOFException("SMB file ended before its reported size")
                position += count
                return count
            }

            override fun close() = file.close()
        }
    }

    /** [keepOpen] gives the archive a client of its own, for a reader that idles between reads. */
    fun openArchive(connection: RemoteComicConnection, path: List<String>, keepOpen: Boolean): RemoteArchiveSource {
        if (keepOpen) return openFile(connection, path, ::archiveSource)
        val file = withShare(connection) { share -> share.openRead(connection.sharePath(path)) }
        return try {
            archiveSource(file, file)
        } catch (error: Throwable) {
            runCatching { file.close() }.exceptionOrNull()?.let(error::addSuppressed)
            throw error
        }
    }

    private fun archiveSource(file: File, resources: AutoCloseable): RemoteArchiveSource {
        val info = file.fileInformation
        val fileSize = info.standardInformation.endOfFile
        if (fileSize < 0L) throw IOException("Invalid SMB archive size")

        return object : RemoteArchiveSource {
            override val size = fileSize
            override val cacheVersion: String? = info.basicInformation.let { basic ->
                val modified = basic.lastWriteTime.windowsTimeStamp
                val changed = basic.changeTime.windowsTimeStamp
                if (modified == 0L || changed == 0L) {
                    null
                } else {
                    "${info.internalInformation.indexNumber}:${basic.creationTime.windowsTimeStamp}:$modified:$changed"
                }
            }

            // SMBJ sends each positional read separately. Closing must wait for active reads.
            private val lifecycleLock = ReentrantReadWriteLock(true)
            private var closed = false

            override fun read(offset: Long, data: ByteArray, dataOffset: Int, length: Int): Int = lifecycleLock.read {
                require(offset >= 0L && dataOffset in 0..data.size && length in 0..data.size - dataOffset)
                if (closed) throw IOException("SMB archive is closed")
                if (offset >= size) return@read 0

                val count = minOf(length.toLong(), size - offset).toInt()
                var filled = 0
                try {
                    while (filled < count) {
                        val read = file.read(data, offset + filled, dataOffset + filled, count - filled)
                        if (read <= 0) throw EOFException("SMB archive ended before its reported size")
                        filled += read
                    }
                } catch (error: SMBRuntimeException) {
                    throw IOException("SMB archive read failed", error)
                }
                filled
            }

            override fun close() = lifecycleLock.write {
                if (closed) return@write
                closed = true
                resources.close()
            }
        }
    }

    /** Opens [path] on a client of its own, for a reader that keeps the file open between page reads. */
    private inline fun <T> openFile(
        connection: RemoteComicConnection,
        path: List<String>,
        wrap: (File, SmbResources) -> T,
    ): T {
        val resources = SmbResources()
        try {
            // The receive loop must stay connected while the reader is idle between requests.
            val smbClient = resources.own(createClient(socketTimeoutSeconds = 0))
            val share = resources.open(connection, smbClient).share
            val file = resources.own(share.openRead(connection.sharePath(path)))
            return wrap(file, resources)
        } catch (error: Throwable) {
            runCatching { resources.close() }.exceptionOrNull()?.let(error::addSuppressed)
            throw error
        }
    }

    private fun DiskShare.openRead(path: String): File = openFile(
        path,
        EnumSet.of(AccessMask.GENERIC_READ),
        null,
        SMB2ShareAccess.ALL,
        SMB2CreateDisposition.FILE_OPEN,
        null,
    )

    private fun RemoteComicConnection.sharePath(path: List<String>) =
        (endpoint.pathSegments.dropLastWhile(String::isEmpty).drop(1) + path).joinToString("\\")

    private inner class SmbResources : AutoCloseable {
        private val opened = mutableListOf<AutoCloseable>()
        lateinit var share: DiskShare
            private set

        fun <T : AutoCloseable> own(resource: T): T = resource.also(opened::add)

        /** Opens [share], closing what it opened if that fails. */
        fun open(settings: RemoteComicConnection, smbClient: SMBClient = client): SmbResources {
            try {
                // A client leases its connection to a server to each caller, and closing it ends one lease
                val connection = own(smbClient.connect(settings.endpoint.host, settings.endpoint.port))
                val authentication = if (settings.username.isEmpty() && settings.password.isEmpty()) {
                    AuthenticationContext.guest()
                } else {
                    AuthenticationContext(settings.username, settings.password.toCharArray(), settings.domain)
                }
                val session = own(connection.authenticate(authentication))
                share = own(session.connectShare(settings.endpoint.pathSegments.first())) as DiskShare
                return this
            } catch (error: Throwable) {
                runCatching { close() }.exceptionOrNull()?.let(error::addSuppressed)
                throw error
            }
        }

        override fun close() {
            var failure: Throwable? = null
            while (opened.isNotEmpty()) {
                try {
                    opened.removeAt(opened.lastIndex).close()
                } catch (error: Throwable) {
                    if (failure == null) failure = error else failure.addSuppressed(error)
                }
            }
            failure?.let { throw it }
        }
    }

    private companion object {
        val lostSession = setOf(
            NtStatus.STATUS_NETWORK_SESSION_EXPIRED,
            NtStatus.STATUS_USER_SESSION_DELETED,
            NtStatus.STATUS_NETWORK_NAME_DELETED,
        )
    }
}
