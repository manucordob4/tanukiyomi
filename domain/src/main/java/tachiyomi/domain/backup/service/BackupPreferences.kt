package tachiyomi.domain.backup.service

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

@Inject
@SingleIn(AppScope::class)
class BackupPreferences(
    preferenceStore: PreferenceStore,
) {

    val backupInterval: Preference<Int> = preferenceStore.getInt("backup_interval", 12)

    // TNK -->

    /** How many automatic backups to keep, on the device and in the cloud. */
    val numberOfAutoBackups: Preference<Int> = preferenceStore.getInt("number_of_auto_backups", 4)
    // TNK <--

    val lastAutoBackupTimestamp: Preference<Long> = preferenceStore.getLong(
        Preference.appStateKey("last_auto_backup_timestamp"),
        0L,
    )

    // TNK -->
    // App state so upload toggles never activate on another device without its credentials
    val uploadToGoogleDrive: Preference<Boolean> = preferenceStore.getBoolean(
        Preference.appStateKey("backup_upload_google_drive"),
        false,
    )

    val uploadToWebDav: Preference<Boolean> = preferenceStore.getBoolean(
        Preference.appStateKey("backup_upload_webdav"),
        false,
    )
    val webDavUrl: Preference<String> = preferenceStore.getString(Preference.privateKey("backup_webdav_url"), "")
    val webDavUsername: Preference<String> = preferenceStore.getString(
        Preference.privateKey("backup_webdav_username"),
        "",
    )

    // App state so the password never lands in a backup or a sync, not even with private settings.
    val webDavPassword: Preference<String> = preferenceStore.getString(
        Preference.appStateKey("backup_webdav_password"),
        "",
    )
    val webDavFolder: Preference<String> = preferenceStore.getString("backup_webdav_folder", "Tanukiyomi")

    val syncChaptersToWebDav: Preference<Boolean> = preferenceStore.getBoolean(
        Preference.appStateKey("backup_webdav_sync_chapters"),
        false,
    )
    // TNK <--
}
