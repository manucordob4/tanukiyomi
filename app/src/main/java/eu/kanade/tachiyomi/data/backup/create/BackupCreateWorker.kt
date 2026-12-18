package eu.kanade.tachiyomi.data.backup.create

import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.core.net.toUri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.hippo.unifile.UniFile
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.BackupNotifier
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreWorker
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.data.sync.service.GoogleDriveSignInRequiredException
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.isRunning
import eu.kanade.tachiyomi.util.system.notificationMessage
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.app.di.appGraph
import mihon.core.metro.metroGraph
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.i18n.tnk.TNKMR
import java.util.concurrent.TimeUnit

class BackupCreateWorker(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    private val graph: AppGraph = context.metroGraph()

    @Inject
    private lateinit var backupCreatorFactory: BackupCreator.Factory

    @Inject
    private lateinit var storageManager: StorageManager

    @Inject private lateinit var notifier: BackupNotifier

    // TNK -->
    @Inject private lateinit var backupPreferences: BackupPreferences

    @Inject private lateinit var googleDriveBackupUploader: GoogleDriveBackupUploader

    @Inject private lateinit var webDavBackupClient: WebDavBackupClient
    // TNK <--

    override suspend fun doWork(): Result {
        graph.inject(this)

        val isAutoBackup = inputData.getBoolean(IS_AUTO_BACKUP_KEY, true)
        // TNK -->
        val uploadNow = inputData.getBoolean(UPLOAD_NOW_KEY, false)
        // TNK <--

        if (isAutoBackup && !uploadNow && BackupRestoreWorker.isRunning(context.workManager)) return Result.retry()

        val uri = inputData.getString(LOCATION_URI_KEY)?.toUri()
            ?: withContext(Dispatchers.IO) { getAutomaticBackupLocation() }
            ?: run {
                // TNK -->
                if (uploadNow) notifier.showBackupError(context.stringResource(TNKMR.strings.backup_error_no_folder))
                // TNK <--
                return Result.failure()
            }

        setForegroundSafely()

        val options = inputData.getBooleanArray(OPTIONS_KEY)?.let { BackupOptions.fromBooleanArray(it) }
            ?: BackupOptions()

        return try {
            // TNK -->
            val location = backupMutex.withLock {
                withContext(Dispatchers.IO) {
                    backupCreatorFactory.create(isAutoBackup = isAutoBackup).backup(uri, options)
                }
            }
            // TNK <--
            if (!isAutoBackup) {
                notifier.showBackupComplete(UniFile.fromUri(context, location.toUri())!!)
            }
            // TNK -->
            if (isAutoBackup && backupPreferences.uploadToGoogleDrive.get()) {
                upload(
                    location,
                    Notifications.ID_BACKUP_UPLOAD_GDRIVE,
                    TNKMR.strings.notification_backup_uploaded,
                    TNKMR.strings.notification_backup_upload_error,
                    notifyOnSuccess = uploadNow,
                ) { googleDriveBackupUploader.upload(it) }
            }
            if (isAutoBackup && backupPreferences.uploadToWebDav.get()) {
                upload(
                    location,
                    Notifications.ID_BACKUP_UPLOAD_WEBDAV,
                    TNKMR.strings.notification_backup_uploaded_webdav,
                    TNKMR.strings.notification_backup_upload_error_webdav,
                    notifyOnSuccess = uploadNow,
                ) { webDavBackupClient.upload(it) }
            }
            // TNK <--
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            if (!isAutoBackup || uploadNow) notifier.showBackupError(/* TNK --> */ e.notificationMessage(context) /* TNK <-- */)
            Result.failure()
        } finally {
            context.cancelNotification(Notifications.ID_BACKUP_PROGRESS)
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return ForegroundInfo(
            Notifications.ID_BACKUP_PROGRESS,
            notifier.showBackupProgress().build(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            },
        )
    }

    // TNK -->
    // The local backup is already written, so an upload failure only notifies and never fails the work.
    private suspend fun upload(
        location: String,
        notificationId: Int,
        uploadedTitle: StringResource,
        errorTitle: StringResource,
        notifyOnSuccess: Boolean,
        uploadFile: suspend (UniFile) -> Unit,
    ) {
        try {
            uploadFile(UniFile.fromUri(context, location.toUri())!!)
            if (notifyOnSuccess) notifier.showBackupUploadComplete(notificationId, uploadedTitle)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            if (e is GoogleDriveSignInRequiredException) {
                notifier.showBackupUploadError(
                    notificationId,
                    errorTitle,
                    context.stringResource(TNKMR.strings.notification_google_drive_sign_in_required),
                    signInIntent = googleDriveBackupUploader.signInIntent(),
                )
            } else {
                notifier.showBackupUploadError(
                    notificationId,
                    errorTitle,
                    context.stringResource(TNKMR.strings.backup_upload_error_kept_locally, e.notificationMessage(context)),
                )
            }
        }
    }
    // TNK <--

    private fun getAutomaticBackupLocation(): Uri? {
        return storageManager.getAutomaticBackupsDirectory()?.uri
    }

    companion object {
        suspend fun isManualJobRunning(context: Context): Boolean {
            return context.workManager.isRunning(TAG_MANUAL)
        }

        fun setupTask(context: Context, prefInterval: Int? = null) {
            val backupPreferences = context.appGraph.backupPreferences
            val interval = prefInterval ?: backupPreferences.backupInterval.get()
            if (interval > 0) {
                val constraints = Constraints(
                    requiresBatteryNotLow = true,
                )

                val request = PeriodicWorkRequestBuilder<BackupCreateWorker>(
                    interval.toLong(),
                    TimeUnit.HOURS,
                    10,
                    TimeUnit.MINUTES,
                )
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                    .addTag(TAG_AUTO)
                    .setConstraints(constraints)
                    .setInputData(workDataOf(IS_AUTO_BACKUP_KEY to true))
                    .build()

                context.workManager.enqueueUniquePeriodicWork(TAG_AUTO, ExistingPeriodicWorkPolicy.UPDATE, request)
            } else {
                context.workManager.cancelUniqueWork(TAG_AUTO)
            }
        }

        fun startNow(context: Context, uri: Uri, options: BackupOptions) {
            val inputData = workDataOf(
                IS_AUTO_BACKUP_KEY to false,
                LOCATION_URI_KEY to uri.toString(),
                OPTIONS_KEY to options.asBooleanArray(),
            )
            val request = OneTimeWorkRequestBuilder<BackupCreateWorker>()
                .addTag(TAG_MANUAL)
                .setInputData(inputData)
                .build()
            context.workManager.enqueueUniqueWork(TAG_MANUAL, ExistingWorkPolicy.KEEP, request)
        }

        // TNK -->

        /** Writes an automatic backup now and uploads it wherever uploads are turned on. */
        fun uploadNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<BackupCreateWorker>()
                .addTag(TAG_UPLOAD)
                .setInputData(workDataOf(IS_AUTO_BACKUP_KEY to true, UPLOAD_NOW_KEY to true))
                .build()
            context.workManager.enqueueUniqueWork(TAG_UPLOAD, ExistingWorkPolicy.KEEP, request)
        }
        // TNK <--
    }
}

private const val TAG_AUTO = "BackupCreator"
private const val TAG_MANUAL = "$TAG_AUTO:manual"

// TNK -->
private const val TAG_UPLOAD = "$TAG_AUTO:upload"
private val backupMutex = Mutex()
// TNK <--

private const val IS_AUTO_BACKUP_KEY = "is_auto_backup" // Boolean
private const val LOCATION_URI_KEY = "location_uri" // String
private const val OPTIONS_KEY = "options" // BooleanArray

// TNK -->
private const val UPLOAD_NOW_KEY = "upload_now" // Boolean
// TNK <--
