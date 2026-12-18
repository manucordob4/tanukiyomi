package eu.kanade.tachiyomi.data.backup.create

import android.content.Context
import com.hippo.unifile.UniFile
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.network.interceptor.CloudflareInterceptor
import eu.kanade.tachiyomi.util.system.UserFacingException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okhttp3.CookieJar
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import okio.BufferedSink
import okio.source
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.i18n.tnk.TNKMR
import java.io.File
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Tanukiyomi-specific file
 * Copies automatic backups to a WebDAV folder, keeps only the newest [BackupPreferences.numberOfAutoBackups] there and
 * lists and downloads them for restoring.
 */
@Inject
@SingleIn(AppScope::class)
class WebDavBackupClient(
    private val context: Context,
    private val backupPreferences: BackupPreferences,
    private val passwordStore: WebDavPasswordStore,
    networkHelper: NetworkHelper,
) {

    // Redirects are followed by hand: OkHttp turns a redirected PUT into a GET and drops PROPFIND on a 307 or 308.
    // The app's logger may print the Basic Auth header, its call timeout cuts long transfers, and its cookies and
    // Cloudflare handling are for sources.
    private val client = networkHelper.client.newBuilder()
        .apply {
            interceptors().removeAll { it is CloudflareInterceptor }
            networkInterceptors().removeAll { it is HttpLoggingInterceptor }
        }
        .cookieJar(CookieJar.NO_COOKIES)
        .cache(null)
        .callTimeout(Duration.ZERO)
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
        val name = file.name ?: throw IOException("Backup file has no name")

        execute(request(fileUrl(folder, name)).put(uniFileBody(file)).build()).use { it.requireSuccess() }

        backupsToDelete(existing + name, backupPreferences.numberOfAutoBackups.get()).forEach { oldName ->
            execute(request(fileUrl(folder, oldName)).delete().build()).use {
                if (it.code != 404) it.requireSuccess()
            }
        }
    }

    /** Backup file names in the WebDAV folder, newest first. */
    suspend fun listBackups(): List<String> = withContext(Dispatchers.IO) {
        val folder = folderUrl(serverUrl(), backupPreferences.webDavFolder.get())
        val files = listFiles(folder) ?: throw UserFacingException(context.stringResource(TNKMR.strings.webdav_error_not_found))
        files.filter { it.endsWith(BACKUP_EXTENSION) }.sortedDescending()
    }

    /** Downloads a backup to a unique cache file, removing previous WebDAV restore files first. */
    suspend fun download(name: String): File = withContext(Dispatchers.IO) {
        val folder = folderUrl(serverUrl(), backupPreferences.webDavFolder.get())
        cleanOldRestoreCache()
        val target = File.createTempFile("webdav_restore_", BACKUP_EXTENSION, context.cacheDir)
        try {
            execute(request(fileUrl(folder, name)).get().build()).use { response ->
                response.requireSuccess()
                runInterruptible { target.outputStream().use { response.body.byteStream().copyTo(it) } }
            }
            target
        } catch (e: Throwable) {
            target.delete()
            throw e
        }
    }

    private fun cleanOldRestoreCache() {
        context.cacheDir
            .listFiles { file -> file.name.startsWith("webdav_restore_") && file.name.endsWith(BACKUP_EXTENSION) }
            ?.forEach { it.delete() }
    }

    /** Null when the folder doesn't exist. */
    internal suspend fun listFiles(folder: HttpUrl): List<String>? {
        return execute(propfind(folder, depth = 1)).use { response ->
            if (response.code == 404) return null
            response.requireSuccess()
            val xml = readBoundedXml(response)
            parsePropfindFileNames(xml, response.request.url)
        }
    }

    private fun readBoundedXml(response: Response): String {
        val source = response.body.source()
        source.request(MAX_PROPFIND_BYTES + 1L)
        if (source.buffer.size > MAX_PROPFIND_BYTES) {
            throw UserFacingException(context.stringResource(TNKMR.strings.webdav_error_response_too_large))
        }
        return source.readUtf8()
    }

    internal suspend fun createFolder(server: HttpUrl, folder: String): List<String> {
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

    internal fun serverUrl(): HttpUrl {
        return backupPreferences.webDavUrl.get().trim().toHttpUrlOrNull()
            ?: throw UserFacingException(context.stringResource(TNKMR.strings.webdav_error_invalid_url))
    }

    internal fun request(url: HttpUrl): Request.Builder {
        val username = backupPreferences.webDavUsername.get().trim()
        return Request.Builder().url(url).apply {
            if (username.isNotEmpty()) {
                header("Authorization", Credentials.basic(username, passwordStore.get()))
            }
        }
    }

    private fun propfind(url: HttpUrl, depth: Int): Request {
        return request(url)
            .header("Depth", depth.toString())
            .method("PROPFIND", PROPFIND_BODY.toRequestBody(XML_MEDIA_TYPE))
            .build()
    }

    internal suspend fun execute(request: Request): Response {
        var current = request
        repeat(MAX_REDIRECTS) {
            val response = client.newCall(current).await()
            val location = response.header("Location")
            if (response.code !in REDIRECT_CODES || location == null) return response
            response.close()

            val target = current.url.resolve(location)
            if (target == null || !redirectKeepsCredentials(request.url, target)) {
                logcat(LogPriority.ERROR) { "Refusing WebDAV redirect to $location" }
                throw UserFacingException(context.stringResource(TNKMR.strings.webdav_error_redirect))
            }
            val destination = current.header("Destination")?.toHttpUrlOrNull()
            current = current.newBuilder()
                .url(target)
                .apply {
                    if (destination != null) {
                        header("Destination", redirectedDestination(current.url, target, destination).toString())
                    }
                }
                .build()
        }
        throw UserFacingException(context.stringResource(TNKMR.strings.webdav_error_redirect))
    }

    internal fun Response.requireSuccess() {
        if (isSuccessful) return
        val message = when (code) {
            401, 403 -> context.stringResource(TNKMR.strings.webdav_error_unauthorized)
            404 -> context.stringResource(TNKMR.strings.webdav_error_not_found)
            507 -> context.stringResource(TNKMR.strings.webdav_error_storage_full)
            else -> context.stringResource(TNKMR.strings.webdav_error_http, code)
        }
        throw UserFacingException(message)
    }
}

