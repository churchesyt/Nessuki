package eu.kanade.tachiyomi.ui.player

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// ANZ -->
class UpscalingTest {
    @Test
    fun automaticSelectionFollowsSourceAndViewport() {
        fun choose(w: Int, h: Int) = VideoArea(w, h, 1920, 1080).select(Upscaler.AUTO, false)
        assertEquals(Treatment.C_BALANCED, choose(854, 480))
        assertEquals(Treatment.C_FAST, choose(960, 540))
        assertEquals(Treatment.FSR, choose(1280, 720))
        assertEquals(Treatment.CAS, choose(1920, 1080))
        assertEquals(Treatment.NONE, choose(3840, 2160))
        assertEquals(Treatment.NONE, choose(0, 0))
        assertEquals(Treatment.NONE, VideoArea(1280, 720, 640, 360).select(Upscaler.AUTO, false))
        assertEquals(Treatment.FSR, VideoArea(480, 854, 1080, 1920).select(Upscaler.AUTO, true))
    }

    @Test
    fun manualSettingsStayIndependent() {
        val native = VideoArea(1920, 1080, 1920, 1080)
        assertEquals(Treatment.MANUAL, native.select(Upscaler.ANIME4K, false))
        assertEquals(Treatment.NONE, native.select(Upscaler.ANIME4K, true))
        assertEquals(Treatment.NONE, native.select(Upscaler.FSR, false))
        assertEquals(Treatment.CAS, native.select(Upscaler.CAS, false))
    }

    @Test
    fun sustainedDropsReduceCostAndPauseResetsTheStreak() {
        val guard = DropGuard(Treatment.C_BALANCED)
        listOf(0, 5, 10).forEach { guard.sample(it, true) }
        guard.sample(15, false)
        listOf(30, 33, 36).forEach { guard.sample(it, true) }
        assertEquals(Treatment.C_BALANCED, guard.treatment)
        assertEquals(Treatment.C_FAST, guard.sample(39, true))
        listOf(42, 45, 48).forEach { guard.sample(it, true) }
        assertEquals(Treatment.FSR, guard.treatment)
        listOf(51, 54, 57).forEach { guard.sample(it, true) }
        assertEquals(Treatment.NONE, guard.treatment)
    }
}
// ANZ <--
