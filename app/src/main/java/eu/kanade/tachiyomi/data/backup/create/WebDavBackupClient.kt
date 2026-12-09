package eu.kanade.tachiyomi.data.backup.create

import android.content.Context
import com.hippo.unifile.UniFile
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import okio.source
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.i18n.tnk.TNKMR
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Tanukiyomi-specific file
 * Copies automatic backups to a WebDAV folder, keeps only the newest [BackupCreator.MAX_AUTO_BACKUPS] there and
 * lists and downloads them for restoring.
 */
@Inject
class WebDavBackupClient(
    private val context: Context,
    private val backupPreferences: BackupPreferences,
) {

    // Redirects are followed by hand: OkHttp turns a redirected PUT into a GET and drops PROPFIND on a 307 or 308.
    private val client = OkHttpClient.Builder()
        .connectTimeout(30.seconds)
        .readTimeout(2.minutes)
        .writeTimeout(2.minutes)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    suspend fun testConnection() = withContext(Dispatchers.IO) {
        execute(propfind(serverUrl(), depth = 0)).use { it.requireSuccess() }
    }

    suspend fun upload(file: UniFile) = withContext(Dispatchers.IO) {
        val server = serverUrl()
        val folderName = backupPreferences.webDavFolder.get()
        val folder = folderUrl(server, folderName)
        val existing = listFiles(folder) ?: createFolder(server, folderName)
        val name = file.name!!

        val body = object : RequestBody() {
            override fun contentType() = BACKUP_MEDIA_TYPE
            override fun contentLength() = file.length()

            // Opens the file on each write so the body can be sent again after a redirect.
            override fun writeTo(sink: BufferedSink) {
                file.openInputStream().source().use { sink.writeAll(it) }
            }
        }
        execute(request(fileUrl(folder, name)).put(body).build()).use { it.requireSuccess() }

        backupsToDelete(existing + name).forEach { oldName ->
            execute(request(fileUrl(folder, oldName)).delete().build()).use {
                if (it.code != 404) it.requireSuccess()
            }
        }
    }

    /** Backup file names in the WebDAV folder, newest first. */
    suspend fun listBackups(): List<String> = withContext(Dispatchers.IO) {
        val folder = folderUrl(serverUrl(), backupPreferences.webDavFolder.get())
        val files = listFiles(folder) ?: throw WebDavException(context.stringResource(TNKMR.strings.webdav_error_not_found))
        files.filter { it.endsWith(BACKUP_EXTENSION) }.sortedDescending()
    }

    /** Downloads a backup to the cache, replacing the one downloaded before. */
    suspend fun download(name: String): File = withContext(Dispatchers.IO) {
        val folder = folderUrl(serverUrl(), backupPreferences.webDavFolder.get())
        // A fixed name keeps a file name sent by the server from reaching the file system.
        val target = File(context.cacheDir, "webdav_restore$BACKUP_EXTENSION")
        execute(request(fileUrl(folder, name)).get().build()).use { response ->
            response.requireSuccess()
            target.outputStream().use { response.body.byteStream().copyTo(it) }
        }
        target
    }

    /** Null when the folder doesn't exist. */
    private fun listFiles(folder: HttpUrl): List<String>? {
        return execute(propfind(folder, depth = 1)).use { response ->
            if (response.code == 404) return null
            response.requireSuccess()
            parsePropfindFileNames(response.body.string(), response.request.url)
        }
    }

    private fun createFolder(server: HttpUrl, folder: String): List<String> {
        val segments = folder.split('/').filter { it.isNotBlank() }
        for (depth in 1..segments.size) {
            val url = folderUrl(server, segments.take(depth).joinToString("/"))
            execute(request(url).method("MKCOL", null).build()).use {
                // 405 means it already exists
                if (it.code != 405) it.requireSuccess()
            }
        }
        return emptyList()
    }

    private fun serverUrl(): HttpUrl {
        return backupPreferences.webDavUrl.get().trim().toHttpUrlOrNull()
            ?: throw WebDavException(context.stringResource(TNKMR.strings.webdav_error_invalid_url))
    }

    private fun request(url: HttpUrl): Request.Builder {
        val username = backupPreferences.webDavUsername.get().trim()
        return Request.Builder().url(url).apply {
            if (username.isNotEmpty()) {
                header("Authorization", Credentials.basic(username, backupPreferences.webDavPassword.get()))
            }
        }
    }

    private fun propfind(url: HttpUrl, depth: Int): Request {
        return request(url)
            .header("Depth", depth.toString())
            .method("PROPFIND", PROPFIND_BODY.toRequestBody(XML_MEDIA_TYPE))
            .build()
    }

    private fun execute(request: Request): Response {
        var current = request
        repeat(MAX_REDIRECTS) {
            val response = client.newCall(current).execute()
            val location = response.header("Location")
            if (response.code !in REDIRECT_CODES || location == null) return response
            response.close()

            val target = current.url.resolve(location) ?: throw IOException("Invalid redirect to $location")
            current = current.newBuilder()
                .url(target)
                .apply { if (!redirectKeepsCredentials(request.url, target)) removeHeader("Authorization") }
                .build()
        }
        throw IOException("Too many redirects")
    }

    private fun Response.requireSuccess() {
        if (isSuccessful) return
        val message = when (code) {
            401, 403 -> context.stringResource(TNKMR.strings.webdav_error_unauthorized)
            404 -> context.stringResource(TNKMR.strings.webdav_error_not_found)
            507 -> context.stringResource(TNKMR.strings.webdav_error_storage_full)
            else -> context.stringResource(TNKMR.strings.webdav_error_http, code)
        }
        throw WebDavException(message)
    }

    private class WebDavException(message: String) : IOException(message)
}

