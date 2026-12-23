package eu.kanade.tachiyomi.data.download

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// ANZ -->
class ExternalManagerIntentTest {
    @Test
    fun recognizesTorrentioMagnetWithTrackersAndFileIndex() {
        val hash = "0123456789abcdef".repeat(2) + "01234567"
        val url = "magnet:?xt=urn:btih:$hash&dn=$hash&tr=udp%3A%2F%2Fexample.org&index=4"
        assertEquals(ExternalLink.MAGNET, externalLink(url))
        assertEquals(ExternalLink.MAGNET, externalLink("magnet:?dn=test&xt=urn:btih:" + "A".repeat(32)))
    }

    @Test
    fun distinguishesDebridStreamFromTorrentFiles() {
        assertEquals(ExternalLink.WEB, externalLink("https://example.org/media/1"))
        assertEquals(ExternalLink.TORRENT, externalLink("https://example.org/video.torrent?key=1"))
    }

    @Test
    fun rejectsInvalidMagnetsAndLocalServers() {
        assertEquals(ExternalLink.UNSUPPORTED, externalLink("magnet:?xt=urn:btih:null"))
        assertEquals(ExternalLink.UNSUPPORTED, externalLink("file:///storage/test.mp4"))
        assertEquals(ExternalLink.LOCAL, externalLink("http://localhost:1/video"))
        assertEquals(ExternalLink.LOCAL, externalLink("http://127.0.0.1:8000/video"))
    }
}
// ANZ <--
