package eu.kanade.tachiyomi.ui.library

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tachiyomi.core.metadata.tachiyomi.EpisodeDetails
import java.time.LocalDate

// ANZ -->
internal const val MAX_LOCAL_EPISODES = 5000
internal const val PLAN_FILE = "nessuki.json"
internal val planJson = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
}

@Serializable
internal data class LocalAnimePlan(
    val totalEpisodes: Int = 0,
    val season: Int? = null,
    val year: Int? = null,
    val startDate: String = "",
    val endDate: String = "",
    val minutes: Int? = null,
    val score: Double? = null,
    val type: String = "",
    val alternateTitles: List<String> = emptyList(),
) {
    fun episodeDetails(edits: Map<Int, LocalEpisodeEdit>): List<EpisodeDetails> {
        require(totalEpisodes in 0..MAX_LOCAL_EPISODES)
        return (1..totalEpisodes).map { number ->
            val edit = edits[number]
            EpisodeDetails(
                episode_number = number.toFloat(),
                name = edit?.title?.trim()?.takeIf { it.isNotBlank() },
                date_upload = edit?.date?.takeIf { it.isNotBlank() }?.let { "${LocalDate.parse(it)}T00:00:00" },
            )
        }
    }
}

internal data class LocalEpisodeEdit(val title: String = "", val date: String = "") : java.io.Serializable

internal data class PlanForm(
    val count: String = "",
    val season: String = "",
    val year: String = "",
    val start: String = "",
    val end: String = "",
    val minutes: String = "",
    val score: String = "",
    val type: String = "",
    val aliases: String = "",
    val edits: Map<Int, LocalEpisodeEdit> = emptyMap(),
) : java.io.Serializable {
    fun toPlan(): LocalAnimePlan? {
        val total = count.ifBlank { "0" }.toIntOrNull()?.takeIf { it in 0..MAX_LOCAL_EPISODES } ?: return null
        if (season.isNotBlank() && season.toIntOrNull() !in 0..9999) return null
        if (year.isNotBlank() && year.toIntOrNull() !in 1000..9999) return null
        if (minutes.isNotBlank() && minutes.toIntOrNull() !in 1..9999) return null
        val rating = score.replace(',', '.').toDoubleOrNull()
        if (score.isNotBlank() && (rating == null || rating !in 0.0..10.0)) return null
        if (!validDate(start) || !validDate(end) || (start.isNotBlank() && end.isNotBlank() && start > end)) return null
        if (edits.any { (number, edit) -> number in 1..total && !validDate(edit.date) }) return null
        return LocalAnimePlan(
            total, season.toIntOrNull(), year.toIntOrNull(), start, end, minutes.toIntOrNull(), rating, type,
            aliases.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        )
    }
}

internal fun validDate(value: String): Boolean = value.isBlank() ||
    (value.length == 10 && runCatching { LocalDate.parse(value) }.isSuccess)

internal fun pendingNumbers(total: Int, available: List<Double>): List<Int> {
    if (total !in 1..MAX_LOCAL_EPISODES) return emptyList()
    val present = available.toHashSet()
    return (1..total).filterNot { it.toDouble() in present }
}
// ANZ <--
