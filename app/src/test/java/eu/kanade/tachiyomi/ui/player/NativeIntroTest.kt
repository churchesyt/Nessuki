package eu.kanade.tachiyomi.ui.player

import eu.kanade.tachiyomi.animesource.model.ChapterType
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// ANZ -->
class NativeIntroTest {
    @Test
    fun recognizesNativeChapterWithoutAnExtensionTag() {
        val chapters = Json.decodeFromString<List<ChapterNode>>(
            """[{"time":12.5,"title":"Intro"},{"time":97.25,"title":"Part A"}]""",
        )
        assertEquals(ChapterType.Opening, chapters.first().chapterType)
        assertEquals(true, chapters.hasNativeIntro())
        assertEquals(97.25f, chapters.introEnd(0))
    }

    @Test
    fun acceptsOpeningVariantsAndRequiresAValidNextChapter() {
        for (title in listOf(" INTRO ", "op", "OP1", "Opening 2", "oPeNiNg")) {
            val intro = ChapterNode(3f, title)
            assertEquals(true, listOf(intro, ChapterNode(90f)).hasNativeIntro())
            assertEquals(false, listOf(intro).hasNativeIntro())
            assertEquals(false, listOf(intro, ChapterNode(3f)).hasNativeIntro())
        }
    }

    @Test
    fun unrelatedOrTaggedChaptersDoNotPreventFallback() {
        val chapters = listOf(
            ChapterNode(0f, "Operation"),
            ChapterNode(4f, "Introduction"),
            ChapterNode(8f, "OP;aniyomi=${ChapterType.Ending.ordinal}"),
            ChapterNode(90f),
        )
        assertEquals(ChapterType.Ending, chapters[2].chapterType)
        assertEquals(false, chapters.hasNativeIntro())
    }

    @Test
    fun avoidsSendingTheWrongEpisodeForSpecials() {
        assertEquals(7, 7f.aniSkipEpisode())
        assertEquals(null, 7.5f.aniSkipEpisode())
        assertEquals(null, (-1f).aniSkipEpisode())
    }
}
// ANZ <--
