package tachiyomi.domain.release.interactor

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.release.model.Release
import tachiyomi.domain.release.service.ReleaseService
import java.time.Instant
import java.time.temporal.ChronoUnit

class GetApplicationRelease(
    private val service: ReleaseService,
    private val preferenceStore: PreferenceStore,
) {

    private val lastChecked: Preference<Long> by lazy {
        preferenceStore.getLong(Preference.appStateKey("last_app_check"), 0)
    }

    suspend fun await(arguments: Arguments): Result {
        val now = Instant.now()

        // Limit checks to once every 2 days at most
        val nextCheckTime = Instant.ofEpochMilli(lastChecked.get()).plus(2, ChronoUnit.DAYS)
        if (!arguments.forceCheck && now.isBefore(nextCheckTime)) {
            return Result.NoNewUpdate
        }

        // KMK -->
        val releases = service.releaseNotes(arguments.repository)
            .filter {
                !it.preRelease && !it.draft && (!it.version.startsWith("nessuki-") || it.hasApk()) &&
                    isNewVersion(
                        arguments.isPreview,
                        arguments.commitCount,
                        arguments.versionName,
                        it.version,
                    )
            }

        lastChecked.set(now.toEpochMilli())
        val latest = releases.getLatest() ?: return Result.NoNewUpdate
        // KMK <--

        // ANZ -->
        return if (arguments.isThirdParty) Result.ThirdPartyInstallation else Result.NewUpdate(latest)
        // ANZ <--
    }

    // KMK -->
    suspend fun awaitReleaseNotes(arguments: Arguments): Result {
        val releases = service.releaseNotes(arguments.repository)
            .filter { !it.preRelease && !it.draft }
        val checksumRegex = """---(\R|.)*Checksums(\R|.)*""".toRegex()

        val release = releases.firstOrNull()
            ?.copy(
                info = releases.joinToString("\r---\r") {
                    "## ${it.version}\r\r" +
                        it.info.replace(checksumRegex, "")
                },
            )
        if (release == null) return Result.NoNewUpdate
        return Result.NewUpdate(release)
    }
    // KMK <--

    /**
     * [isPreview] is if current version is Preview (beta) build
     *
     * [versionTag] is the version of new release
     *
     * Release (stable) version will compare with current's [versionName] ("v0.1.2")
     *
     * Preview (beta) version will compare with current's [commitCount] ("r1234")
     */
    private fun isNewVersion(
        isPreview: Boolean,
        commitCount: Int,
        versionName: String,
        versionTag: String,
    ): Boolean {
        // ANZ -->
        return if (isPreview) {
            (versionTag.removePrefix("r").toIntOrNull() ?: return false) > commitCount
        } else {
            isNewVersion(versionName, versionTag)
        }
        // ANZ <--
    }

    data class Arguments(
        /** If current version is Preview (beta) build */
        val isPreview: Boolean,
        /** If current version is from third party */
        val isThirdParty: Boolean,
        /** Commit count of current version */
        val commitCount: Int,
        /** Current version name, could be version tag (v0.1.2) or commit count (r1234) */
        val versionName: String,
        /** Repository name */
        val repository: String,
        /** Force check for new update */
        val forceCheck: Boolean = false,
    )

    sealed interface Result {
        data class NewUpdate(val release: Release) : Result
        data object NoNewUpdate : Result
        data object OsTooOld : Result
        data object ThirdPartyInstallation : Result
    }
}

// KMK --.
internal fun List<Release>.getLatest(): Release? {
    val checksumRegex = """---(\R|.)*Checksums(\R|.)*""".toRegex()

    return firstOrNull()
        ?.copy(
            info = joinToString("\r---\r") {
                "## ${it.version}\r\r" +
                    it.info.replace(checksumRegex, "")
            },
        )
}
// KMK <--

// ANZ -->
// GitHub uses nessuki-v0.6.5-9. The final number identifies the CI run, not the patch version.
private val releaseTag = Regex("""(?:nessuki-)?v?(\d+)\.(\d+)\.(\d+)(?:-\d+)?""")

private fun releaseVersion(tag: String): List<Int>? =
    releaseTag.matchEntire(tag)?.destructured?.let { (major, minor, patch) ->
        listOf(major, minor, patch).map { it.toIntOrNull() ?: return null }
    }

fun isNewVersion(current: String, tag: String): Boolean {
    val installed = releaseVersion(current) ?: return false
    val available = releaseVersion(tag) ?: return false
    for (index in installed.indices) {
        if (available[index] != installed[index]) return available[index] > installed[index]
    }
    return false
}
// ANZ <--
