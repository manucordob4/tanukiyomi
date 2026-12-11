package eu.kanade.tachiyomi.crash

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import androidx.core.content.edit
import androidx.core.content.getSystemService
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 *
 * A native crash ends the process without reaching [GlobalExceptionHandler], so the app just closes. On the next
 * launch this finds it among the process exits Android keeps and turns it into a report for the crash screen.
 */
object NativeCrashReport {

    /** The last exit of the main process, when it was a native crash not reported yet; null otherwise. */
    fun takeUnreported(context: Context): Throwable? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val activityManager = context.getSystemService<ActivityManager>() ?: return null
        val lastExit = activityManager.getHistoricalProcessExitReasons(context.packageName, 0, MAX_EXITS)
            .firstOrNull { it.processName == context.packageName }
            ?: return null
        if (lastExit.reason != ApplicationExitInfo.REASON_CRASH_NATIVE) return null

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (lastExit.timestamp <= prefs.getLong(KEY_LAST_REPORTED, 0L)) return null
        prefs.edit { putLong(KEY_LAST_REPORTED, lastExit.timestamp) }

        // The tombstone is a binary protobuf; its text runs still name the libraries, build IDs and abort message
        val tombstoneText = runCatching { lastExit.traceInputStream?.use { it.readBytes() } }.getOrNull()
            ?.let(::printableRuns)
            .orEmpty()
        val report = buildString {
            appendLine("Native crash at ${Instant.fromEpochMilliseconds(lastExit.timestamp)}")
            appendLine("Signal ${lastExit.status}: ${lastExit.description ?: "no description"}")
            appendLine("PSS ${lastExit.pss / 1024} MB, RSS ${lastExit.rss / 1024} MB")
            if (tombstoneText.isNotEmpty()) {
                appendLine()
                append(tombstoneText.joinToString("\n").take(MAX_REPORT_CHARS))
            }
        }
        return Throwable(report)
    }

    internal fun printableRuns(bytes: ByteArray): List<String> {
        val runs = mutableListOf<String>()
        val current = StringBuilder()
        for (byte in bytes) {
            val char = byte.toInt().toChar()
            if (char in ' '..'~') {
                current.append(char)
                continue
            }
            if (current.length >= MIN_RUN_LENGTH) runs += current.toString()
            current.clear()
        }
        if (current.length >= MIN_RUN_LENGTH) runs += current.toString()
        return runs.distinct()
    }

    private const val PREFS_NAME = "native_crash_report"
    private const val KEY_LAST_REPORTED = "last_reported"
    private const val MAX_EXITS = 5
    private const val MIN_RUN_LENGTH = 6

    // Keeps the intent that carries the report well under the binder transaction limit
    private const val MAX_REPORT_CHARS = 20_000
}
