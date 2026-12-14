package eu.kanade.tachiyomi.data.updater

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.ui.main.MainActivityHost
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import mihon.app.di.appGraph
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.release.interactor.GetApplicationRelease
import tachiyomi.i18n.tnk.TNKMR
import java.util.concurrent.TimeUnit

/**
 * Tanukiyomi-specific file
 * Checks for an app update once a day while the app is closed, and posts a notification that opens it.
 */
class AppUpdateCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val graph = applicationContext.appGraph
        val result = try {
            graph.updateChecker.checkForUpdate()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e)
            // After a few tries the next daily run checks again
            return if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
        val isNew = result is GetApplicationRelease.Result.NewUpdate &&
            result.release.version != graph.basePreferences.skippedAppUpdate.get()
        if (isNew) {
            val version = (result as GetApplicationRelease.Result.NewUpdate).release.version
            // Opening the app checks again and shows the update
            val openApp = PendingIntent.getActivity(
                applicationContext,
                0,
                Intent(applicationContext, /* TNK --> */ MainActivityHost /* TNK <-- */::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            applicationContext.notify(Notifications.ID_APP_UPDATE, Notifications.CHANNEL_APP_UPDATE) {
                setSmallIcon(R.drawable.ic_mihon)
                setContentTitle(applicationContext.stringResource(TNKMR.strings.app_update_available))
                setContentText(version)
                setContentIntent(openApp)
                setAutoCancel(true)
            }
        }
        return Result.success()
    }

    companion object {
        private const val TAG = "AppUpdateCheck"
        private const val MAX_RETRIES = 3

        fun setupTask(context: Context) {
            val request = PeriodicWorkRequestBuilder<AppUpdateCheckWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .build()
            context.workManager.enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
