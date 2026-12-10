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
    // TNK -->
    private val assetDigests: Map<String, String> = emptyMap(),
    // TNK <--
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

    // TNK -->

    /** The SHA-256 of [getDownloadLink]'s file, when the release publishes it. */
    fun getDownloadSha256(): String? {
        return assetDigests[getDownloadLink()]?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")
    }
    // TNK <--

    /**
     * Assets class containing download url.
     */
    data class Assets(val downloadLink: String)
    // SY <--
}
