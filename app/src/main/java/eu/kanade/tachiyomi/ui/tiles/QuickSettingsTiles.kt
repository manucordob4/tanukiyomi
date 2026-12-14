package eu.kanade.tachiyomi.ui.tiles

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import eu.kanade.tachiyomi.data.library.LibraryUpdateWorker
import eu.kanade.tachiyomi.ui.base.delegate.SecureActivityDelegate
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.i18n.tnk.TNKMR

/**
 * Tanukiyomi-specific file
 *
 * Runs a tile's action only once both the device and the app lock are unlocked.
 */
private fun TileService.runUnlocked(action: () -> Unit) {
    val guardedAction = Runnable {
        if (SecureActivityDelegate.isAppLocked(applicationContext)) {
            applicationContext.toast(TNKMR.strings.tile_app_locked)
        } else {
            action()
        }
    }
    if (isLocked) unlockAndRun(guardedAction) else guardedAction.run()
}

/** Quick Settings tile that turns incognito mode on and off. */
class IncognitoTileService : TileService() {

    private val incognitoMode get() = applicationContext.appGraph.basePreferences.incognitoMode

    override fun onStartListening() = updateTile()

    override fun onClick() = runUnlocked {
        incognitoMode.set(!incognitoMode.get())
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        tile.state = if (incognitoMode.get()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}

/** Quick Settings tile that starts a library update. */
class UpdateLibraryTileService : TileService() {

    private val scope = MainScope()

    override fun onStartListening() {
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() = runUnlocked {
        scope.launch {
            val started = LibraryUpdateWorker.startNow(
                workManager = workManager,
                syncPreferences = applicationContext.appGraph.syncPreferences,
            )
            toast(if (started) MR.strings.updating_library else MR.strings.update_already_running)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

/** Quick Settings tile that pauses the download queue, or resumes it, and shows whether it's downloading. */
class DownloadsTileService : TileService() {

    private val scope = MainScope()
    private var runningJob: Job? = null
    private var isRunning = false

    private val downloadManager get() = applicationContext.appGraph.downloadManager

    override fun onStartListening() {
        runningJob = downloadManager.isDownloaderRunning
            .onEach { running ->
                isRunning = running
                qsTile?.apply {
                    state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                    updateTile()
                }
            }
            .launchIn(scope)
    }

    override fun onStopListening() {
        runningJob?.cancel()
    }

    override fun onClick() = runUnlocked {
        scope.launch {
            if (isRunning) downloadManager.pauseDownloads() else downloadManager.startDownloads()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
