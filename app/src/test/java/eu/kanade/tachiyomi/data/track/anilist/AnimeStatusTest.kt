package eu.kanade.tachiyomi.data.track.anilist

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// ANZ -->
class AnimeStatusTest {
    @Test
    fun publication() {
        listOf("RELEASING", "FINISHED", "CANCELLED", "HIATUS", "NOT_YET_RELEASED")
            .zip(listOf(1, 2, 5, 6, 7)).forEach { (key, code) ->
                assertEquals(code, AnimeStatus.publication(" $key "))
            }
        assertEquals(1, AnimeStatus.publication(" En emisi\u00f3n "))
        assertEquals(2, AnimeStatus.publication("conclu\u00eddo"))
        assertEquals(0, AnimeStatus.publication("CURRENT"))
        assertEquals(0, AnimeStatus.publication(null))
    }

    @Test
    fun personalList() {
        listOf("current", "COMPLETED", "paused", "DROPPED", "planning", "REPEATING")
            .zip(listOf(11L, 2L, 3L, 4L, 15L, 16L)).forEach { (key, code) ->
                assertEquals(code, AnimeStatus.personal(" $key "))
            }
        assertEquals(3L, AnimeStatus.personal("en pausa"))
        assertEquals(null, AnimeStatus.personal("FINISHED"))
    }
}
// ANZ <--
