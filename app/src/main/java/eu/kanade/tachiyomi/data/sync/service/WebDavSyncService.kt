package eu.kanade.tachiyomi.data.sync.service

import android.content.Context
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.create.WebDavBackupClient
import eu.kanade.tachiyomi.data.backup.create.fileUrl
import eu.kanade.tachiyomi.data.backup.create.folderUrl
import eu.kanade.tachiyomi.data.backup.decodeBackup
import eu.kanade.tachiyomi.data.sync.SyncNotifier
import eu.kanade.tachiyomi.util.system.UserFacingException
import eu.kanade.tachiyomi.util.system.notificationMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import logcat.logcat
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import okio.Buffer
import okio.ForwardingSource
import okio.Source
import okio.buffer
import okio.gzip
import okio.sink
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import java.io.File
import java.io.IOException

/**
 * Tanukiyomi-specific file
 * Syncs the library through one file in the WebDAV backup folder: downloads it, merges it with the local library and
 * uploads the result only if no other device replaced the file in between.
 */
class WebDavSyncService(
    context: Context,
    json: Json,
    syncPreferences: SyncPreferences,
    private val notifier: SyncNotifier,
    private val protoBuf: ProtoBuf,
    private val webDav: WebDavBackupClient,
    private val backupPreferences: BackupPreferences,
) : SyncService(context, json, syncPreferences) {

    override suspend fun doSync(syncData: SyncData, full: Boolean, itemsMode: Boolean, knownFields: String?): SyncResult {
        return try {
            val outcome = withContext(Dispatchers.IO) {
                val url = webDavSyncFileUrl(webDav, backupPreferences)
                syncThroughFile(
                    local = syncData,
                    lastEtag = syncPreferences.webDavSyncEtag.get(),
                    download = { download(url, it) },
                    upload = { data, precondition -> upload(url, data, precondition) },
                    merge = ::mergeSyncData,
                ) ?: throw UserFacingException(context.stringResource(TNKMR.strings.sync_webdav_error_conflict))
            }
            syncPreferences.webDavSyncEtag.set(outcome.etag)
            SyncResult(outcome.data.backup, changed = outcome.changed, protocolV2 = false)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.ERROR) { "WebDAV sync failed: ${e.javaClass.simpleName}" }
            notifier.showSyncError(e.notificationMessage(context))
            SyncResult(null, changed = false, protocolV2 = false, failure = e)
        } catch (e: OutOfMemoryError) {
            notifier.showSyncError(context.stringResource(TNKMR.strings.sync_error_out_of_memory))
            SyncResult(null, changed = false, protocolV2 = false, failure = e)
        }
    }

    private suspend fun download(url: HttpUrl, ifNoneMatch: String): RemoteSyncFile = with(webDav) {
        // Keeps OkHttp from unzipping the file when a server labels the .gz with Content-Encoding.
        val request = request(url).get()
            .header("Accept-Encoding", "identity")
            .apply { if (ifNoneMatch.isNotEmpty()) header("If-None-Match", ifNoneMatch) }
            .build()
        execute(request).use { response ->
            when (response.code) {
                404 -> {
                    val folderName = backupPreferences.webDavFolder.get()
                    listFiles(folderUrl(serverUrl(), folderName)) ?: createFolder(serverUrl(), folderName)
                    RemoteSyncFile.Missing
                }
                304 -> RemoteSyncFile.Unchanged
                else -> {
                    response.requireSuccess()
                    val tooLarge = { UserFacingException(context.stringResource(TNKMR.strings.sync_webdav_error_too_large)) }
                    val backup = try {
                        runInterruptible {
                            response.body.source().gzip().capped(MAX_SYNC_FILE_BYTES, tooLarge).buffer()
                                .use { decodeBackup(it, protoBuf) }
                        }
                    } catch (e: SerializationException) {
                        throw UserFacingException(context.stringResource(TNKMR.strings.sync_webdav_error_unreadable), e)
                    }
                    RemoteSyncFile.Found(SyncData(backup = backup), response.header("ETag").orEmpty())
                }
            }
        }
    }

    /** @return the new ETag, empty when the server gives none, or null when the precondition failed. */
    private suspend fun upload(url: HttpUrl, data: SyncData, precondition: Pair<String, String>?): String? = with(webDav) {
        val backup = checkNotNull(data.backup)
        val body = BackupRequestBody(backup, protoBuf, gzip = true)
        if (body.metaBytes.isEmpty() && backup.backupManga.isEmpty()) {
            throw UserFacingException(context.stringResource(MR.strings.empty_backup_error))
        }
        // Written to a file first: some WebDAV servers refuse a chunked PUT, and a redirect needs the body again.
        val file = File.createTempFile("webdav_sync_", ".proto.gz", context.cacheDir)
        try {
            runInterruptible { file.sink().buffer().use { body.writeTo(it) } }
            val request = request(url).put(file.asRequestBody(SYNC_MEDIA_TYPE))
                .apply { precondition?.let { (name, value) -> header(name, value) } }
                .build()
            val etag = execute(request).use { response ->
                if (response.code == 412) return null
                response.requireSuccess()
                response.header("ETag")
            }
            // shortcut: another device could write between the PUT and this HEAD; only servers that answer a PUT
            // without an ETag get here.
            etag ?: execute(request(url).head().build()).use { it.header("ETag").orEmpty() }
        } finally {
            file.delete()
        }
    }
}

