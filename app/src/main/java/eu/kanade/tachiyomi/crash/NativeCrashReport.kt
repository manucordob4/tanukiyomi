package eu.kanade.tachiyomi.crash

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import androidx.core.content.edit
import androidx.core.content.getSystemService
import java.io.InputStream
import kotlin.time.Instant

/**
 * Tanukiyomi-specific file
 *
 * A native crash ends the process without reaching [GlobalExceptionHandler], so the app just closes. On the next
 * launch this finds it among the process exits Android keeps and turns it into a report for the crash screen.
 */
object NativeCrashReport {

    /**
     * The last exit of the main process, when it was a native crash not reported yet; null otherwise. It reads the
     * tombstone from disk, so it must run off the main thread.
     */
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

        // The tombstone is a binary protobuf; of its text runs only library paths, symbols and build IDs are kept, as
        // others can be anything the process held in memory, passwords and tokens included
        val tombstoneText = runCatching { lastExit.traceInputStream?.use { it.readAtMost(MAX_TOMBSTONE_BYTES) } }
            .getOrNull()
            ?.let(::printableRuns)
            ?.filter(::isFrameText)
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
        return NativeCrash(report)
    }

    private fun InputStream.readAtMost(limit: Int): ByteArray {
        val bytes = ByteArray(limit)
        var read = 0
        while (read < limit) {
            val count = read(bytes, read, limit - read)
            if (count < 0) break
            read += count
        }
        return bytes.copyOf(read)
    }

    internal fun isFrameText(run: String): Boolean =
        LIBRARY_EXTENSIONS.any { run.contains(it) } ||
            run.startsWith("_Z") ||
            BUILD_ID.matches(run)

    /** Without a stack trace, as the one it would capture is the launch that found the crash, not the crash. */
    private class NativeCrash(message: String) : Throwable(message) {
        override fun fillInStackTrace(): Throwable = this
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
    private const val MAX_TOMBSTONE_BYTES = 1024 * 1024
    private val LIBRARY_EXTENSIONS = listOf(".so", ".apk", ".oat", ".odex", ".vdex", ".dex")
    private val BUILD_ID = Regex("[0-9a-f]{32,40}")

    // Keeps the intent that carries the report well under the binder transaction limit
    private const val MAX_REPORT_CHARS = 20_000
}
