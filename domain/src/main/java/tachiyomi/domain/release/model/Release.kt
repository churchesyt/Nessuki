package tachiyomi.domain.release.model

import android.os.Build

/**
 * Contains information about the latest release.
 */
data class Release(
    val version: String,
    val info: String,
    val releaseLink: String,
    private val assets: List<String>,
    // KMK -->
    val preRelease: Boolean = false,
    val draft: Boolean = false,
    // KMK <--
) {

    // ANZ -->
    fun hasApk(): Boolean = assets.any { it.endsWith(".apk") }

    fun getDownloadLink(): String = selectApk(Build.SUPPORTED_ABIS.toList())

    fun selectApk(abis: List<String>): String {
        val apks = assets.filter { it.endsWith(".apk") }
        return (abis + "universal").firstNotNullOfOrNull { abi ->
            apks.firstOrNull { it.endsWith("-$abi-release.apk") }
        } ?: apks.firstOrNull() ?: releaseLink
    }
    // ANZ <--

    /**
     * Assets class containing download url.
     */
    data class Assets(val downloadLink: String)
}
