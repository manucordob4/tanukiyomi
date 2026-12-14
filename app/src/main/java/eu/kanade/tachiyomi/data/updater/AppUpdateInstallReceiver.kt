package eu.kanade.tachiyomi.data.updater

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentSanitizer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.getParcelableExtraCompat
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.toast
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR

/**
 * Tanukiyomi-specific file
 * Gets the result of an app update install, and opens the system's confirmation when it asks for one.
 */
class AppUpdateInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
                val confirm = intent.getParcelableExtraCompat<Intent>(Intent.EXTRA_INTENT)?.let { action ->
                    val intentAction = action.action
                    IntentSanitizer.Builder()
                        .apply { if (intentAction != null) allowAction(intentAction) }
                        .allowExtra(PackageInstaller.EXTRA_SESSION_ID) { true }
                        .allowAnyComponent()
                        .allowPackage { true }
                        .build()
                        .sanitizeByFiltering(action)
                }
                if (confirm == null) {
                    abandon(context, sessionId)
                    return
                }
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val isInForeground = ProcessLifecycleOwner.get().lifecycle.currentState
                    .isAtLeast(Lifecycle.State.STARTED)
                if (isInForeground) {
                    try {
                        context.startActivity(confirm)
                    } catch (e: ActivityNotFoundException) {
                        logcat(LogPriority.ERROR, e)
                        abandon(context, sessionId)
                        context.toast(MR.strings.unknown_error)
                    }
                } else {
                    // Android 10 and later block activity starts from the background, but not from a notification tap
                    val openConfirm = PendingIntent.getActivity(
                        context,
                        sessionId,
                        confirm,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    context.notify(Notifications.ID_APP_UPDATE, Notifications.CHANNEL_APP_UPDATE) {
                        setSmallIcon(R.drawable.ic_mihon)
                        setContentTitle(context.stringResource(TNKMR.strings.app_update_ready_to_install))
                        setContentIntent(openConfirm)
                        setAutoCancel(true)
                    }
                }
            }
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> Unit
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                logcat(LogPriority.ERROR) { "App update install failed ($status): $message" }
                context.toast(message ?: context.stringResource(MR.strings.unknown_error))
            }
        }
    }

    private fun abandon(context: Context, sessionId: Int) {
        if (sessionId == -1) return
        runCatching { context.packageManager.packageInstaller.abandonSession(sessionId) }
    }
}
