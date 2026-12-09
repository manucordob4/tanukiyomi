package tachiyomi.domain.release.interactor

import dev.zacsweers.metro.Inject
import tachiyomi.domain.release.model.Release
import tachiyomi.domain.release.service.ReleaseService

@Inject
class GetApplicationRelease(
    private val service: ReleaseService,
) {
    suspend fun await(arguments: Arguments): Result {
        /* SY --> */val release = service.latest(arguments.repository)/* SY <-- */

        // Check if latest version is different from current version
        // SY -->
        val isNewVersion =
            isNewVersion(arguments.isPreview, arguments.syDebugVersion, arguments.versionName, release.version)
        // SY <--
        return when {
            isNewVersion -> Result.NewUpdate(release)
            else -> Result.NoNewUpdate
        }
    }

    // SY -->
    private fun isNewVersion(
        isPreview: Boolean,
        syDebugVersion: String,
        versionName: String,
        versionTag: String,
    ): Boolean {
        // Removes prefixes like "r" or "v"
        val newVersion = versionTag.replace("[^\\d.]".toRegex(), "")
        return if (isPreview) {
            // Preview builds: based on releases in "jobobby04/TachiyomiSYPreview" repo
            // tagged as something like "508"
            val currentInt = syDebugVersion.toIntOrNull()
            currentInt != null && newVersion.toInt() > currentInt
        } else {
            // TNK -->
            // Release builds: tagged as something like "v1.0.0"
            compareVersions(versionTag, versionName) > 0
            // TNK <--
        }
    }
    // SY <--

    // TNK -->

    /**
     * Compares dotted version numbers part by part, so "1.10.0" is newer than "1.9.5" and "1.1" equals "1.1.0".
     * A leading "v" is ignored; when numeric parts match, a stable release beats a pre-release suffix after "-".
     */
    private fun compareVersions(first: String, second: String): Int {
        fun parts(version: String) = version
            .removePrefix("v")
            .substringBefore('-')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }

        val firstParts = parts(first)
        val secondParts = parts(second)
        val size = maxOf(firstParts.size, secondParts.size)
        for (index in 0..<size) {
            val comparison = firstParts.getOrElse(index) { 0 }.compareTo(secondParts.getOrElse(index) { 0 })
            if (comparison != 0) return comparison
        }

        val firstSuffix = first.removePrefix("v").substringAfter('-', "")
        val secondSuffix = second.removePrefix("v").substringAfter('-', "")
        return when {
            firstSuffix == secondSuffix -> 0
            firstSuffix.isEmpty() -> 1
            secondSuffix.isEmpty() -> -1
            else -> firstSuffix.compareTo(secondSuffix)
        }
    }
    // TNK <--

    data class Arguments(
        // SY -->
        val isPreview: Boolean,
        // SY <--
        val commitCount: Int,
        val versionName: String,
        val repository: String,
        // SY -->
        val syDebugVersion: String,
        // SY <--
        val forceCheck: Boolean = false,
    )

    sealed interface Result {
        data class NewUpdate(val release: Release) : Result
        data object NoNewUpdate : Result
        data object OsTooOld : Result
    }
}
