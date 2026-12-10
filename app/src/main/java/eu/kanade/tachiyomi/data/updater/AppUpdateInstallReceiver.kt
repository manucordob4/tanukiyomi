package eu.kanade.tachiyomi.data.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentSanitizer
import eu.kanade.tachiyomi.util.system.getParcelableExtraCompat
import eu.kanade.tachiyomi.util.system.toast
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * Tanukiyomi-specific file
 * Gets the result of an app update install, and opens the system's confirmation when it asks for one.
 */
class AppUpdateInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = intent.getParcelableExtraCompat<Intent>(Intent.EXTRA_INTENT)?.let { action ->
                    val intentAction = action.action
                    IntentSanitizer.Builder()
                        .apply { if (intentAction != null) allowAction(intentAction) }
                        .allowExtra(PackageInstaller.EXTRA_SESSION_ID) { true }
                        .allowAnyComponent()
                        .allowPackage { true }
                        .build()
                        .sanitizeByFiltering(action)
                } ?: return
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(confirm)
            }
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> Unit
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                logcat(LogPriority.ERROR) { "App update install failed ($status): $message" }
                context.toast(message)
            }
        }
    }
}
