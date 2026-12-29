package eu.kanade.tachiyomi.ui.player.cast.dlna

import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.network.NetworkHelper
import fi.iki.elonen.NanoHTTPD
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// ANZ -->
internal class TvMediaServer(
    private val context: Context,
    private val tv: Renderer,
    video: Video,
    subtitle: String?,
) : NanoHTTPD(tv.lan.address.hostAddress, 0) {
    private val token = "/${UUID.randomUUID()}"
    private val source = video.videoUrl
    private val headers = video.headers
    private val client by lazy {
        OkHttpClient.Builder().cookieJar(Injekt.get<NetworkHelper>().cookieJar)
            .followRedirects(false).followSslRedirects(false)
            .connectTimeout(6, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    }
    private val path = Uri.parse(source).path.orEmpty().lowercase()
    private val hint = video.mimeType.orEmpty().substringBefore(';').lowercase()
    val mime = when {
        path.endsWith(".mkv") || hint in listOf("video/x-matroska", "video/x-mkv") ->
            if ("video/x-mkv" in tv.formats) "video/x-mkv" else "video/x-matroska"
        path.endsWith(".webm") -> "video/webm"
        hint.startsWith("video/") -> hint
        else -> "video/mp4"
    }
    private val ext = when (mime) {
        "video/x-mkv", "video/x-matroska" -> "mkv"
        "video/webm" -> "webm"
        else -> "mp4"
    }
    private val caption = subtitle?.takeIf { Uri.parse(it).path?.endsWith(".srt", true) == true }
    private val videoPath = "$token/video.$ext"
    private val subtitlePath = "$token/video.srt"
    private val base get() = "http://${tv.lan.address.hostAddress}:$listeningPort"
    val url get() = base + videoPath
    val captionUrl get() = caption?.let { base + subtitlePath }
    val supported = !path.endsWith(".m3u8") && !path.endsWith(".mpd") &&
        !hint.contains("mpegurl") && !hint.contains("dash") &&
        (tv.formats.isEmpty() || mime in tv.formats || "*" in tv.formats || "video/*" in tv.formats)

    private fun openFile(value: String): FileInputStream {
        val uri = Uri.parse(value)
        return when (uri.scheme) {
            "content" -> android.os.ParcelFileDescriptor.AutoCloseInputStream(
                requireNotNull(context.contentResolver.openFileDescriptor(uri, "r")),
            )
            "file", null -> {
                val file = File(requireNotNull(uri.path)).canonicalFile
                require(file.isFile && (file.path.startsWith("/storage/") ||
                    (value == caption && file.path.startsWith(context.noBackupFilesDir.resolve("episode-subtitles").canonicalPath + "/"))))
                FileInputStream(file)
            }
            else -> error("Unsupported media")
        }
    }

    private fun upstream(value: String, range: String?, requestHeaders: Headers?): okhttp3.Response {
        val request = Request.Builder().url(value)
        requestHeaders?.forEach { (key, content) ->
            if (key.lowercase() !in setOf("range", "host", "connection", "content-length", "accept-encoding")) {
                request.header(key, content)
            }
        }
        request.header("Accept-Encoding", "identity")
        if (range != null) request.header("Range", range)
        val call = client.newCall(request.build())
        return call.execute()
    }

    fun checkSource() {
        if (source.startsWith("https://") || source.startsWith("http://")) {
            upstream(source, "bytes=0-0", headers).use {
                check(it.code == 206 && it.header("Content-Range")?.startsWith("bytes 0-0/") == true)
                check(it.header("Content-Type").orEmpty().lowercase().let { type ->
                    !type.contains("mpegurl") && !type.contains("dash") && !type.contains("text/html")
                })
            }
        } else {
            openFile(source).use { check(it.channel.size() > 0) }
        }
    }

    private fun failure(status: Response.Status) = newFixedLengthResponse(status, "text/plain", "")

    override fun serve(session: IHTTPSession): Response {
        if (session.remoteIpAddress != tv.address || session.method !in listOf(Method.GET, Method.HEAD)) {
            return failure(Response.Status.FORBIDDEN)
        }
        val sub = session.uri == subtitlePath
        val value = when (session.uri) {
            videoPath -> source
            subtitlePath -> caption ?: return failure(Response.Status.NOT_FOUND)
            else -> return failure(Response.Status.NOT_FOUND)
        }
        val type = if (sub) "application/x-subrip" else mime
        val range = session.headers["range"]
        var input: InputStream? = null
        return try {
            val partial = range != null
            val length: Long
            val contentRange: String?
            if (value.startsWith("http://") || value.startsWith("https://")) {
                if (partial && !Regex("""bytes=\d*-\d*""").matches(range.orEmpty())) {
                    return failure(Response.Status.RANGE_NOT_SATISFIABLE)
                }
                val remote = upstream(value, range, if (sub) null else headers)
                input = remote.body.byteStream()
                length = remote.body.contentLength()
                contentRange = remote.header("Content-Range")
                check(remote.code == (if (partial) 206 else 200) && length >= 0)
                if (partial) check(contentRange != null)
            } else {
                val file = openFile(value)
                input = file
                val size = file.channel.size()
                val bytes = if (range == null) 0L until size else byteRange(range, size)
                if (bytes == null) {
                    file.close()
                    return failure(Response.Status.RANGE_NOT_SATISFIABLE).apply { addHeader("Content-Range", "bytes */$size") }
                }
                file.channel.position(bytes.first)
                length = bytes.last - bytes.first + 1
                contentRange = if (partial) "bytes ${bytes.first}-${bytes.last}/$size" else null
            }
            val status = if (partial) Response.Status.PARTIAL_CONTENT else Response.Status.OK
            newFixedLengthResponse(status, type, input, length).apply {
                addHeader("Accept-Ranges", "bytes")
                addHeader("Cache-Control", "no-store")
                addHeader("transferMode.dlna.org", "Streaming")
                if (contentRange != null) addHeader("Content-Range", contentRange)
                if (!sub) {
                    addHeader("contentFeatures.dlna.org", FEATURES)
                    captionUrl?.let { addHeader("CaptionInfo.sec", it) }
                }
            }
        } catch (_: Exception) {
            runCatching { input?.close() }
            failure(Response.Status.INTERNAL_ERROR)
        }
    }
}
// ANZ <--
