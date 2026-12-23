package eu.kanade.tachiyomi.ui.library

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.source.localanime.image.isLocalCoverName

// ANZ -->
class LocalAnimeCoverTest {
    @Test
    fun acceptsAllLocalCoverExtensionsIgnoringCase() {
        listOf("jpg", "jpeg", "png", "gif", "avif", "webp", "heic", "heif", "jxl", "bmp", "ico", "wbmp").forEach {
            assertTrue(isLocalCoverName("Cover.${it.uppercase()}"))
        }
    }

    @Test
    fun ignoresEpisodesAndOtherImages() {
        listOf("1.gif", "cover.mp4", "cover.jpg.part", "details.json", "cover").forEach {
            assertFalse(isLocalCoverName(it))
        }
    }
}
// ANZ <--
