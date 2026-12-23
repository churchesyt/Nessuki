package eu.kanade.presentation.anime

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.anime.AnimeScreenModel
import eu.kanade.tachiyomi.ui.library.LocalAnimePlan
import eu.kanade.tachiyomi.ui.library.PLAN_FILE
import eu.kanade.tachiyomi.ui.library.pendingNumbers
import eu.kanade.tachiyomi.ui.library.planJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.core.metadata.tachiyomi.EpisodeDetails
import tachiyomi.i18n.MR
import tachiyomi.i18n.ank.AMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.localanime.io.LocalAnimeSourceFileSystem
import tachiyomi.source.localanime.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// ANZ -->
internal data class LocalPlanDisplay(
    val folder: String,
    val plan: LocalAnimePlan,
    val overrides: Map<Int, EpisodeDetails>,
    val pending: List<Int> = emptyList(),
    val transfers: LocalTransfers? = null,
)

@Composable
internal fun rememberLocalPlan(state: AnimeScreenModel.State.Success, onRefresh: () -> Unit): LocalPlanDisplay? {
    if (!state.anime.isLocal()) return null
    val folder = state.anime.url
    val loaded by produceState<LocalPlanDisplay?>(null, folder, state.isRefreshingData) {
        if (state.isRefreshingData) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val directory = Injekt.get<LocalAnimeSourceFileSystem>().getAnimeDirectory(folder)
                    ?: return@runCatching null
                val file = directory.findFile(PLAN_FILE) ?: return@runCatching null
                val plan = file.openInputStream().bufferedReader().use { planJson.decodeFromString<LocalAnimePlan>(it.readText()) }
                val overrides = runCatching {
                    directory.findFile("episodes.json")?.openInputStream()?.bufferedReader()?.use {
                        planJson.decodeFromString<List<EpisodeDetails>>(it.readText()).associateBy { item -> item.episode_number.toInt() }
                    }
                }.getOrNull()
                LocalPlanDisplay(folder, plan, overrides.orEmpty())
            }.getOrNull()
        }
    }
    val display = loaded?.takeIf { it.folder == folder } ?: return null
    val transfers = rememberLocalTransfers(state.anime.id, folder, state.anime.title, onRefresh)
    return remember(display, state.episodes) {
        display.copy(pending = pendingNumbers(display.plan.totalEpisodes, state.episodes.map { it.episode.episodeNumber }))
    }.copy(transfers = transfers)
}

@Composable
internal fun LocalPlanSummary(display: LocalPlanDisplay?) {
    if (display == null) return
    val plan = display.plan
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        val info = listOfNotNull(
            plan.type.takeIf { it.isNotBlank() },
            plan.season?.let { stringResource(AMR.strings.plan_season) + " " + it },
            plan.year?.toString(),
            plan.minutes?.let { stringResource(AMR.strings.plan_duration, it) },
            plan.score?.let { "★ $it/10" },
        )
        if (info.isNotEmpty()) Text(info.joinToString(" · "), style = MaterialTheme.typography.titleSmall)
        if (plan.alternateTitles.isNotEmpty()) Text(plan.alternateTitles.joinToString(" · "))
        if (plan.startDate.isNotEmpty()) Text(stringResource(AMR.strings.plan_started, plan.startDate))
        if (plan.endDate.isNotEmpty()) Text(stringResource(AMR.strings.plan_ended, plan.endDate))
        if (plan.totalEpisodes > 0) {
            Text(
                stringResource(AMR.strings.plan_available, plan.totalEpisodes - display.pending.size, plan.totalEpisodes),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        if (display.pending.isNotEmpty()) {
            Text(stringResource(AMR.strings.plan_help, display.folder), style = MaterialTheme.typography.bodySmall)
        }
    }
}

internal fun LazyListScope.localPlanItems(display: LocalPlanDisplay?) {
    if (display == null) return
    items(display.pending, key = { "local-pending-$it" }) { number ->
        val entry = display.overrides[number]
        val transfers = display.transfers
        ListItem(
            modifier = Modifier.clickable { transfers?.select?.invoke(number) },
            headlineContent = {
                val label = stringResource(MR.strings.display_mode_episode, number.toString())
                Text(listOfNotNull(label, entry?.name).joinToString(" · "))
            },
            supportingContent = {
                val pending = transferLabel(transfers?.jobs?.get(number))
                Text(listOfNotNull(pending, entry?.date_upload?.substringBefore('T')).joinToString(" · "))
            },
        )
    }
}
// ANZ <--
