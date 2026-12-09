package eu.kanade.tachiyomi.data.updater

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.util.system.isPreviewBuildType
import exh.syDebugVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.domain.release.interactor.GetApplicationRelease

@Inject
class AppUpdateChecker(
    private val getApplicationRelease: GetApplicationRelease,
) {

    suspend fun checkForUpdate(forceCheck: Boolean = false): GetApplicationRelease.Result {
        // Disable app update checks for older Android versions that we're going to drop support for
        // if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        //     return GetApplicationRelease.Result.OsTooOld
        // }

        return withContext(Dispatchers.IO) {
            // TNK -->
            try {
                // TNK <--
                val result = getApplicationRelease.await(
                    GetApplicationRelease.Arguments(
                        // SY -->
                        isPreviewBuildType,
                        // SY <--
                        BuildConfig.COMMIT_COUNT.toInt(),
                        BuildConfig.VERSION_NAME,
                        /* TNK --> */ BuildConfig.GITHUB_REPO /* TNK <-- */,
                        // SY -->
                        syDebugVersion,
                        // SY <--
                        forceCheck,
                    ),
                )

                result
                // TNK -->
            } catch (e: HttpException) {
                // GitHub answers 404 while the repository has no published release yet
                if (e.code != 404) throw e
                GetApplicationRelease.Result.NoNewUpdate
            }
            // TNK <--
        }
    }
}
