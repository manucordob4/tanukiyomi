package eu.kanade.tachiyomi.ui.more

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.data.updater.AppUpdateInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.File

@AssistedInject
class NewUpdateScreenModel(
    @Assisted changelogInfo: String,
    @Assisted private val downloadLink: String,
    // TNK -->
    @Assisted private val downloadSha256: String?,
    private val updateInstaller: AppUpdateInstaller,
    // TNK <--
    private val preferences: BasePreferences,
) : ViewModel() {

    val state: StateFlow<NewUpdateScreenModel.State>
        field = MutableStateFlow<NewUpdateScreenModel.State>(State(changelogInfo = changelogInfo))

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(
            changelogInfo: String,
            downloadLink: String,
            /* TNK --> */
            downloadSha256: String?, /* TNK <-- */
        ): NewUpdateScreenModel
    }

    // TNK -->
    private var apkFile: File? = null
    // TNK <--

    private var downloadJob: Job? = null

    fun startDownload() {
        if (downloadJob?.isActive == true) return

        downloadJob = viewModelScope.launch {
            state.update { it.copy(downloadProgress = 0, stage = Stage.Downloading) }
            try {
                // TNK -->
                val apk = updateInstaller.download(downloadLink) { progress ->
                    state.update { it.copy(downloadProgress = progress) }
                }
                try {
                    withContext(Dispatchers.IO) { updateInstaller.verify(apk, downloadSha256) }
                } catch (e: SecurityException) {
                    // A file that fails the checks isn't kept to resume or install later
                    apk.delete()
                    throw e
                }
                apkFile = apk
                // TNK <--
                state.update { it.copy(downloadProgress = 100, stage = Stage.Downloaded) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                state.update { it.copy(stage = Stage.Failed) }
            }
        }
    }

    fun skipUpdate(versionName: String) {
        downloadJob?.cancel()
        preferences.skippedAppUpdate.set(versionName)
    }

    fun installUpdate() {
        // TNK -->
        val apk = apkFile ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { updateInstaller.install(apk) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                state.update { it.copy(stage = Stage.Failed) }
            }
        }
        // TNK <--
    }

    @Immutable
    data class State(
        val changelogInfo: String,
        val downloadProgress: Int = 0,
        val stage: Stage = Stage.Available,
    )

    enum class Stage {
        Available,
        Downloading,
        Downloaded,
        Failed,
    }
}
