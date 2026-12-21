package eu.kanade.tachiyomi.util.subtitles

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// ANZ -->
class SubtitleCatTest {
    @Test
    fun findsEpisodeVariantsAndRejectsOtherEpisodes() {
        val html = """
            <a href="subs/1/named.html">Watch Kemonokko Tsuushin Episode 2 Online in 4K</a>
            <a href="subs/2/dashed.html">[Group] Kemonokko Tsuushin - 02 [1080p].eng</a>
            <a href="subs/3/plain.html">Kemonokko Tsuushin The Animation 02</a>
            <a href="subs/4/other.html">Kemonokko Tsuushin The Animation 03</a>
            <a href="subs/5/season.html">Kemonokko Tsuushin S02E02</a>
        """.trimIndent()
        assertEquals(
            listOf("/subs/1/named.html", "/subs/2/dashed.html", "/subs/3/plain.html"),
            SubtitleCat.parseReleases(html, "Kemonokko Tsuushin", 2.0, 1).map { it.path },
        )
    }

    @Test
    fun acceptsOnlyDownloadableTracksOnTheProviderDomain() {
        val html = """
            <a id="download_en" href="/subs/2/Title 02-en.srt">Download</a>
            <a id="download_es-419" href="/subs/2/Title 02-es-419.srt">Download</a>
            <a id="download_de" href="https://example.org/subs/2/Title-de.srt">Download</a>
            <button id="translate_fr">Translate</button>
        """.trimIndent()
        assertEquals(
            listOf("/subs/2/Title%2002-es-419.srt", "/subs/2/Title%2002-en.srt"),
            SubtitleCat.parseTracks(html).map { it.path },
        )
    }
}
// ANZ <--
