package eu.kanade.tachiyomi.data.updater

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.extension.util.ExtensionInstaller
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.ProgressListener
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.network.newCachelessCallWithProgress
import eu.kanade.tachiyomi.util.lang.Hash.md5
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.system.startActivityOrToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Headers
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Tanukiyomi-specific file
 * Downloads an app update so an interrupted download resumes, checks it before installing and installs it without a
 * tap where Android allows. Any check that fails stops the update: nothing is installed.
 */
@Inject
class AppUpdateInstaller(
    private val context: Context,
    private val network: NetworkHelper,
) {

    /** Downloads [link], resuming a partial download of the same link, and returns the complete APK. */
    suspend fun download(link: String, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        // Updates stay out of the external cache, where other apps can swap them; older versions staged them there
        context.externalCacheDir?.listFiles { file -> file.name.startsWith("update-") }?.forEach { it.delete() }
        val dir = context.cacheDir
        val name = "update-${md5(link)}"
        val apk = File(dir, "$name.apk")
        if (apk.exists()) return@withContext apk
        // Partial downloads of other links are older releases
        dir.listFiles { file -> file.name.startsWith("update") && !file.name.startsWith("$name.") }?.forEach { it.delete() }

        val part = File(dir, "$name.part")
        // The ETag or Last-Modified of the partial download, so the server sends the rest only of that same file
        val validator = File(dir, "$name.validator")
        val offset = part.length()
        val listener = object : ProgressListener {
            var lastProgress = -1
            override fun update(bytesRead: Long, contentLength: Long, done: Boolean) {
                if (contentLength <= 0) return
                val progress = (100 * bytesRead / contentLength).toInt()
                if (progress != lastProgress) {
                    lastProgress = progress
                    onProgress(progress)
                }
            }
        }
        val headers = if (offset > 0 && validator.exists()) {
            Headers.headersOf("If-Range", validator.readText())
        } else {
            Headers.headersOf()
        }
        val call = network.client.newCachelessCallWithProgress(GET(link, headers), listener, existingSize = offset)
        call.await().use { response ->
            // A server that ignores the range, or whose file changed, sends the whole file again
            val append = when (response.code) {
                206 -> true
                200 -> {
                    val etag = response.header("ETag")?.takeUnless { it.startsWith("W/") }
                    val newValidator = etag ?: response.header("Last-Modified")
                    if (newValidator != null) validator.writeText(newValidator) else validator.delete()
                    false
                }
                else -> {
                    // 416: the partial file is already complete or broken, so the next try starts over
                    if (response.code == 416) {
                        part.delete()
                        validator.delete()
                    }
                    throw IOException("HTTP ${response.code}")
                }
            }
            java.io.FileOutputStream(part, append).use { output ->
                response.body.byteStream().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                }
            }
        }
        if (!part.renameTo(apk)) throw IOException("Can't move the downloaded update into place")
        validator.delete()
        apk
    }

    /**
     * Throws unless [apk] is this app, signed with the certificate of the installed app, and matches [sha256] when
     * the release publishes it.
     */
    fun verify(apk: File, sha256: String?) {
        if (sha256 != null) {
            val actual = apk.inputStream().use { input ->
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
            if (!actual.equals(sha256, ignoreCase = true)) throw SecurityException("The update's SHA-256 doesn't match")
        }

        val packageManager = context.packageManager
        val archive = packageManager.getPackageArchiveInfo(apk.absolutePath, SIGNATURE_FLAGS)
            ?: throw SecurityException("The update isn't a valid APK")
        if (archive.packageName != context.packageName) throw SecurityException("The update is another app")
        val installed = packageManager.getPackageInfo(context.packageName, SIGNATURE_FLAGS)
        if (archive.signatureDigests() != installed.signatureDigests()) {
            throw SecurityException("The update isn't signed like the installed app")
        }
    }

    /** Installs [apk]. From Android 12 on the system can skip the confirmation for an app updating itself. */
    fun install(apk: File) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apk.getUriCompat(context), ExtensionInstaller.APK_MIME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            context.startActivityOrToast(intent)
            return
        }

        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = packageInstaller.createSession(params)
        try {
            packageInstaller.openSession(sessionId).use { session ->
                session.openWrite("update.apk", 0, apk.length()).use { output ->
                    apk.inputStream().use { it.copyTo(output) }
                    session.fsync(output)
                }
                val statusIntent = Intent(context, AppUpdateInstallReceiver::class.java)
                // Mutable, as the installer adds the status to it
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    statusIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                session.commit(pendingIntent.intentSender)
            }
        } catch (e: Exception) {
            runCatching { packageInstaller.abandonSession(sessionId) }
            throw e
        }
    }

    private fun PackageInfo.signatureDigests(): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            signatures
        }
        val digests = signatures.orEmpty().map { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it) }
        }
        // No certificate can't match anything
        if (digests.isEmpty()) throw SecurityException("The update has no signature")
        return digests.toSet()
    }

    private companion object {
        val SIGNATURE_FLAGS = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
    }
}
