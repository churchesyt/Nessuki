package eu.kanade.tachiyomi.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.source.model.SAnime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.ank.AMR
import tachiyomi.presentation.core.i18n.stringResource

// ANZ -->
@Composable
internal fun CreateLocalAnimeDialog(
    onDismiss: () -> Unit,
    onCreate: suspend (LocalAnimeDraft) -> Long,
    onCreated: (Long) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var author by rememberSaveable { mutableStateOf("") }
    var artist by rememberSaveable { mutableStateOf("") }
    var genres by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableIntStateOf(SAnime.UNKNOWN) }
    var cover by rememberSaveable { mutableStateOf<Uri?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { cover = it }
    val scope = rememberCoroutineScope()
    var form by rememberSaveable { mutableStateOf(PlanForm()) }
    val plan = remember(form) { form.toPlan() }
    val draft = LocalAnimeDraft(
        title, author, artist, description, genres, status, cover, plan ?: LocalAnimePlan(), form.edits,
    )
    val statuses = mapOf(
        SAnime.UNKNOWN to MR.strings.unknown,
        SAnime.ONGOING to MR.strings.ongoing,
        SAnime.COMPLETED to MR.strings.completed,
        SAnime.LICENSED to MR.strings.licensed,
        SAnime.PUBLISHING_FINISHED to MR.strings.publishing_finished,
        SAnime.CANCELLED to MR.strings.cancelled,
        SAnime.ON_HIATUS to MR.strings.on_hiatus,
        SAnime.UPCOMING to MR.strings.label_upcoming,
    )
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(AMR.strings.create_local_anime)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LocalField(title, stringResource(MR.strings.pref_player_custom_button_title), saving) {
                    title = it
                    error = null
                }
                if (draft.folder.isNotEmpty()) {
                    Text(stringResource(AMR.strings.local_entry_folder, draft.folder), style = MaterialTheme.typography.bodySmall)
                }
                PlanFields(form, saving) { form = it }
                LocalField(author, stringResource(AMR.strings.local_entry_author), saving) { author = it }
                LocalField(artist, stringResource(AMR.strings.local_entry_artist), saving) { artist = it }
                LocalField(genres, stringResource(AMR.strings.local_entry_genres), saving) { genres = it }
                LocalField(description, stringResource(AMR.strings.local_entry_description), saving, false) { description = it }
                Column {
                    TextButton(enabled = !saving, onClick = { expanded = true }) {
                        Text(stringResource(MR.strings.status) + " · " + stringResource(statuses.getValue(status)))
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        statuses.forEach { (value, label) ->
                            DropdownMenuItem(
                                text = { Text(stringResource(label)) },
                                onClick = {
                                    status = value
                                    expanded = false
                                },
                            )
                        }
                    }
                }
                TextButton(
                    enabled = !saving,
                    onClick = {
                        error = null
                        if (cover == null) picker.launch(arrayOf("image/*")) else cover = null
                    },
                ) {
                    val label = if (cover == null) AMR.strings.local_entry_cover else AMR.strings.local_entry_remove_cover
                    Text(stringResource(label))
                }
            }
        },
        confirmButton = {
            Column {
                if (plan == null) {
                    Text(stringResource(AMR.strings.plan_invalid), color = MaterialTheme.colorScheme.error)
                }
                error?.let {
                    val label = if (it is LocalEntryExists) AMR.strings.local_entry_exists else AMR.strings.local_entry_error
                    Text(stringResource(label), color = MaterialTheme.colorScheme.error)
                }
                TextButton(
                    enabled = draft.folder.isNotEmpty() && plan != null && !saving,
                    onClick = {
                        saving = true
                        error = null
                        scope.launch {
                            val id = try {
                                onCreate(draft)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = e
                                saving = false
                                return@launch
                            }
                            onCreated(id)
                        }
                    },
                ) { Text(stringResource(MR.strings.action_create)) }
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
        },
    )
}

@Composable
internal fun LocalField(
    value: String,
    label: String,
    saving: Boolean,
    singleLine: Boolean = true,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        enabled = !saving,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
    )
}
// ANZ <--
