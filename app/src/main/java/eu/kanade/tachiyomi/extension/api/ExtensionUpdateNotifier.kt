package eu.kanade.tachiyomi.extension.api

import android.content.Context
import androidx.core.app.NotificationCompat
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notify
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR
import mihon.icons.materialsymbols.R as MaterialSymbolsR

@Inject
@SingleIn(AppScope::class)
class ExtensionUpdateNotifier(
    private val context: Context,
    private val securityPreferences: SecurityPreferences,
) {
    fun promptUpdates(names: List<String>) {
        context.notify(
            Notifications.ID_UPDATES_TO_EXTS,
            Notifications.CHANNEL_EXTENSIONS_UPDATE,
        ) {
            setContentTitle(
                context.pluralStringResource(
                    MR.plurals.update_check_notification_ext_updates,
                    names.size,
                    names.size,
                ),
            )
            if (!securityPreferences.hideNotificationContent.get()) {
                val extNames = names.joinToString(", ")
                setContentText(extNames)
                setStyle(NotificationCompat.BigTextStyle().bigText(extNames))
            }
            setSmallIcon(MaterialSymbolsR.drawable.rounded_filled_extension)
            setContentIntent(NotificationReceiver.openExtensionsPendingActivity(context))
            setAutoCancel(true)
        }
    }

    // TNK -->
    fun promptObsolete(names: List<String>) {
        context.notify(
            Notifications.ID_OBSOLETE_EXTS,
            Notifications.CHANNEL_EXTENSIONS_UPDATE,
        ) {
            setContentTitle(context.stringResource(TNKMR.strings.notification_obsolete_extensions))
            if (!securityPreferences.hideNotificationContent.get()) {
                val extNames = names.joinToString(", ")
                setContentText(extNames)
                setStyle(NotificationCompat.BigTextStyle().bigText(extNames))
            }
            setSmallIcon(MaterialSymbolsR.drawable.rounded_filled_extension)
            setContentIntent(NotificationReceiver.openExtensionsPendingActivity(context))
            setAutoCancel(true)
        }
    }

    fun promptAutoUpdated(updated: List<String>, failed: List<String>) {
        context.notify(
            Notifications.ID_AUTO_UPDATED_EXTS,
            Notifications.CHANNEL_EXTENSIONS_UPDATE,
        ) {
            val titleRes = if (updated.isEmpty() && failed.isNotEmpty()) {
                TNKMR.strings.notification_extensions_auto_update_failed
            } else {
                TNKMR.strings.notification_extensions_auto_updated
            }
            setContentTitle(context.stringResource(titleRes))
            if (!securityPreferences.hideNotificationContent.get()) {
                val text = listOfNotNull(
                    updated.takeIf { it.isNotEmpty() }?.let {
                        context.stringResource(TNKMR.strings.notification_extensions_updated, it.joinToString(", "))
                    },
                    failed.takeIf { it.isNotEmpty() }?.let {
                        context.stringResource(TNKMR.strings.notification_extensions_update_failed, it.joinToString(", "))
                    },
                )
                    .joinToString("\n")
                setContentText(text)
                setStyle(NotificationCompat.BigTextStyle().bigText(text))
            }
            setSmallIcon(MaterialSymbolsR.drawable.rounded_filled_extension)
            setContentIntent(NotificationReceiver.openExtensionsPendingActivity(context))
            setAutoCancel(true)
        }
    }
    // TNK <--

    fun dismiss() {
        context.cancelNotification(Notifications.ID_UPDATES_TO_EXTS)
    }
}
