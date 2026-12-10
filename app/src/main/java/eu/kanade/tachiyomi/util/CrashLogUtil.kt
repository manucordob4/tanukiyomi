package eu.kanade.tachiyomi.util

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.os.Debug
import androidx.core.content.getSystemService
import dev.zacsweers.metro.Inject
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.system.WebViewUtil
import eu.kanade.tachiyomi.util.system.createFileInCacheDir
import eu.kanade.tachiyomi.util.system.startActivityOrToast
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import exh.log.EHLogLevel
import exh.source.ExhPreferences
import exh.syDebugVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

@Inject
class CrashLogUtil(
    private val context: Context,
    private val extensionManager: ExtensionManager,
    private val preferences: BasePreferences,
    // SY -->
    private val networkPreferences: ExhPreferences,
    // SY <--
) {

    suspend fun dumpLogs(exception: Throwable? = null) = withContext(Dispatchers.IO) {
        try {
            val file = context.createFileInCacheDir(/* TNK --> */"tanukiyomi_crash_logs.txt"/* TNK <-- */)

            file.appendText(getDebugInfo() + "\n\n")
            getExtensionsInfo()?.let { file.appendText("$it\n\n") }
            // TNK -->
            file.appendText(getMemoryInfo() + "\n\n")
            getProcessExitInfo()?.let { file.appendText("$it\n\n") }
            // TNK <--
            exception?.let { file.appendText("$it\n\n") }

            // SY -->
            val logPriority = if (networkPreferences.logLevel.get() != EHLogLevel.MINIMAL.ordinal) "V" else "E"
            // SY <--
            Runtime.getRuntime().exec("logcat *:$logPriority -d -v year -v zone -f ${file.absolutePath}").waitFor()

            val uri = file.getUriCompat(context)
            withContext(Dispatchers.Main) { context.startActivityOrToast(uri.toShareIntent(context, "text/plain")) }
        } catch (_: Throwable) {
            withContext(Dispatchers.Main) { context.toast("Failed to get logs") }
        }
    }

    fun getDebugInfo(): String {
        val now = Clock.System.now()
        val tz = TimeZone.currentSystemDefault()
        return """
            App ID: ${BuildConfig.APPLICATION_ID}
            App version: ${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_TYPE}, ${BuildConfig.COMMIT_SHA}, ${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TIME})
            Preview build: $syDebugVersion
            Upstream Version: ${BuildConfig.UPSTREAM_VERSION}
            Installation ID: ${preferences.installationId.get()}
            Skipped app update: ${preferences.skippedAppUpdate.get().ifEmpty { "None" }}
            Android version: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}; build ${Build.DISPLAY})
            Device brand: ${Build.BRAND}
            Device manufacturer: ${Build.MANUFACTURER}
            Device name: ${Build.DEVICE} (${Build.PRODUCT})
            Device model: ${Build.MODEL}
            WebView: ${WebViewUtil.getVersion(context)}
            Current time: ${now.toLocalDateTime(tz)}${tz.offsetAt(now)}
        """.trimIndent()
    }

    // TNK -->
    private fun getMemoryInfo(): String {
        val megabyte = 1024L * 1024L
        val runtime = Runtime.getRuntime()
        val javaHeapUsed = (runtime.totalMemory() - runtime.freeMemory()) / megabyte
        val systemMemory = ActivityManager.MemoryInfo()
        context.getSystemService<ActivityManager>()?.getMemoryInfo(systemMemory)
        return """
            Java heap: $javaHeapUsed of ${runtime.maxMemory() / megabyte} MB
            Native heap: ${Debug.getNativeHeapAllocatedSize() / megabyte} MB
            System memory available: ${systemMemory.availMem / megabyte} MB (low: ${systemMemory.lowMemory})
        """.trimIndent()
    }

    /**
     * Why the app's last processes ended. A native crash or an out-of-memory kill ends the process before
     * anything reaches logcat, so this is the only trace of it.
     */
    private fun getProcessExitInfo(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val activityManager = context.getSystemService<ActivityManager>() ?: return null
        val exits = activityManager.getHistoricalProcessExitReasons(context.packageName, 0, MAX_PROCESS_EXITS)
        if (exits.isEmpty()) return null
        return exits.joinToString("\n", prefix = "Recent process exits:\n") { exit ->
            val time = Instant.fromEpochMilliseconds(exit.timestamp)
            "$time: ${exitReasonName(exit.reason)} (${exit.description ?: "no description"}), " +
                "PSS ${exit.pss / 1024} MB, RSS ${exit.rss / 1024} MB"
        }
    }

    private fun exitReasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_CRASH -> "Crash"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "Native crash"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "Dependency died"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "Excessive resource usage"
        ApplicationExitInfo.REASON_EXIT_SELF -> "Exited itself"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "Initialization failure"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "Low memory"
        ApplicationExitInfo.REASON_OTHER -> "Other"
        ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> "Package state changed"
        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "Package updated"
        ApplicationExitInfo.REASON_FREEZER -> "Freezer"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "Permission change"
        ApplicationExitInfo.REASON_SIGNALED -> "Signaled"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "User requested"
        ApplicationExitInfo.REASON_USER_STOPPED -> "User stopped"
        else -> "Unknown ($reason)"
    }
    // TNK <--

    private suspend fun getExtensionsInfo(): String? {
        val availableExtensions = extensionManager.availableExtensionsFlow.value.associateBy { it.pkgName }

        val outdatedInfoList = extensionManager.getLoadedExtensions()
            .sortedBy { it.name }
            .mapNotNull {
                val availableExtension = availableExtensions[it.pkgName]
                val hasUpdate = (availableExtension?.versionCode ?: 0) > it.versionCode

                if (!hasUpdate && !it.isObsolete) return@mapNotNull null

                """
                    - ${it.name}
                      Installed: ${it.versionName} / Available: ${availableExtension?.versionName ?: "?"}
                      Orphaned: ${it.isObsolete}
                """.trimIndent()
            }

        val notLoadedInfoList = extensionManager.getNotLoadedExtensions()
            .sortedBy { it.name }
            .map { extension ->
                buildString {
                    appendLine("- ${extension.name}")
                    appendLine("  Installed: ${extension.versionName} (lib ${extension.libVersion ?: "?"})")
                    append("  Not loaded: ${extension.reason.description}")

                    val reason = extension.reason
                    if (reason is Extension.NotLoaded.Reason.Failed) {
                        appendLine()
                        append(reason.stackTrace.trimEnd().prependIndent("  "))
                    }
                }
            }

        val extensionInfoList = outdatedInfoList + notLoadedInfoList

        return if (extensionInfoList.isNotEmpty()) {
            (listOf("Problematic extensions:") + extensionInfoList)
                .joinToString("\n")
        } else {
            null
        }
    }
}

private val Extension.NotLoaded.Reason.description: String
    get() = when (this) {
        is Extension.NotLoaded.Reason.Untrusted -> "Untrusted"
        Extension.NotLoaded.Reason.Filtered -> "Filtered by content warning"
        Extension.NotLoaded.Reason.Unsigned -> "Unsigned"
        Extension.NotLoaded.Reason.UnsupportedLibVersion -> "Unsupported lib version"
        Extension.NotLoaded.Reason.Malformed -> "Malformed"
        is Extension.NotLoaded.Reason.Failed -> "Failed ($message)"
    }

// TNK -->
private const val MAX_PROCESS_EXITS = 5
// TNK <--
