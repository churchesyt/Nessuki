package eu.kanade.tachiyomi.ui.player

import eu.kanade.domain.anime.interactor.effectiveIntroLength
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.anime.model.Anime

// ANZ -->
class IntroLengthTest {
    @Test
    fun restoresSavedLengthOrDefaultAndRespectsExplicitDisable() {
        val anime = Anime.create()
        assertEquals(30, anime.effectiveIntroLength(30))
        assertEquals(30, anime.copy(viewerFlags = 30L).effectiveIntroLength(85))
        assertEquals(0, anime.copy(viewerFlags = Anime.ANIME_INTRO_DISABLE_MASK).effectiveIntroLength(30))
    }
}
// ANZ <--
