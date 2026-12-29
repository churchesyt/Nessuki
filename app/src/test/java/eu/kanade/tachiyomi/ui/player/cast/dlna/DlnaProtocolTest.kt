package eu.kanade.tachiyomi.ui.player.cast.dlna

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// ANZ -->
class DlnaProtocolTest {
    @Test
    fun ranges() {
        assertEquals(0L..9L, byteRange("bytes=0-", 10))
        assertEquals(7L..9L, byteRange("bytes=-3", 10))
        assertEquals(3L..9L, byteRange("bytes=3-100", 10))
        assertEquals(3L..3L, byteRange("bytes=3-3", 10))
        for (header in listOf("bytes=-0", "bytes=10-", "bytes=2-1", "bytes=1-2,5-8", "bytes=-")) {
            assertNull(byteRange(header, 10))
        }
    }

    @Test
    fun localOnly() {
        val local = Lan(privateIp("192.168.1.57")!!, 24)
        val tv = privateIp("192.168.1.77")!!
        assertTrue(local.accepts(tv))
        assertFalse(local.accepts(local.address))
        assertFalse(local.accepts(privateIp("192.168.2.77")!!))
        assertFalse(local.accepts(privateIp("192.168.1.255")!!))
        assertNull(privateIp("127.0.0.1"))
        assertNull(privateIp("8.8.8.8"))
        assertNull(privateIp("192.168.1.xyz"))
        assertTrue("http://192.168.1.77:9197/dmr".toHttpUrl().safeFor(tv))
        assertFalse("http://192.168.1.77@192.168.1.2/".toHttpUrl().safeFor(tv))
    }

    @Test
    fun metadataEscapesTitlesAndKeepsSeconds() {
        val title = "A & B <3"
        val doc = parseXml(metadata(title, "http://tv/stream", "video/mp4", 3661, "http://tv/sub.srt"))
        assertEquals(title, doc.field("title"))
        assertEquals("01:01:01.000", doc.nodes("res").single().getAttribute("duration"))
        assertEquals("http://tv/sub.srt", doc.field("CaptionInfoEx"))
        assertEquals(3661, parseTime("01:01:01.250"))
        assertNull(parseTime("NOT_IMPLEMENTED"))
        assertThrows(IllegalArgumentException::class.java) { parseXml("<!DOCTYPE a><a/>") }
    }

    @Test
    fun optionalReadOnlyRendererProbe() {
        val target = System.getenv("NESSUKI_RENDERER_IP")
        org.junit.jupiter.api.Assumptions.assumeTrue(target != null)
        val devices = mutableListOf<Renderer>()
        discover(target) { devices.add(it) }
        val tv = devices.single()
        assertEquals(target, tv.address)
        assertTrue("video/mp4" in tv.formats)
        assertTrue("Seek" in tv.transport.actions)
        assertTrue(tv.volume != null)
        assertTrue(tv.transport.call("GetTransportInfo").field("CurrentTransportState").isNotBlank())
    }
}
// ANZ <--
