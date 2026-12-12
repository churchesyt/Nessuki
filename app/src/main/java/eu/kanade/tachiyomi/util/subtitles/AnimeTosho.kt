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
    private val spanish = Regex("""(?i)\b(spa|es|esp|espa?ol|spanish|latino|castellano)\b""")

    fun parse(html: String, search: Boolean, episode: Double): List<Link> {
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
        val match = Regex("""(?i)(?:S\d+E|EP?|^|[\s._\[-])0*$number(?:v\d+)?(?!\d|\.\d)""")
        return links.filter { (if (search) release else file).matches(it.path) }
            .sortedByDescending { match.containsMatchIn(it.label) }
    }

    suspend fun list(query: String, link: Link?, episode: Double) = withContext(Dispatchers.IO) {
        val path = link?.path ?: (
            "/search?" + "$HOST/search".toHttpUrl().newBuilder()
                .addQueryParameter("q", query.trim()).build().encodedQuery
            )
        require(link == null || release.matches(path) || file.matches(path))
        parse(fetch(path).toString(Charsets.UTF_8), link == null, episode)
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
