package eu.kanade.tachiyomi.ui.player

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.data.anime.EpisodeSubtitleStore
import java.io.File

// ANZ -->
class EpisodeSubtitleStoreTest {
    @Test
    fun restoresLanguageOnlyFilenamesWithoutChangingContents(@TempDir dir: File) {
        val store = EpisodeSubtitleStore(dir)
        val label = "Spanish (Latin America) (es-419)"
        val srt = "\uFEFF1\r\n00:00:02,000 --> 00:00:04,000\r\nHola"
        val saved = store.save(1, 2, label, srt.byteInputStream())
        assertEquals("srt", saved.extension)
        val legacy = saved.resolveSibling(saved.nameWithoutExtension)
        assertTrue(saved.renameTo(legacy))
        val restored = store.tracks(1, 2).single()
        assertEquals(saved, restored)
        assertEquals(srt, restored.readText())
        assertEquals(saved, store.save(1, 2, label, srt.byteInputStream()))
        assertEquals("ass", store.save(1, 3, label, "[Script Info]\n".byteInputStream()).extension)
        assertEquals("vtt", store.save(1, 4, label, "WEBVTT\n".byteInputStream()).extension)
        assertEquals("", store.save(1, 5, label, "unknown".byteInputStream()).extension)
    }

    @Test
    fun restoresPerEpisodeAndRemovesOnlyPrivateCopies(@TempDir dir: File) {
        val root = dir.resolve("subs")
        val original = dir.resolve("original.srt").apply { writeText("Spanish") }
        val store = EpisodeSubtitleStore(root)
        val first = original.inputStream().use { store.save(1, 2, original.name, it) }
        assertEquals(first, store.save(1, 2, "duplicate.ass", "Spanish".byteInputStream()))
        first.setLastModified(1000)
        val last = store.save(1, 2, "../English.ass", "English".byteInputStream())
        store.save(1, 3, "other.srt", "Episode 3".byteInputStream())
        store.save(2, 2, "second.srt", "Anime 2".byteInputStream())

        val reopened = EpisodeSubtitleStore(root)
        assertEquals(listOf(last, first), reopened.tracks(1, 2))
        assertEquals("Episode 3", reopened.tracks(1, 3).single().readText())
        assertEquals(root.resolve("1/2"), last.parentFile)
        reopened.remove(1)
        assertTrue(reopened.tracks(1, 2).isEmpty())
        assertTrue(reopened.tracks(1, 3).isEmpty())
        assertEquals("Anime 2", reopened.tracks(2, 2).single().readText())
        assertEquals("Spanish", original.readText())
    }

    @Test
    fun emptyImportDoesNotReplaceExistingSubtitle(@TempDir dir: File) {
        val store = EpisodeSubtitleStore(dir)
        val good = store.save(1, 2, "file.srt", "Good".byteInputStream())
        val result = runCatching { store.save(1, 2, "file.srt", "".byteInputStream()) }
        assertTrue(result.isFailure)
        assertEquals(listOf(good), store.tracks(1, 2))
        assertEquals(1, good.parentFile!!.listFiles()!!.size)
    }
}
// ANZ <--
