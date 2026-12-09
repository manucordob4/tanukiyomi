// Adapted from https://github.com/komikku-app/komikku
// Copyright Cuong-Tran, Apache-2.0
package eu.kanade.tachiyomi.data

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Tanukiyomi-specific file
 * Progress of the long-running jobs shown in the app state banner, from 0 to 1, or null while the job isn't running.
 * Sync reports no progress, only whether it's running.
 */
@Inject
@SingleIn(AppScope::class)
class AppJobProgress {
    val libraryUpdate = MutableStateFlow<Float?>(null)
    val restore = MutableStateFlow<Float?>(null)
    val sync = MutableStateFlow(false)
}

/** Sets the progress only while the job is running, so a late notifier call can't bring the banner back. */
fun MutableStateFlow<Float?>.updateProgress(current: Int, total: Int) {
    if (total <= 0) return
    update { running -> running?.let { current.toFloat() / total } }
}
