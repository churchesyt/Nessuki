package eu.kanade.tachiyomi.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import tachiyomi.i18n.ank.AMR
import tachiyomi.presentation.core.i18n.stringResource

// ANZ -->
@Composable
internal fun PlanFields(form: PlanForm, saving: Boolean, change: (PlanForm) -> Unit) {
    var more by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf("1") }
    val total = form.count.toIntOrNull()?.takeIf { it in 1..MAX_LOCAL_EPISODES } ?: 0
    LocalField(form.count, stringResource(AMR.strings.plan_count), saving) {
        change(form.copy(count = it.trim()))
    }
    if (total > 0) {
        TextButton(enabled = !saving, onClick = { editing = !editing }) {
            Text(stringResource(AMR.strings.plan_customize))
        }
        if (editing) {
            val number = selected.toIntOrNull() ?: 0
            LocalField(selected, stringResource(AMR.strings.plan_select, total), saving) { selected = it.trim() }
            if (number in 1..total) {
                val item = form.edits[number] ?: LocalEpisodeEdit()
                fun update(value: LocalEpisodeEdit) {
                    change(form.copy(edits = form.edits + (number to value)))
                }
                LocalField(item.title, stringResource(AMR.strings.plan_title, number), saving) {
                    update(item.copy(title = it))
                }
                LocalField(item.date, stringResource(AMR.strings.plan_date), saving) {
                    update(item.copy(date = it.trim()))
                }
                if (!validDate(item.date)) {
                    Text(stringResource(AMR.strings.plan_invalid_date), color = MaterialTheme.colorScheme.error)
                }
                Row {
                    TextButton(enabled = !saving && number > 1, onClick = { selected = (number - 1).toString() }) {
                        Text("←")
                    }
                    TextButton(enabled = !saving && number < total, onClick = { selected = (number + 1).toString() }) {
                        Text("→")
                    }
                }
            }
        }
    }
    TextButton(enabled = !saving, onClick = { more = !more }) {
        Text(stringResource(AMR.strings.plan_more))
    }
    if (more) {
        Column {
            TextButton(enabled = !saving, onClick = { choosing = true }) {
                Text(stringResource(AMR.strings.plan_type) + " · " + form.type.ifBlank { "—" })
            }
            DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                listOf("", "TV", "Movie", "OVA", "ONA", "Special").forEach { kind ->
                    DropdownMenuItem(
                        text = { Text(kind.ifBlank { "—" }) },
                        onClick = {
                            change(form.copy(type = kind))
                            choosing = false
                        },
                    )
                }
            }
        }
        LocalField(form.aliases, stringResource(AMR.strings.plan_aliases), saving) { change(form.copy(aliases = it)) }
        LocalField(form.season, stringResource(AMR.strings.plan_season), saving) { change(form.copy(season = it.trim())) }
        LocalField(form.year, stringResource(AMR.strings.plan_year), saving) { change(form.copy(year = it.trim())) }
        LocalField(form.start, stringResource(AMR.strings.plan_start), saving) { change(form.copy(start = it.trim())) }
        LocalField(form.end, stringResource(AMR.strings.plan_end), saving) { change(form.copy(end = it.trim())) }
        LocalField(form.minutes, stringResource(AMR.strings.plan_minutes), saving) { change(form.copy(minutes = it.trim())) }
        LocalField(form.score, stringResource(AMR.strings.plan_score), saving) { change(form.copy(score = it.trim())) }
    }
}
// ANZ <--
