package eu.kanade.tachiyomi.ui.library

import eu.kanade.tachiyomi.source.model.SAnime
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.metadata.tachiyomi.AnimeDetails
import tachiyomi.source.localanime.toLocalDetails

// ANZ -->
class LocalAnimeDraftTest {
    @Test
    fun keepsDisplayTitleAndNormalizesOnlyTheFolder() {
        val entry = LocalAnimeDraft(
            title = "  Serie: Parte 1/2  ",
            author = " Ana ",
            artist = " Estudio ",
            genres = "Drama, acción, , drama",
            status = SAnime.ONGOING,
            description = " Una historia. ",
        ).toSourceAnime()
        assertEquals("Serie: Parte 1/2", entry.title)
        assertEquals("Serie_ Parte 1_2", entry.url)
        assertEquals("Ana", entry.author)
        assertEquals("Estudio", entry.artist)
        assertEquals("Drama, acción", entry.genre)
        assertEquals(SAnime.ONGOING, entry.status)
        assertEquals("Una historia.", entry.description)
        assertTrue(entry.initialized)
    }

    @Test
    fun metadataRoundTripsThroughLocalSourceFormat() {
        val anime = LocalAnimeDraft("Series", "Author", "Studio", "Plot", "Action, Comedy", SAnime.COMPLETED)
            .toSourceAnime()
        val json = Json.encodeToString(AnimeDetails.serializer(), anime.toLocalDetails())
        val details = Json.decodeFromString(AnimeDetails.serializer(), json)
        assertEquals("Series", details.title)
        assertEquals("Author", details.author)
        assertEquals("Studio", details.artist)
        assertEquals("Plot", details.description)
        assertEquals(listOf("Action", "Comedy"), details.genre)
        assertEquals(SAnime.COMPLETED, details.status)
    }

    @Test
    fun rejectsEmptyAndDotPaths() {
        for (title in listOf("", "  ", ".", "..", "...")) {
            assertThrows(IllegalArgumentException::class.java) { LocalAnimeDraft(title).toSourceAnime() }
        }
    }

    @Test
    fun titleIsTheOnlyRequiredField() {
        val entry = LocalAnimeDraft("冬の旅").toSourceAnime()
        assertEquals("冬の旅", entry.url)
        assertNull(entry.author)
        assertNull(entry.artist)
        assertNull(entry.description)
        assertNull(entry.genre)
        assertEquals(SAnime.UNKNOWN, entry.status)
    }
}
// ANZ <--
