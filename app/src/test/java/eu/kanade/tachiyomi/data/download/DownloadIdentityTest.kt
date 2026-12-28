package eu.kanade.tachiyomi.data.download

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

// ANZ -->
class DownloadIdentityTest {
    private val folders = listOf("T1 - Episodio 2", "T1 - Episodio 3", "T1 - Episodio 4")

    private fun List<String>.resolve(name: String, number: Double) =
        renamedDownload("Linternas", name, null, number) { it }

    @Test
    fun missingFirstEpisodeNeverBorrowsTheNextFileOrSize() {
        for (remaining in folders.indices) {
            val files = folders.drop(remaining)
            assertNull(files.resolve("T1 - Episodio 1", 1.0))
            assertNull(files.resolve("Episodio 1", 1.0))
        }
        assertEquals(2.0, parseEpisodeNumberFromDir("Linternas", folders.first(), null))
        assertEquals(2.0, parseEpisodeNumberFromDir("Linternas", "Lanterns_S01E02_1080p.mkv", null))
    }

    @Test
    fun deletingMissingEpisodesNeverFallsBackToAnotherFolder() {
        val files = folders.associateByTo(mutableMapOf<String?, String>()) { it }
        repeat(4) {
            val target = exactDownload(sequenceOf("T1 - Episodio 1", "T1 - Episodio 1.mp4"), files)
            files.remove(target)
        }
        assertEquals(folders, files.values.toList())
        assertEquals(folders[1], exactDownload(sequenceOf("T1 - Episodio 3"), files))
    }

    @Test
    fun fallbackRequiresOneCompatibleSeasonAndEpisode() {
        assertEquals(folders.first(), folders.resolve("Season 1 Episode 02", 2.0))
        assertEquals("1x02", listOf("1x02").resolve("T1 - Episodio 2", 2.0))
        assertNull(listOf("1x02").resolve("T1 - Episodio 1", 1.0))
        assertNull(listOf("2x02").resolve("T1 - Episodio 2", 2.0))
        assertNull(folders.resolve("Temporada 2 Capítulo 2", 2.0))
        assertNull(folders.resolve("T1 - Episodio 2", 1.0))
        assertNull((folders + "S01E02").resolve("T1 Episodio 2", 2.0))
        assertNull(listOf("T1 - Episodio 2_abcdef").resolve("T1 Episodio 2", 2.0))
        assertNull(listOf("T1 - Episodio 2_tmp").resolve("T1 Episodio 2", 2.0))
        assertNull(parseEpisodeNumberFromDir("Linternas", "Temporada 1", null))
        assertEquals("Episode 02", listOf("Episode 02").resolve("Episodio 2", 2.0))
    }
}
// ANZ <--
