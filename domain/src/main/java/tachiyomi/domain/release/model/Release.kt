package tachiyomi.domain.release.model

import android.os.Build

/**
 * Contains information about the latest release.
 */
data class Release(
    val version: String,
    val info: String,
    val releaseLink: String,
    // SY -->
    private val assets: List<String>,
    // SY <--
) {
    // SY -->

    /**
     * Get download link of latest release from the assets.
     * @return download link of latest release.
     */
    fun getDownloadLink(): String {
        // TNK -->
        // Matches the asset names the release workflow uploads
        return assets.find { it.endsWith("/Tanukiyomi-${Build.SUPPORTED_ABIS[0]}.apk") }
            ?: assets.find { it.endsWith("/Tanukiyomi-universal.apk") }
            ?: assets.firstOrNull()
            ?: releaseLink
        // TNK <--
    }

    /**
     * Assets class containing download url.
     */
    data class Assets(val downloadLink: String)
    // SY <--
}
