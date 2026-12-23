package eu.kanade.tachiyomi.data.download

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

// ANZ -->
internal enum class ExternalLink { MAGNET, TORRENT, WEB, LOCAL, UNSUPPORTED }

private val torrentHash = Regex(
    """[?&]xt=urn:(?:btih:(?:[a-f0-9]{40}|[a-z2-7]{32})|btmh:1220[a-f0-9]{64})(?:&|$)""",
    RegexOption.IGNORE_CASE,
)

internal fun externalLink(url: String): ExternalLink {
    if (url.startsWith("magnet:?", ignoreCase = true) && torrentHash.containsMatchIn(url)) return ExternalLink.MAGNET
    val web = url.toHttpUrlOrNull() ?: return ExternalLink.UNSUPPORTED
    if (web.host in setOf("localhost", "127.0.0.1", "::1")) return ExternalLink.LOCAL
    return if (web.encodedPath.endsWith(".torrent", ignoreCase = true)) ExternalLink.TORRENT else ExternalLink.WEB
}

internal fun managerIntent(context: Context, url: String, selected: String): Intent? {
    val uri = Uri.parse(url)
    val kind = externalLink(url)
    if (kind == ExternalLink.LOCAL || kind == ExternalLink.UNSUPPORTED) return null
    val packages = if (selected.isBlank() || selected == "None") externalManagers else listOf(selected)
    for (pkg in packages) {
        if (pkg !in externalManagers) continue
        val candidates = buildList {
            if (kind == ExternalLink.WEB) add(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*"))
            if (kind == ExternalLink.TORRENT) add(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/x-bittorrent"))
            add(Intent(Intent.ACTION_VIEW, uri))
            if (kind != ExternalLink.MAGNET) {
                add(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url))
            }
        }
        for (candidate in candidates) {
            candidate.setPackage(pkg)
            val activity = context.packageManager.queryIntentActivities(
                candidate,
                android.content.pm.PackageManager.MATCH_DEFAULT_ONLY,
            ).map { it.activityInfo }.filter {
                it.exported && it.enabled && it.packageName == pkg && it.permission == null
            }.minByOrNull {
                when {
                    it.name.contains("Downloader", true) -> 0
                    it.name.contains("Editor", true) || it.name.contains("Add", true) -> 1
                    it.name.contains("Browser", true) -> 3
                    else -> 2
                }
            } ?: continue
            return candidate.setComponent(ComponentName(pkg, activity.name))
        }
    }
    return null
}
// ANZ <--
