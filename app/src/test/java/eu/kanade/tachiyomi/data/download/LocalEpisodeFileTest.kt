package eu.kanade.tachiyomi.data.download

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.episode.service.EpisodeRecognition
import java.io.ByteArrayOutputStream
import java.io.IOException

// ANZ -->
class LocalEpisodeFileTest {
    @Test
    fun requiresSecureWebLinksWithoutEmbeddedCredentials() {
        assertTrue(validEpisodeLink("https://example.org/file?token=abc"))
        assertFalse(validEpisodeLink("http://example.org/episode.mp4"))
        assertFalse(validEpisodeLink("https://user:pass@example.org/file"))
        assertFalse(validEpisodeLink("file:///storage/video.mp4"))
    }

    @Test
    fun providerPagesStaySeparateFromDirectFileUrls() {
        assertTrue(providerPage("https://mega.nz/file/example#fragment"))
        assertTrue(providerPage("https://gofile.io/d/example"))
        assertFalse(providerPage("https://store1.gofile.io/download/video.mp4"))
        assertFalse(providerPage("https://gofile.io.example.com/d/example"))
    }

    @Test
    fun fileNamesMatchLocalRecognition() {
        for (number in listOf(1, 2, 366, 1200)) {
            assertEquals(number.toDouble(), EpisodeRecognition.parseEpisodeNumber("Bleach", episodeBaseName(number)))
        }
    }

    @Test
    fun preservesDirectVideoAndReportsCompletion() = runBlocking {
        val bytes = ByteArray(120000)
        "ftypisom".toByteArray().copyInto(bytes, 4)
        val output = ByteArrayOutputStream()
        var percent = 0
        val type = copyEpisodeVideo(bytes.inputStream(), output, bytes.size.toLong()) { percent = it }
        assertEquals("mp4", type)
        assertArrayEquals(bytes, output.toByteArray())
        assertEquals(100, percent)
    }

    @Test
    fun recognizesMatroskaAndWebm() {
        val prefix = byteArrayOf(26, 69, -33, -93)
        assertEquals("mkv", videoContainer(prefix + "matroska".toByteArray()))
        assertEquals("webm", videoContainer(prefix + "webm".toByteArray() + ByteArray(8)))
    }

    @Test
    fun rejectsSharingPagesAndTruncatedFiles() {
        assertThrows(InvalidLocalVideo::class.java) { videoContainer("<html>".toByteArray()) }
        assertThrows(InvalidLocalVideo::class.java) { videoContainer("0000ftypavif".toByteArray()) }
        val bytes = ByteArray(700)
        "ftypisom".toByteArray().copyInto(bytes, 4)
        assertThrows(IOException::class.java) {
            runBlocking { copyEpisodeVideo(bytes.inputStream(), ByteArrayOutputStream(), 900) {} }
        }
    }
}
// ANZ <--
