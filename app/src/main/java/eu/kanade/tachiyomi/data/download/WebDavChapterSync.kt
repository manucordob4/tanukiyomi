package eu.kanade.tachiyomi.data.download

import com.hippo.unifile.UniFile
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.backup.create.WebDavBackupClient
import eu.kanade.tachiyomi.data.backup.create.fileUrl
import eu.kanade.tachiyomi.data.backup.create.folderUrl
import eu.kanade.tachiyomi.data.backup.create.uniFileBody
import eu.kanade.tachiyomi.source.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okhttp3.HttpUrl
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.manga.model.Manga
import java.io.IOException

/**
 * Tanukiyomi-specific file
 * Mirrors downloaded CBZ chapters to `<WebDAV folder>/Chapters/<source>/<entry>/` on the backup WebDAV server, and
 * saves a chapter from there instead of its source when it was already uploaded, e.g. from another device.
 */
@Inject
@SingleIn(AppScope::class)
class WebDavChapterSync(
    private val backupPreferences: BackupPreferences,
    private val webDav: WebDavBackupClient,
    private val provider: DownloadProvider,
) {

    val isEnabled: Boolean
        get() = backupPreferences.syncChaptersToWebDav.get() && backupPreferences.webDavUrl.get().isNotBlank()

    /** Uploads the CBZ chapters of [manga] the WebDAV folder lacks. A remote file is never replaced or deleted. */
    suspend fun upload(manga: Manga, source: Source) = withContext(Dispatchers.IO) {
        val mangaDir = provider.findMangaDir(manga.ogTitle, source) ?: return@withContext
        val localFiles = mangaDir.listFiles().orEmpty().filter { it.isFile }.associateBy { it.name.orEmpty() }
        if (chaptersToUpload(localFiles.keys, emptySet()).isEmpty()) return@withContext

        val server = webDav.serverUrl()
        val folderPath = remoteFolder(manga, source)
        val folder = folderUrl(server, folderPath)
        val remoteNames = webDav.listFiles(folder) ?: webDav.createFolder(server, folderPath)
        chaptersToUpload(localFiles.keys, remoteNames).forEach { name ->
            uploadFile(localFiles.getValue(name), folder, name)
        }
    }

    // Uploading under a temporary name first keeps a cut upload from looking like a finished chapter.
    private suspend fun uploadFile(file: UniFile, folder: HttpUrl, name: String) = with(webDav) {
        val partial = fileUrl(folder, "$name$PARTIAL_SUFFIX")
        val move = request(partial)
            .header("Destination", fileUrl(folder, name).toString())
            .header("Overwrite", "F")
            .method("MOVE", null)
            .build()
        var moved = false
        try {
            execute(request(partial).put(uniFileBody(file)).build()).use { it.requireSuccess() }
            execute(move).use { response ->
                // 412: the chapter appeared meanwhile, so it's kept and the partial copy goes
                if (response.code != 412) response.requireSuccess()
                moved = response.isSuccessful
            }
        } finally {
            if (!moved) withContext(NonCancellable) { deletePartial(partial) }
        }
    }

    // Best effort: a partial copy left behind is overwritten by the next upload of the chapter.
    private suspend fun deletePartial(partial: HttpUrl) = with(webDav) {
        try {
            execute(request(partial).delete().build()).close()
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e)
        }
    }

    /**
     * Saves the chapter uploaded as `<chapterDirName>.cbz` into [mangaDir].
     *
     * @return false when the WebDAV folder doesn't have it.
     */
    suspend fun download(manga: Manga, source: Source, mangaDir: UniFile, chapterDirName: String): Boolean =
        withContext(Dispatchers.IO) {
            val name = "$chapterDirName.cbz"
            val url = fileUrl(folderUrl(webDav.serverUrl(), remoteFolder(manga, source)), name)
            with(webDav) {
                execute(request(url).get().build()).use { response ->
                    if (response.code == 404) return@withContext false
                    response.requireSuccess()

                    val tmpName = name + Downloader.TMP_DIR_SUFFIX
                    mangaDir.findFile(tmpName)?.delete()
                    val tmpFile = mangaDir.createFile(tmpName) ?: throw IOException("Couldn't create $tmpName")
                    try {
                        runInterruptible { tmpFile.openOutputStream().use { response.body.byteStream().copyTo(it) } }
                        if (!tmpFile.renameTo(name)) throw IOException("Couldn't rename $tmpName")
                    } catch (e: Throwable) {
                        tmpFile.delete()
                        throw e
                    }
                }
            }
            true
        }

    private fun remoteFolder(manga: Manga, source: Source): String = remoteChapterFolder(
        backupPreferences.webDavFolder.get(),
        provider.getSourceDirName(source),
        provider.getMangaDirName(manga.ogTitle),
    )
}

// Category folders are left out so the path is the same on every device.
internal fun remoteChapterFolder(webDavFolder: String, sourceDirName: String, mangaDirName: String): String =
    "$webDavFolder/Chapters/$sourceDirName/$mangaDirName"

// shortcut: chapters saved as folders, not CBZ, aren't uploaded; zip them on upload if someone needs it.
internal fun chaptersToUpload(localNames: Collection<String>, remoteNames: Collection<String>): List<String> {
    val remote = remoteNames.toSet()
    return localNames.filter { it.endsWith(".cbz") && it !in remote }.sorted()
}

private const val PARTIAL_SUFFIX = ".part"
