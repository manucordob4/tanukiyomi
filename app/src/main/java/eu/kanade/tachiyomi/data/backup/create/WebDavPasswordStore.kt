package eu.kanade.tachiyomi.data.backup.create

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import logcat.LogPriority
import tachiyomi.core.common.util.system.KeystoreSecret
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences

/**
 * Tanukiyomi-specific file
 * Stores the WebDAV password encrypted with an Android Keystore AES-GCM key inside [BackupPreferences.webDavPassword].
 */
@Inject
@SingleIn(AppScope::class)
class WebDavPasswordStore(
    private val backupPreferences: BackupPreferences,
) {
    private val secret = KeystoreSecret("webdav_password")

    fun get(): String {
        val stored = backupPreferences.webDavPassword.get()
        if (stored.isEmpty()) return ""
        if (!stored.startsWith(KeystoreSecret.PREFIX)) {
            // Migrate any legacy plaintext value on first read
            set(stored)
            return stored
        }
        return try {
            secret.decrypt(stored)
        } catch (e: Exception) {
            logcat(LogPriority.WARN) { "Couldn't decrypt WebDAV password: ${e.javaClass.simpleName}" }
            backupPreferences.webDavPassword.delete()
            ""
        }
    }

    fun set(password: String) {
        if (password.isEmpty()) {
            backupPreferences.webDavPassword.delete()
            return
        }
        backupPreferences.webDavPassword.set(secret.encrypt(password))
    }
}