internal sealed interface RemoteSyncFile {
    data object Missing : RemoteSyncFile

    /** The file is still the one this device last wrote. */
    data object Unchanged : RemoteSyncFile

    class Found(val data: SyncData, val etag: String) : RemoteSyncFile
}

internal class SyncFileOutcome(val data: SyncData, val changed: Boolean, val etag: String)

/**
 * Downloads the sync file, merges it into [local] unless this device wrote it last, and uploads the result on the
 * condition that the file is still the one downloaded. When another device wrote in between, starts over, up to
 * [MAX_SYNC_ATTEMPTS] times.
 *
 * @param upload returns the new ETag, or null when the server refused the precondition.
 * @return null when every attempt lost the race.
 */
internal suspend fun syncThroughFile(
    local: SyncData,
    lastEtag: String,
    download: suspend (ifNoneMatch: String) -> RemoteSyncFile,
    upload: suspend (SyncData, precondition: Pair<String, String>?) -> String?,
    merge: (SyncData, SyncData) -> SyncData,
): SyncFileOutcome? {
    repeat(MAX_SYNC_ATTEMPTS) {
        val remote = download(lastEtag)
        // A server that ignores If-None-Match still sends the ETag of the file this device wrote.
        val writtenHere = remote is RemoteSyncFile.Unchanged ||
            (remote is RemoteSyncFile.Found && lastEtag.isNotEmpty() && remote.etag == lastEtag)
        val toUpload = if (remote is RemoteSyncFile.Found && !writtenHere) merge(local, remote.data) else local
        val precondition = when (remote) {
            RemoteSyncFile.Missing -> "If-None-Match" to "*"
            RemoteSyncFile.Unchanged -> ifMatch(lastEtag)
            is RemoteSyncFile.Found -> ifMatch(remote.etag)
        }
        val etag = upload(toUpload, precondition)
        if (etag != null) return SyncFileOutcome(toUpload, changed = toUpload !== local, etag = etag)
    }
    return null
}

// A weak ETag never passes If-Match, which compares strongly, so the upload goes without a condition.
private fun ifMatch(etag: String): Pair<String, String>? =
    etag.takeIf { it.isNotEmpty() && !it.startsWith("W/") }?.let { "If-Match" to it }

/** Fails with [tooLarge] once more than [limit] bytes were read. */
internal fun Source.capped(limit: Long, tooLarge: () -> IOException): Source = object : ForwardingSource(this) {
    private var total = 0L

    override fun read(sink: Buffer, byteCount: Long): Long {
        val read = super.read(sink, byteCount)
        if (read > 0) {
            total += read
            if (total > limit) throw tooLarge()
        }
        return read
    }
}

internal fun webDavSyncFileUrl(webDav: WebDavBackupClient, backupPreferences: BackupPreferences): HttpUrl =
    fileUrl(folderUrl(webDav.serverUrl(), backupPreferences.webDavFolder.get()), SYNC_FILE_NAME)

/** @return false when there was no sync file to delete. */
suspend fun deleteWebDavSyncFile(
    webDav: WebDavBackupClient,
    backupPreferences: BackupPreferences,
    syncPreferences: SyncPreferences,
): Boolean = withContext(Dispatchers.IO) {
    with(webDav) {
        execute(request(webDavSyncFileUrl(webDav, backupPreferences)).delete().build()).use { response ->
            syncPreferences.webDavSyncEtag.delete()
            if (response.code == 404) return@withContext false
            response.requireSuccess()
            true
        }
    }
}

internal const val MAX_SYNC_ATTEMPTS = 3

// Decompressed, so a small file that inflates without end is cut off too.
private const val MAX_SYNC_FILE_BYTES = 256L * 1024 * 1024
private const val SYNC_FILE_NAME = "tanukiyomi_sync.proto.gz"
private val SYNC_MEDIA_TYPE = "application/gzip".toMediaType()
