package eu.kanade.tachiyomi.data.backup.create

import android.content.Context
import com.google.api.client.http.InputStreamContent
import com.google.api.services.drive.Drive
import com.google.api.services.drive.model.File
import com.hippo.unifile.UniFile
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.sync.service.GoogleDriveService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource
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
        val googleDriveService = googleDriveServiceLazy.value
        googleDriveService.refreshToken()
        val drive = googleDriveService.driveService
            ?: throw IllegalStateException(context.stringResource(SYMR.strings.google_drive_not_signed_in))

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
