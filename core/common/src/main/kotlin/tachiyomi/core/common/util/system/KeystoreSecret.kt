package tachiyomi.core.common.util.system

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Tanukiyomi-specific file
 * Encrypts short secrets such as passwords with an Android Keystore AES-GCM key named [alias], for storing in
 * preferences.
 */
class KeystoreSecret(private val alias: String) {

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        try {
            cipher.init(Cipher.ENCRYPT_MODE, key(create = true))
        } catch (e: KeyPermanentlyInvalidatedException) {
            cipher.init(Cipher.ENCRYPT_MODE, replaceKey())
        }
        val encrypted = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    /** Throws if [stored] can't be decrypted, e.g. after the key was lost with a reinstall. */
    fun decrypt(stored: String): String {
        val bytes = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
        require(bytes.size > IV_SIZE) { "Encrypted secret is too short" }
        val key = key(create = false) ?: throw GeneralSecurityException("No Keystore key $alias")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, bytes, 0, IV_SIZE))
        return String(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE), Charsets.UTF_8)
    }

    // Synchronized so two first encryptions don't each create a key, leaving one secret with a replaced key
    @Synchronized
    private fun key(create: Boolean): SecretKey? {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        return if (create) generateKey() else null
    }

    @Synchronized
    private fun replaceKey(): SecretKey {
        KeyStore.getInstance(KEYSTORE).apply { load(null) }.deleteEntry(alias)
        return generateKey()
    }

    private fun generateKey(): SecretKey {
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }

    companion object {
        /** Marks an encrypted value, telling it apart from a plaintext one saved before encryption. */
        const val PREFIX = "enc:"

        private const val KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12
        private const val TAG_BITS = 128
    }
}