/** Credentials only follow a redirect to the same host, and never from https down to plain http. */
internal fun redirectKeepsCredentials(original: HttpUrl, target: HttpUrl): Boolean {
    return target.host == original.host && (target.isHttps || !original.isHttps)
}

/** The folder as a collection URL, ending in a slash. */
internal fun folderUrl(server: HttpUrl, folder: String): HttpUrl {
    return server.newBuilder()
        .apply { folder.split('/').filter { it.isNotBlank() }.forEach { addPathSegment(it.trim()) } }
        .addPathSegment("")
        .build()
}

internal fun fileUrl(folder: HttpUrl, name: String): HttpUrl = folder.newBuilder().addPathSegment(name).build()

/** Names of the files, not folders, in a PROPFIND multistatus response. */
internal fun parsePropfindFileNames(xml: String, requestUrl: HttpUrl): List<String> {
    // Servers pick their own prefix for the DAV: namespace, or none, so elements are matched by local name.
    fun Element.descendants(localName: String) =
        getAllElements().filter { it.tagName().substringAfter(':').equals(localName, ignoreCase = true) }

    return Jsoup.parse(xml, "", Parser.xmlParser())
        .descendants("response")
        .filter { it.descendants("collection").isEmpty() }
        .mapNotNull { response ->
            val href = response.descendants("href").firstOrNull()?.text()?.trim() ?: return@mapNotNull null
            requestUrl.resolve(href)?.pathSegments?.lastOrNull { it.isNotEmpty() }
        }
}

/** Automatic backups past the newest [BackupCreator.MAX_AUTO_BACKUPS], which the file names order by date. */
internal fun backupsToDelete(names: Collection<String>): List<String> {
    return names
        .filter { BackupCreator.FILENAME_REGEX.matches(it) }
        .distinct()
        .sortedDescending()
        .drop(BackupCreator.MAX_AUTO_BACKUPS)
}

private const val BACKUP_EXTENSION = ".tachibk"
private const val MAX_REDIRECTS = 5
private val REDIRECT_CODES = setOf(301, 302, 307, 308)
private val BACKUP_MEDIA_TYPE = "application/octet-stream".toMediaType()
private val XML_MEDIA_TYPE = "application/xml; charset=utf-8".toMediaType()
private const val PROPFIND_BODY =
    """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/></d:prop></d:propfind>"""
