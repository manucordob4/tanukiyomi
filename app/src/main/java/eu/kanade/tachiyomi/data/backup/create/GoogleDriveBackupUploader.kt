package eu.kanade.tachiyomi.data.backup.create

import android.content.Context
import android.content.Intent
import com.google.api.client.http.InputStreamContent
import com.google.api.services.drive.Drive
import com.google.api.services.drive.model.File
import com.hippo.unifile.UniFile
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.sync.service.GoogleDriveService
import eu.kanade.tachiyomi.data.sync.service.GoogleDriveSignInRequiredException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR

/**
 * Tanukiyomi-specific file
 * Copies a backup file to a visible folder in Google Drive and keeps only the newest [BackupPreferences.numberOfAutoBackups].
 */
@Inject
class GoogleDriveBackupUploader(
    private val context: Context,
    private val backupPreferences: BackupPreferences,
    // Lazy so the Drive client, which reads client_secrets.json, is only built when uploading
    private val googleDriveServiceLazy: Lazy<GoogleDriveService>,
) {

    suspend fun upload(file: UniFile) = withContext(Dispatchers.IO) {
        val drive = signedInDrive()
        val folderId = findOrCreateFolder(drive)
        val metadata = File().apply {
            name = file.name
            parents = listOf(folderId)
        }
        file.openInputStream().use {
            drive.files()
                .create(metadata, InputStreamContent("application/octet-stream", it))
                .setFields("id")
                .execute()
        }

        val uploaded = drive.files().list()
            .setQ("'$folderId' in parents and trashed = false")
            .setFields("files(id, name)")
            .execute()
            .files
        uploaded
            .filter { BackupCreator.FILENAME_REGEX.matches(it.name) }
            .sortedByDescending { it.name }
            .drop(backupPreferences.numberOfAutoBackups.get())
            .forEach { drive.files().delete(it.id).execute() }
    }

    /** The backups in the app's Drive folder, newest first. */
    suspend fun listBackups(): List<File> = withContext(Dispatchers.IO) {
        val drive = signedInDrive()
        val folderId = findOrCreateFolder(drive)
        drive.files().list()
            .setQ("'$folderId' in parents and trashed = false")
            .setFields("files(id, name, size, modifiedTime)")
            .execute()
            .files
            .filter { BackupCreator.FILENAME_REGEX.matches(it.name) }
            .sortedByDescending { it.name }
    }

    /** Downloads [backup] to a unique cache file, removing previous Drive restore files first. */
    suspend fun download(backup: File): java.io.File = withContext(Dispatchers.IO) {
        val drive = signedInDrive()
        context.cacheDir
            .listFiles { file -> file.name.startsWith(RESTORE_FILE_PREFIX) }
            ?.forEach { it.delete() }
        val target = java.io.File.createTempFile(RESTORE_FILE_PREFIX, ".tachibk", context.cacheDir)
        try {
            target.outputStream().use { drive.files().get(backup.id).executeMediaAndDownloadTo(it) }
            target
        } catch (e: Throwable) {
            target.delete()
            throw e
        }
    }

    suspend fun delete(backup: File) = withContext(Dispatchers.IO) {
        signedInDrive().files().delete(backup.id).execute()
    }

    /** Where the user signs in to Google Drive again, or null when this build can't sign in. */
    fun signInIntent(): Intent? = try {
        googleDriveServiceLazy.value.getSignInIntent()
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e)
        null
    }

    private suspend fun signedInDrive(): Drive {
        val googleDriveService = googleDriveServiceLazy.value
        googleDriveService.refreshToken()
        return googleDriveService.driveService
            ?: throw GoogleDriveSignInRequiredException(context.stringResource(SYMR.strings.google_drive_not_signed_in))
    }

    // The drive.file scope only sees files this app created, so a folder made by hand with the same name is ignored.
    private fun findOrCreateFolder(drive: Drive): String {
        val folderName = "${context.stringResource(MR.strings.app_name)} backups"
        val existing = drive.files().list()
            .setQ("mimeType = '$FOLDER_MIME_TYPE' and name = '$folderName' and trashed = false")
            .setFields("files(id)")
            .execute()
            .files
            .firstOrNull()
        if (existing != null) return existing.id

        val folder = File().apply {
            name = folderName
            mimeType = FOLDER_MIME_TYPE
        }
        return drive.files().create(folder).setFields("id").execute().id
    }
}

private const val FOLDER_MIME_TYPE = "application/vnd.google-apps.folder"
private const val RESTORE_FILE_PREFIX = "drive_restore_"
