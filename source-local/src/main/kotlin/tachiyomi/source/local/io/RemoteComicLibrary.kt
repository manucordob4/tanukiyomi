// Adapted from https://github.com/HaoweiLi97/mihon_img_upscale
// Copyright HaoweiLi97, Apache-2.0
package tachiyomi.source.local.io

import android.content.Context
import android.net.Uri
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import logcat.LogPriority
import org.json.JSONObject
import tachiyomi.core.common.util.system.KeystoreSecret
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.storage.service.StoragePreferences
import java.io.File
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

/**
 * Tanukiyomi-specific file
 * The WebDAV and SMB shares of the Files tab: their saved connections, listings and files.
 */
@Inject
@SingleIn(AppScope::class)
class RemoteComicLibrary(private val context: Context, private val preferences: StoragePreferences) {
    private val webDav = RemoteWebDav()
    private val smb = RemoteSmb()
    private val secret = KeystoreSecret("files_remote_password")

    /** The last saved value read per protocol, so the Keystore decrypts each password once. */
    private val readConnections = ConcurrentHashMap<RemoteComicProtocol, Pair<String, RemoteComicConnection?>>()

    init {
        // A reader that was killed couldn't delete its downloads
        File(context.cacheDir, DOWNLOADS).deleteRecursively()
    }

    private fun preference(protocol: RemoteComicProtocol) = when (protocol) {
        RemoteComicProtocol.WebDav -> preferences.filesWebDav
        RemoteComicProtocol.Smb -> preferences.filesSmb
    }

    fun connection(protocol: RemoteComicProtocol): RemoteComicConnection? = read(protocol, preference(protocol).get())

    fun changes(protocol: RemoteComicProtocol): Flow<RemoteComicConnection?> =
        preference(protocol).changes().map { read(protocol, it) }

    fun save(connection: RemoteComicConnection) {
        val password = if (connection.password.isEmpty()) "" else secret.encrypt(connection.password)
        val data = JSONObject()
            .put("address", connection.address)
            .put("username", connection.username)
            .put("password", password)
            .put("domain", connection.domain)
            .toString()
        readConnections[connection.protocol] = data to connection
        preference(connection.protocol).set(data)
        if (connection.protocol == RemoteComicProtocol.Smb) smb.closeShares()
    }

    /** Signing out of an SMB share talks to the server, so this isn't for the main thread. */
    fun remove(protocol: RemoteComicProtocol) {
        preference(protocol).delete()
        if (protocol == RemoteComicProtocol.Smb) smb.closeShares()
    }

    private fun read(protocol: RemoteComicProtocol, saved: String): RemoteComicConnection? {
        readConnections[protocol]?.let { (value, connection) -> if (value == saved) return connection }
        return decode(protocol, saved).also { readConnections[protocol] = saved to it }
    }

    private fun decode(protocol: RemoteComicProtocol, saved: String): RemoteComicConnection? {
        if (saved.isEmpty()) return null
        return try {
            val data = JSONObject(saved)
            val password = data.optString("password").takeIf { it.isNotEmpty() }?.let(::decryptPassword).orEmpty()
            RemoteComicConnection.create(
                protocol,
                data.getString("address"),
                data.optString("username"),
                password,
                data.optString("domain"),
            )
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Couldn't read the saved ${protocol.label} connection" }
            null
        }
    }

    /** A password the Keystore lost, as with a restored backup, is asked for again rather than losing the share. */
    private fun decryptPassword(stored: String): String = try {
        secret.decrypt(stored)
    } catch (e: Exception) {
        logcat(LogPriority.WARN) { "Couldn't decrypt a share password: ${e.javaClass.simpleName}" }
        ""
    }

    /** The comics, page images and folders in [path], folders first. */
    suspend fun list(connection: RemoteComicConnection, path: List<String>): List<RemoteComicEntry> {
        require(path.all(::isRemotePathComponent))
        val entries = when (connection.protocol) {
            RemoteComicProtocol.WebDav -> withContext(Dispatchers.IO) { webDav.list(connection, path) }
            RemoteComicProtocol.Smb -> runInterruptible(Dispatchers.IO) { smb.list(connection, path) }
        }
        return entries.filter {
            isRemotePathComponent(it.name) && !it.name.startsWith('.') &&
                (it.directory || it.image || LocalBook.isComicName(it.name))
        }.sortedWith { first, second ->
            if (first.directory != second.directory) {
                if (first.directory) -1 else 1
            } else {
                first.name.compareToCaseInsensitiveNaturalOrder(second.name)
            }
        }
    }

