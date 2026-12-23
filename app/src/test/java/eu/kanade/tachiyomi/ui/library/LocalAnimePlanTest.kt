package eu.kanade.tachiyomi.ui.library

import kotlinx.serialization.encodeToString
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.metadata.tachiyomi.EpisodeDetails
import tachiyomi.domain.episode.service.EpisodeRecognition

// ANZ -->
class LocalAnimePlanTest {
    @Test
    fun numberedFilesReplaceOnlyMatchingRows() {
        assertEquals(listOf(1, 2, 3), pendingNumbers(3, emptyList()))
        val number = EpisodeRecognition.parseEpisodeNumber("Bleach", "Bleach - 002")
        assertEquals(listOf(1, 3), pendingNumbers(3, listOf(number, number, 1.5, 0.0, 4.0)))
        assertTrue(pendingNumbers(3, listOf(1.0, 2.0, 3.0)).isEmpty())
        assertTrue(pendingNumbers(0, emptyList()).isEmpty())
    }

    @Test
    fun episodeFileUsesNativeKeysAndDatesAndKeepsUnnamedSlots() {
        val edits = mapOf(2 to LocalEpisodeEdit("Opening", "2024-02-29"))
        val json = planJson.encodeToString(LocalAnimePlan(3).episodeDetails(edits))
        val rows = planJson.decodeFromString<List<EpisodeDetails>>(json)
        assertEquals(listOf(1f, 2f, 3f), rows.map { it.episode_number })
        assertNull(rows.first().name)
        assertEquals("Opening", rows[1].name)
        assertEquals("2024-02-29T00:00:00", rows[1].date_upload)
        assertNull(rows.last().date_upload)
    }

    @Test
    fun invalidInputsDoNotProduceAPlan() {
        for (invalid in listOf("-1", "1.5", "5001", "abc")) assertNull(PlanForm(count = invalid).toPlan())
        assertNull(PlanForm(start = "2025-02-29").toPlan())
        assertNull(PlanForm(start = "2025-02-10", end = "2024-01-01").toPlan())
        assertNull(PlanForm(score = "NaN").toPlan())
        assertNull(PlanForm(count = "1", edits = mapOf(1 to LocalEpisodeEdit(date = "bad"))).toPlan())
        assertEquals(LocalAnimePlan(), PlanForm().toPlan())
    }

    @Test
    fun extraMetadataSurvivesExternalJsonRoundTrip() {
        val plan = checkNotNull(
            PlanForm("366", "1", "2004", "2004-10-05", "2012-03-27", "24", "9,5", "TV", "A, B, A").toPlan(),
        )
        assertEquals(9.5, plan.score)
        assertEquals(listOf("A", "B"), plan.alternateTitles)
        assertEquals(plan, planJson.decodeFromString<LocalAnimePlan>(planJson.encodeToString(plan)))
    }
}
// ANZ <--
