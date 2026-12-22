package eu.kanade.tachiyomi.ui.player

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// ANZ -->
class PipSkipTest {
    @Test
    fun matchesConfiguredSeekIntervals() {
        for (seconds in listOf(3, 5, 10, 20, 30)) {
            assertEquals(seconds, PipSkip.fromPreference(seconds).seconds)
        }
    }

    @Test
    fun keepsPipUsableWhenDoubleTapIsDisabledOrInvalid() {
        for (seconds in listOf(0, -1, 999)) {
            assertEquals(10, PipSkip.fromPreference(seconds).seconds)
        }
    }
}
// ANZ <--
