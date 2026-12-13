package eu.kanade.tachiyomi.util.subtitles

import eu.kanade.tachiyomi.network.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.tukaani.xz.XZInputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit

// ANZ -->
internal object AnimeTosho {
    data class Link(val path: String, val label: String)

    private const val HOST = "https://animetosho.net"
    private val client by lazy {
        OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .callTimeout(25, TimeUnit.SECONDS).build()
    }

    private fun InputStream.bounded(limit: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = read(buffer)
            if (count < 0) return output.toByteArray()
            require(output.size() + count <= limit)
            output.write(buffer, 0, count)
        }
    }

    private suspend fun fetch(path: String): ByteArray {
        var url = (HOST + path).toHttpUrl()
        repeat(4) {
            require(url.isHttps && url.port == 443 && url.host in setOf("animetosho.net", "storage.animetosho.net"))
            require(url.username.isEmpty() && url.password.isEmpty())
            val request = Request.Builder().url(url).build()
            client.newCall(request).await().use { response ->
                if (response.isRedirect) {
                    url = requireNotNull(url.resolve(requireNotNull(response.header("Location"))))
                } else {
                    check(response.isSuccessful)
                    return response.body.byteStream().bounded(4 * 1024 * 1024)
                }
            }
        }
        error("Redirect limit")
    }

    private val release = Regex("/view/[0-9]+")
    private val file = Regex("/file/[A-Za-z0-9._%-]+")
    private val track = Regex("/download/[0-9]+/subs/file/[0-9]+")
    private val batch = Regex("""(?i)(?<![\w.])(\d{1,4})\s*(?:~|～|-|–|—|to)\s*(\d{1,4})(?![\w.])""")

    private fun episodeRange(label: String): IntRange? = batch.findAll(label).firstNotNullOfOrNull {
        val start = it.groupValues[1].toInt()
        val end = it.groupValues[2].toInt()
        (start..end).takeIf { start in 1 until end && start < 1900 }
    }

    private val spanish = Regex("""(?i)\b(spa|es|esp|español|spanish|latino|castellano)\b""")

    fun parse(html: String, search: Boolean, episode: Double, season: Int = 1, title: String = ""): List<Link> {
        val doc = Jsoup.parse(html)
        val anchors = doc.select(if (search) "div.link a[href]" else "a[href]")
        val links = anchors.mapNotNull {
            val path = it.attr("href")
            val label = it.text().trim().take(240)
            if (label.isEmpty()) null else Link(path, label)
        }.distinctBy { it.path }
        val subtitles = links.filter { track.matches(it.path) }
        if (!search && subtitles.isNotEmpty()) return subtitles.sortedByDescending { spanish.containsMatchIn(it.label) }
        val number = Regex.escape(episode.toString().removeSuffix(".0"))
        val match = Regex("""(?i)(?:S\d+[ ._-]*E|EP?|^|[\s._\[-])0*$number(?:v\d+)?(?!\d|\.\d)""")
        val explicit = Regex("""(?i)\b(?:ep?(?:isode)?[ ._-]*|s\d+[ ._-]*e)(\d+(?:\.\d+)?)""")
        val words = Regex("""[^\p{L}\p{N}]+""")
        val normalized = title.lowercase().replace(words, " ").trim()
        val direct = Regex("""^(\d{4} )?(s(?:eason )?\d|ep?\d|\d|complete\b|batch\b|$)""")
        val candidates = links.filter { (if (search) release else file).matches(it.path) }
            .filter { (seasonOf(it.label) ?: if (search) 1 else season) == season }
            .filter { explicit.find(it.label)?.groupValues?.get(1)?.toDoubleOrNull()?.let { n -> n == episode } != false }
            .filter { link ->
                val range = if (search) episodeRange(link.label) else null
                range == null || (episode >= range.first && episode <= range.last)
            }
            .sortedWith(
                compareByDescending<Link> { match.containsMatchIn(it.label) }
                    .thenByDescending { search && episodeRange(it.label) != null },
            )
        if (!search || normalized.isBlank()) return candidates
        val needle = " $normalized "
        val groups = Regex("""^(?:\s*\[[^\]]+]\s*)+""")
        val titled = candidates.mapNotNull { link ->
            val text = " " + link.label.lowercase().replace(words, " ").trim() + " "
            if (needle !in text) return@mapNotNull null
            val name = groups.replaceFirst(link.label, "").lowercase().replace(words, " ").trim()
            val exact = (" $name ").startsWith(needle) && direct.containsMatchIn(name.removePrefix(normalized).trim())
            link to exact
        }
        // A sequel can restart at S01E01. Prefer the exact title followed by year/episode metadata.
        return titled.filter { it.second }.ifEmpty { titled }.map { it.first }
    }

    private val seasonPattern = Regex(
        """(?i)(?:^|[\s._\[-])(?:s(?:eason)?|temporada)[ ._-]*(\d{1,2})(?=e\d|\b|_)|(\d+)(?:st|nd|rd|th) season""",
    )

    fun seasonOf(title: String) = seasonPattern.find(title)?.groupValues?.drop(1)?.firstNotNullOfOrNull { it.toIntOrNull() }

    suspend fun list(query: String, link: Link?, episode: Double, season: Int = 1) = withContext(Dispatchers.IO) {
        if (link != null) {
            require(release.matches(link.path) || file.matches(link.path))
            return@withContext parse(fetch(link.path).toString(Charsets.UTF_8), false, episode, season)
        }
        val title = seasonPattern.replace(query, " ").trim()
        val ep = episode.toString().removeSuffix(".0").padStart(2, '0')
        val tag = "S" + season.toString().padStart(2, '0')
        suspend fun search(term: String): String {
            val path = "/search?" + "$HOST/search".toHttpUrl().newBuilder()
                .addQueryParameter("q", term).build().encodedQuery
            return fetch(path).toString(Charsets.UTF_8)
        }
        // Collections are indexed by their first episode even when watching a later one.
        val primary = search("$title ${tag}E$ep")
        val collection = try {
            search(if (season == 1) "$title 001" else "$title $tag")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }
        parse(primary + "\n" + collection, true, episode, season, title).ifEmpty {
            if (season == 1) parse(search("$title $ep"), true, episode, season, title) else emptyList()
        }.ifEmpty { parse(search(title), true, episode, season, title) }
    }

    fun isTrack(link: Link) = track.matches(link.path)

    fun decode(bytes: ByteArray): Pair<String, ByteArray> {
        val data = if (bytes.firstOrNull() == 0xfd.toByte()) {
            XZInputStream(bytes.inputStream(), 65536).use { it.bounded(8 * 1024 * 1024) }
        } else {
            bytes
        }
        val text = data.toString(Charsets.UTF_8).removePrefix("\uFEFF").trimStart()
        val ext = when {
            text.startsWith("[Script Info]", true) && text.contains("[Events]", true) -> "ass"
            text.startsWith("WEBVTT") -> "vtt"
            Regex("""^(?:\d+\s+)?\d+:\d\d:\d\d[,.]\d+\s*-->""").containsMatchIn(text) -> "srt"
            else -> error("Not a text subtitle")
        }
        return ext to data
    }

    suspend fun download(dir: File, link: Link): File = withContext(Dispatchers.IO) {
        require(isTrack(link))
        val (extension, data) = decode(fetch(link.path))
        val folder = dir.resolve("tosho")
        check(folder.mkdirs() || folder.isDirectory)
        val target = folder.resolve(link.path.substringAfterLast('/') + "." + extension)
        val temp = File.createTempFile("sub", ".tmp", folder)
        try {
            temp.writeBytes(data)
            check(temp.renameTo(target))
            target
        } finally {
            temp.delete()
        }
    }
}
// ANZ <--
