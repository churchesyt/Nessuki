package eu.kanade.tachiyomi.util.subtitles

import eu.kanade.tachiyomi.network.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.File
import java.util.concurrent.TimeUnit

// ANZ -->
internal object SubtitleCat {
    private const val HOST = "https://www.subtitlecat.com"
    private const val MAX_BYTES = 4 * 1024 * 1024L
    private val client by lazy {
        OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .callTimeout(15, TimeUnit.SECONDS).build()
    }
    private val episodeTag = Regex("""(?i)\bS(\d{1,2})[ ._-]*E(\d+(?:\.\d+)?)(?:v\d+)?\b""")
    private val namedEpisode = Regex("""(?i)\b(?:episode|episodio|ep|e)[ ._-]*(\d+(?:\.\d+)?)(?:v\d+)?\b""")
    private val unlabelledEpisode = Regex("""(?:\s+-\s+|[ ._-]+)(\d+(?:\.\d+)?)(?:v\d+)?(?=\s*(?:\[|$))""")
    private val words = Regex("""[^\p{L}\p{N}]+""")
    private val language = Regex("""(?i)[a-z]{2,3}(?:-[a-z0-9]{2,8})*""")

    private suspend fun fetch(url: String): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).await().use { response ->
            check(response.isSuccessful)
            response.peekBody(MAX_BYTES + 1).bytes().also { require(it.size <= MAX_BYTES) }
        }
    }

    suspend fun list(title: String, link: AnimeTosho.Link?, episode: Double, season: Int): List<AnimeTosho.Link> {
        if (link != null) {
            require(isRelease(link.path))
            return parseTracks(fetch(HOST + link.path).decodeToString())
        }
        val number = episode.toString().removeSuffix(".0")
        val padded = number.padStart(2, '0')
        val tag = "S" + season.toString().padStart(2, '0') + "E" + padded
        return listOf(title, "$title $tag", "$title $number", "$title $padded").distinct().flatMap { term ->
            val url = "$HOST/index.php".toHttpUrl().newBuilder().addQueryParameter("search", term).build()
            parseReleases(fetch(url.toString()).decodeToString(), title, episode, season)
        }.distinctBy { it.path }
    }

    fun parseReleases(html: String, title: String, episode: Double, season: Int): List<AnimeTosho.Link> {
        val normalized = title.lowercase().replace(words, " ").trim()
        if (normalized.isBlank()) return emptyList()
        return Jsoup.parse(html, HOST).select("a[href]").mapNotNull { anchor ->
            val path = subtitlePath(anchor.absUrl("href"))?.takeIf(::isRelease) ?: return@mapNotNull null
            val label = anchor.text()
            val text = " " + label.lowercase().replace(words, " ").trim() + " "
            if (" $normalized " !in text) return@mapNotNull null
            val tagged = episodeTag.find(label)
            val foundSeason = tagged?.groupValues?.get(1)?.toInt() ?: AnimeTosho.seasonOf(label) ?: 1
            val foundEpisode = tagged?.groupValues?.get(2)
                ?: (namedEpisode.find(label) ?: unlabelledEpisode.find(label))?.groupValues?.get(1)
            if (foundSeason == season && foundEpisode?.toDoubleOrNull() == episode) AnimeTosho.Link(path, label) else null
        }.distinctBy { it.path }
    }

    fun parseTracks(html: String): List<AnimeTosho.Link> =
        Jsoup.parse(html, HOST).select("a[id^=download_][href]").mapNotNull { anchor ->
            val code = anchor.id().removePrefix("download_").takeIf(language::matches) ?: return@mapNotNull null
            val path = subtitlePath(anchor.absUrl("href"))?.takeIf(::isTrackPath) ?: return@mapNotNull null
            val name = java.util.Locale.forLanguageTag(code).displayName.ifBlank { code }
            AnimeTosho.Link(path, "$name ($code)")
        }.distinctBy { it.path }.sortedByDescending { it.label.contains("(es", ignoreCase = true) }

    private fun subtitlePath(url: String): String? {
        val parsed = runCatching { url.toHttpUrl() }.getOrNull() ?: return null
        return parsed.encodedPath.takeIf {
            parsed.isHttps && parsed.port == 443 && parsed.host in setOf("www.subtitlecat.com", "subtitlecat.com") &&
                parsed.username.isEmpty() && parsed.password.isEmpty() && it.startsWith("/subs/")
        }
    }

    private fun isRelease(path: String) = path.startsWith("/subs/") && path.endsWith(".html", ignoreCase = true)
    private fun isTrackPath(path: String) = path.startsWith("/subs/") && path.endsWith(".srt", ignoreCase = true)
    fun isTrack(link: AnimeTosho.Link) = isTrackPath(link.path)

    suspend fun download(dir: File, link: AnimeTosho.Link): File = withContext(Dispatchers.IO) {
        require(isTrack(link))
        val (extension, data) = AnimeTosho.decode(fetch(HOST + link.path))
        require(extension == "srt")
        val folder = dir.resolve("subtitlecat")
        check(folder.mkdirs() || folder.isDirectory)
        val target = File.createTempFile("subtitle-", ".srt", folder)
        try {
            target.writeBytes(data)
            target
        } catch (failure: Exception) {
            target.delete()
            throw failure
        }
    }
}
// ANZ <--
