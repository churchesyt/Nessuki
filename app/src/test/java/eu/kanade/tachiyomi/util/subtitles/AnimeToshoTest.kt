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
    fun includesCollectionsAcrossTheirRangeOnlyOnce() {
        val html = """
            <div class="link">
              <a href="/view/1">Bleach S01E42</a>
              <a href="/view/2">[Erai-raws] Bleach - 001 ~ 366 [480p]</a>
              <a href="/view/2">[Erai-raws] Bleach - 001 ~ 366 [480p]</a>
              <a href="/view/3">Bleach 001-012</a>
            </div>
        """.trimIndent()
        fun paths(ep: Double) = AnimeTosho.parse(html, true, ep, 1, "Bleach").map { it.path }
        assertEquals(listOf("/view/1", "/view/2"), paths(42.0))
        assertEquals(listOf("/view/2"), paths(366.0))
        assertEquals(emptyList<String>(), paths(367.0))
    }

    @Test
    fun originalTitleWinsWhenASequelRestartsAtOne() {
        val html = """
            <div class="link">
              <a href="/view/3">Other S01E01</a>
              <a href="/view/2">BLEACH: Thousand-Year Blood War S01E01</a>
              <a href="/view/1">[Group] Bleach (2004) - S01</a>
            </div>
        """.trimIndent()
        assertEquals("/view/1", AnimeTosho.parse(html, true, 1.0, 1, "Bleach").single().path)
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "NESSUKI_LIVE", matches = "1")
    fun originalBleach() {
        runBlocking {
            val results = AnimeTosho.list("Bleach", null, 1.0, 1)
            assertEquals(true, results.any { it.path == "/view/537504" })
            assertEquals(true, results.all { it.label.contains("Bleach", true) && !it.label.contains("Blood War", true) })
        }
    }

    @Test
    fun distinguishesSeasonsAndEpisodes() {
        val html = """
            <div class="link">
              <a href="/view/3">Bleach S03E01</a>
              <a href="/view/2">Bleach S01E02</a>
              <a href="/view/1">Bleach S01E01</a>
            </div>
        """.trimIndent()
        assertEquals("/view/1", AnimeTosho.parse(html, true, 1.0, 1).single().path)
        assertEquals("/view/3", AnimeTosho.parse(html, true, 1.0, 3).single().path)
        assertEquals(2, AnimeTosho.seasonOf("Bleach 2nd Season"))
    }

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
