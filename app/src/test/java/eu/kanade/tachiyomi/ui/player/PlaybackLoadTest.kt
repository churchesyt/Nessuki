package eu.kanade.tachiyomi.ui.player

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// ANZ -->
class PlaybackLoadTest {
    @Test
    fun highRateThresholdIncludesFractional48AndCropped1080p() {
        assertTrue(isHighRateVideo(47.952, 1920, 1080))
        assertTrue(isHighRateVideo(48.0, 1920, 800))
        assertTrue(isHighRateVideo(60.0, 1080, 1920))
        assertFalse(isHighRateVideo(23.976, 1920, 1080))
        assertFalse(isHighRateVideo(60.0, 1280, 720))
        assertFalse(isHighRateVideo(Double.NaN, 1920, 1080))
    }
}
// ANZ <--
