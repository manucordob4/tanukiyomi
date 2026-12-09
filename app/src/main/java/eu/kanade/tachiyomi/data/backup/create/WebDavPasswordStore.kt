package eu.kanade.tachiyomi.data.backup.create

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Tanukiyomi-specific file
 * Stores the WebDAV password encrypted with an Android Keystore AES-GCM key inside [BackupPreferences.webDavPassword].
 */
@Inject
@SingleIn(AppScope::class)
class WebDavPasswordStore(
    private val backupPreferences: BackupPreferences,
) {
    fun get(): String {
        val stored = backupPreferences.webDavPassword.get()
        if (stored.isEmpty()) return ""
        if (!stored.startsWith(ENC_PREFIX)) {
            // Migrate any legacy plaintext value on first read
            set(stored)
            return stored
        }
        return try {
            val bytes = Base64.decode(stored.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
            if (bytes.size <= IV_SIZE) {
                backupPreferences.webDavPassword.delete()
                return ""
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_SIZE))
            String(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE), Charsets.UTF_8)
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
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.iv + cipher.doFinal(password.toByteArray(Charsets.UTF_8))
        backupPreferences.webDavPassword.set(ENC_PREFIX + Base64.encodeToString(encrypted, Base64.NO_WRAP))
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "webdav_password"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val ENC_PREFIX = "enc:"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
    }
}
