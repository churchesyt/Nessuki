package eu.kanade.tachiyomi.ui.player

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// ANZ -->
class PlayPressTest {
    private fun press(ended: Boolean, changing: Boolean) = buildList {
        handlePlayPress(ended, changing, { add("seek") }, { add("resume") }, { add("toggle") })
    }

    @Test
    fun replaySeeksBeforeResuming() {
        assertEquals(listOf("seek", "resume"), press(true, false))
    }

    @Test
    fun normalPlayAndPauseDoNotSeek() {
        assertEquals(listOf("toggle"), press(false, false))
    }

    @Test
    fun autoplayTransitionIsNotRewound() {
        assertEquals(emptyList<String>(), press(true, true))
    }
}
// ANZ <--
