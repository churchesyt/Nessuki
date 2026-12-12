package eu.kanade.tachiyomi.util.subtitles

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.junit.jupiter.api.io.TempDir
import org.tukaani.xz.LZMA2Options
import org.tukaani.xz.XZOutputStream
import java.io.ByteArrayOutputStream
import java.io.File

// ANZ -->
class AnimeToshoTest {
    @Test
    fun prefersEpisodeAndSpanishAndRejectsOffsiteLinks() {
        val batch = """<a href="/file/a.2">Title S01E02</a><a href="/file/a.1">Title S01E01</a>"""
        assertEquals("/file/a.1", AnimeTosho.parse(batch, false, 1.0).first().path)
        val page = """<a href="/download/7/subs/file/8">eng [SRT]</a>
            <a href="/download/7/subs/file/9">Latino [spa, ASS]</a>
            <a href="https://invalid.example/download/7/subs/file/1">spa</a>
            <a href="/download/7/subs/all">All Attachments</a>"""
        val tracks = AnimeTosho.parse(page, false, 3.0)
        assertEquals(2, tracks.size)
        assertEquals("/download/7/subs/file/9", tracks.first().path)
    }

    @Test
    fun decodesXzAndRejectsHtml() {
        val stream = ByteArrayOutputStream()
        XZOutputStream(stream, LZMA2Options(1)).use { it.write("[Script Info]\n[Events]\n".toByteArray()) }
        assertEquals("ass", AnimeTosho.decode(stream.toByteArray()).first)
        assertThrows(IllegalStateException::class.java) { AnimeTosho.decode("<html>".toByteArray()) }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "NESSUKI_LIVE", matches = "1")
    fun realTrack(@TempDir dir: File) {
        runBlocking {
            val release = AnimeTosho.list("Frieren", null, 1.0).first { it.path == "/view/687355" }
            val file = AnimeTosho.list("", release, 1.0).first { it.path.endsWith(".1396788") }
            val sub = AnimeTosho.list("", file, 1.0).first { it.path.endsWith("/3586174") }
            assertEquals("ass", AnimeTosho.download(dir, sub).extension)
        }
    }
}
// ANZ <--
