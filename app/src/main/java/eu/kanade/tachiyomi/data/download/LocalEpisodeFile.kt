package eu.kanade.tachiyomi.data.download

import com.hippo.unifile.UniFile
import kotlinx.coroutines.ensureActive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.storage.nameWithoutExtension
import tachiyomi.domain.episode.service.EpisodeRecognition
import tachiyomi.source.localanime.io.Archive
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

// ANZ -->
internal class InvalidLocalVideo : IOException()
internal class LocalVideoExists : IOException()

internal fun validEpisodeLink(value: String): Boolean {
    val url = value.toHttpUrlOrNull() ?: return false
    return url.isHttps && url.username.isEmpty() && url.password.isEmpty()
}

internal fun providerPage(value: String): Boolean {
    val url = value.toHttpUrlOrNull() ?: return false
    val host = url.host.removePrefix("www.")
    return when (host) {
        "mega.nz", "mega.co.nz", "mega.io" -> true
        "gofile.io" -> url.pathSegments.firstOrNull() == "d"
        else -> false
    }
}

internal fun episodeBaseName(number: Int): String {
    require(number > 0)
    return "Episode " + number.toString().padStart(3, '0')
}

internal fun checkEpisodeMissing(directory: UniFile, title: String, number: Int) {
    val exists = checkNotNull(directory.listFiles()).any {
        Archive.isSupported(it) &&
            EpisodeRecognition.parseEpisodeNumber(title, it.nameWithoutExtension.orEmpty()) == number.toDouble()
    }
    if (exists) throw LocalVideoExists()
}

internal fun videoContainer(bytes: ByteArray): String {
    if (bytes.size < 12) throw InvalidLocalVideo()
    val start = bytes.toString(Charsets.ISO_8859_1)
    return when {
        start.startsWith("ftyp", 4) -> when (start.substring(8, 12)) {
            "avif", "avis", "heic", "heix", "mif1", "msf1" -> throw InvalidLocalVideo()
            "qt  " -> "mov"
            else -> "mp4"
        }
        start.startsWith("\u001a\u0045\u00df\u00a3") -> if ("webm" in start) "webm" else "mkv"
        start.startsWith("RIFF") && start.startsWith("AVI ", 8) -> "avi"
        else -> throw InvalidLocalVideo()
    }
}

internal suspend fun copyEpisodeVideo(
    input: InputStream,
    output: OutputStream,
    expected: Long,
    report: suspend (Int) -> Unit,
): String {
    val header = ByteArray(512)
    var offset = 0
    while (offset < header.size) {
        val size = input.read(header, offset, header.size - offset)
        if (size < 0) throw InvalidLocalVideo()
        offset += size
    }
    val extension = videoContainer(header)
    output.write(header)
    val buffer = ByteArray(64 * 1024)
    var total = header.size.toLong()
    var previous = -1
    while (true) {
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        val size = input.read(buffer)
        if (size < 0) break
        output.write(buffer, 0, size)
        total += size
        if (expected > 0) {
            val percent = (total * 100 / expected).toInt()
            if (percent >= previous + 2) {
                report(percent)
                previous = percent
            }
        }
    }
    if (expected >= 0 && total != expected) throw IOException()
    return extension
}
// ANZ <--