    /** A URL of [LocalBook.REMOTE_PREFIX]: the connection is named by its id, never its credentials. */
    fun bookUrl(connection: RemoteComicConnection, path: List<String>, directory: Boolean): String =
        Uri.Builder().scheme(LocalBook.REMOTE_PREFIX.removeSuffix(":"))
            .authority(connection.protocol.id)
            .appendPath(connection.id)
            .appendPath(if (directory) DIRECTORY else ARCHIVE)
            .apply { path.forEach(::appendPath) }
            .build().toString()

    /** What [url] names, if its connection is still saved. */
    fun resolve(url: String): RemoteComicBook? {
        if (!LocalBook.isRemoteBook(url)) return null
        val uri = Uri.parse(url)
        val protocol = RemoteComicProtocol.entries.firstOrNull { it.id == uri.authority } ?: return null
        val connection = connection(protocol)?.takeIf { it.id == uri.pathSegments.firstOrNull() } ?: return null
        val directory = when (uri.pathSegments.getOrNull(1)) {
            DIRECTORY -> true
            ARCHIVE -> false
            else -> return null
        }
        val path = uri.pathSegments.drop(2).takeIf { it.all(::isRemotePathComponent) } ?: return null
        return RemoteComicBook(this, connection, path, directory)
    }

    internal fun openFile(connection: RemoteComicConnection, path: List<String>): InputStream =
        when (connection.protocol) {
            RemoteComicProtocol.WebDav -> webDav.open(connection, path)
            RemoteComicProtocol.Smb -> smb.open(connection, path)
        }

    internal suspend fun openArchive(
        connection: RemoteComicConnection,
        path: List<String>,
        keepOpen: Boolean,
    ): RemoteArchiveSource =
        when (connection.protocol) {
            RemoteComicProtocol.WebDav -> webDav.openArchive(connection, path)
            RemoteComicProtocol.Smb -> runInterruptible(Dispatchers.IO) { smb.openArchive(connection, path, keepOpen) }
        }

    /** Copies the whole file into the cache, for formats that can't be read by ranges. */
    internal suspend fun download(connection: RemoteComicConnection, path: List<String>): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, DOWNLOADS).apply { mkdirs() }
            val file = File.createTempFile("archive-", ".${path.last().substringAfterLast('.')}", dir)
            try {
                openFile(connection, path).use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                        }
                    }
                }
                file
            } catch (e: Throwable) {
                file.delete()
                throw e
            }
        }

    private companion object {
        const val DIRECTORY = "directory"
        const val ARCHIVE = "archive"
        const val DOWNLOADS = "files_remote_downloads"
    }
}

data class RemoteComicEntry(val name: String, val directory: Boolean, val modified: Long) {
    val image: Boolean get() = !directory && LocalBook.isImageName(name)
}

/** A folder or a comic file on a share. */
class RemoteComicBook internal constructor(
    private val library: RemoteComicLibrary,
    private val connection: RemoteComicConnection,
    val path: List<String>,
    val directory: Boolean,
) {
    val name: String get() = path.lastOrNull() ?: connection.address.substringAfterLast('/')

    suspend fun entries(): List<RemoteComicEntry> = library.list(connection, path)

    fun child(entry: RemoteComicEntry): RemoteComicBook = RemoteComicBook(library, connection, path + entry.name, entry.directory)

    fun url(): String = library.bookUrl(connection, path, directory)

    /** Opens [name] in this folder, or this file itself when [name] is null. */
    fun open(name: String? = null): InputStream = library.openFile(connection, if (name == null) path else path + name)

    /** [keepOpen] is for a reader that keeps the archive open between reads, rather than one quick read. */
    suspend fun openArchive(keepOpen: Boolean = true): RemoteArchiveSource = library.openArchive(connection, path, keepOpen)

    suspend fun download(): File = library.download(connection, path)
}
