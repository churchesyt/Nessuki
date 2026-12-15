package eu.kanade.tachiyomi.ui.player

import eu.kanade.domain.anime.interactor.SetAnimeViewerFlags
import eu.kanade.domain.anime.interactor.effectiveIntroLength
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.anime.model.Anime
import tachiyomi.domain.anime.model.AnimeUpdate
import tachiyomi.domain.anime.repository.AnimeRepository

// ANZ -->
class IntroLengthTest {
    @Test
    fun savedLengthSurvivesFreshReadsAndAiringUpdates() = runTest {
        val repository = mockk<AnimeRepository>()
        var row = Anime.create().copy(id = 42, viewerFlags = Anime.ANIME_INTRO_DISABLE_MASK)
        coEvery { repository.getAnimeById(42) } answers { row }
        coEvery { repository.update(any()) } answers {
            row = row.copy(viewerFlags = firstArg<AnimeUpdate>().viewerFlags!!)
            true
        }
        val flags = SetAnimeViewerFlags(repository)
        flags.awaitSetSkipIntroLength(42, 30)
        flags.awaitSetNextEpisodeAiring(42, 4 to 1700000000L)
        assertEquals(30, repository.getAnimeById(42).effectiveIntroLength(85))
        flags.awaitSetSkipIntroLength(42, 0)
        assertEquals(0, repository.getAnimeById(42).effectiveIntroLength(30))
    }

    @Test
    fun restoresSavedLengthOrDefaultAndRespectsExplicitDisable() {
        val anime = Anime.create()
        assertEquals(30, anime.effectiveIntroLength(30))
        assertEquals(30, anime.copy(viewerFlags = 30L).effectiveIntroLength(85))
        assertEquals(0, anime.copy(viewerFlags = Anime.ANIME_INTRO_DISABLE_MASK).effectiveIntroLength(30))
    }
}
// ANZ <--