/** Redirects are only safe on the same host and port (or standard port 80→443 upgrade) without leaving https. */
internal fun redirectKeepsCredentials(original: HttpUrl, target: HttpUrl): Boolean {
    if (target.host != original.host) return false
    if (original.isHttps && !target.isHttps) return false
    val samePort = target.port == original.port
    val defaultUpgrade = !original.isHttps && target.isHttps &&
        original.port == HttpUrl.defaultPort(original.scheme) &&
        target.port == HttpUrl.defaultPort(target.scheme)
    return samePort || defaultUpgrade
}

/**
 * The MOVE [destination] moved the way a redirect from [from] to [to] moved the request: the new origin, and the
 * path prefix the redirect replaced swapped in.
 */
internal fun redirectedDestination(from: HttpUrl, to: HttpUrl, destination: HttpUrl): HttpUrl {
    val sameOrigin = destination.scheme == from.scheme && destination.host == from.host && destination.port == from.port
    if (!sameOrigin) return destination

    val fromSegments = from.encodedPathSegments
    val toSegments = to.encodedPathSegments
    val sharedSuffix = fromSegments.reversed().zip(toSegments.reversed()).takeWhile { (a, b) -> a == b }.size
    val fromPrefix = fromSegments.dropLast(sharedSuffix)
    val toPrefix = toSegments.dropLast(sharedSuffix)

    val destinationSegments = destination.encodedPathSegments
    val newSegments = if (destinationSegments.take(fromPrefix.size) == fromPrefix) {
        toPrefix + destinationSegments.drop(fromPrefix.size)
    } else {
        destinationSegments
    }
    return destination.newBuilder()
        .scheme(to.scheme)
        .host(to.host)
        .port(to.port)
        .encodedPath("/" + newSegments.joinToString("/"))
        .build()
}

/** The folder as a collection URL, ending in a slash. */
internal fun folderUrl(server: HttpUrl, folder: String): HttpUrl {
    return server.newBuilder()
        .apply { folder.split('/').filter { it.isNotBlank() }.forEach { addPathSegment(it.trim()) } }
        .addPathSegment("")
        .build()
}

internal fun fileUrl(folder: HttpUrl, name: String): HttpUrl = folder.newBuilder().addPathSegment(name).build()

internal fun uniFileBody(file: UniFile) = object : RequestBody() {
    override fun contentType() = BACKUP_MEDIA_TYPE
    override fun contentLength() = file.length()

    // Opens the file on each write so the body can be sent again after a redirect.
    override fun writeTo(sink: BufferedSink) {
        file.openInputStream().source().use { sink.writeAll(it) }
    }
}

/** Names of the files, not folders, in a PROPFIND multistatus response. */
internal fun parsePropfindFileNames(xml: String, requestUrl: HttpUrl): List<String> {
    // Servers pick their own prefix for the DAV: namespace, or none, so elements are matched by local name.
    fun Element.descendants(localName: String) =
        getAllElements().filter { it.tagName().substringAfter(':').equals(localName, ignoreCase = true) }

    val requestPathSegments = requestUrl.pathSegments.filter { it.isNotEmpty() }

    return Jsoup.parse(xml, "", Parser.xmlParser())
        .descendants("response")
        .filter { response ->
            if (response.descendants("collection").isNotEmpty()) return@filter false
            val statuses = response.descendants("propstat")
                .flatMap { it.descendants("status") }
                .map { it.text().trim() }
            statuses.isEmpty() || statuses.any { it.contains(" 2") }
        }
        .mapNotNull { response ->
            val href = response.descendants("href").firstOrNull()?.text()?.trim() ?: return@mapNotNull null
            val resolved = requestUrl.resolve(href) ?: return@mapNotNull null
            if (resolved.encodedPath.endsWith("/")) return@mapNotNull null
            val segments = resolved.pathSegments.filter { it.isNotEmpty() }
            if (segments == requestPathSegments) return@mapNotNull null
            val name = segments.lastOrNull() ?: return@mapNotNull null
            name.takeIf { it != "." && it != ".." && '/' !in it && '\\' !in it }
        }
}

/** Automatic backups past the newest [keep], which the file names order by date. */
internal fun backupsToDelete(names: Collection<String>, keep: Int): List<String> {
    return names
        .filter { BackupCreator.FILENAME_REGEX.matches(it) }
        .distinct()
        .sortedDescending()
        .drop(keep)
}

private const val BACKUP_EXTENSION = ".tachibk"
private const val MAX_REDIRECTS = 5
private const val MAX_PROPFIND_BYTES = 2 * 1024 * 1024
private val REDIRECT_CODES = setOf(301, 302, 307, 308)
private val BACKUP_MEDIA_TYPE = "application/octet-stream".toMediaType()
private val XML_MEDIA_TYPE = "application/xml; charset=utf-8".toMediaType()
private const val PROPFIND_BODY =
    """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/></d:prop></d:propfind>"""
