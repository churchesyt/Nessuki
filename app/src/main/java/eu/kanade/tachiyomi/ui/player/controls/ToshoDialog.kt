package eu.kanade.tachiyomi.ui.player.controls

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.util.subtitles.AnimeTosho
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import tachiyomi.i18n.ank.AMR
import tachiyomi.presentation.core.i18n.stringResource
import java.io.File

// ANZ -->
@Composable
internal fun ToshoDialog(
    title: String,
    number: Double,
    initialSeason: Int,
    dismiss: () -> Unit,
    load: (File, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val cache = LocalContext.current.cacheDir
    var query by remember { mutableStateOf(title) }
    var season by remember { mutableStateOf(initialSeason.toString()) }
    var history by remember { mutableStateOf(emptyList<List<AnimeTosho.Link>>()) }
    var rows by remember { mutableStateOf(emptyList<AnimeTosho.Link>()) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun open(link: AnimeTosho.Link?) {
        if (busy || (link == null && query.isBlank())) return
        val selected = season.toIntOrNull() ?: return
        busy = true
        failed = false
        scope.launch {
            try {
                if (link != null && AnimeTosho.isTrack(link)) {
                    load(AnimeTosho.download(cache, link), link.label)
                } else {
                    val next = AnimeTosho.list(query, link, number, selected)
                    history = if (link == null) emptyList() else history + listOf(rows)
                    rows = next
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(Unit) { open(null) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(AMR.strings.tosho_episode, number.toString().removeSuffix(".0"))) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                item {
                    OutlinedTextField(
                        value = season,
                        label = { Text(stringResource(AMR.strings.tosho_season)) },
                        enabled = !busy,
                        singleLine = true,
                        onValueChange = {
                            if (it.isEmpty() || it.toIntOrNull() in 1..99) {
                                season = it
                                rows = emptyList()
                                history = emptyList()
                            }
                        },
                    )
                    Row {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text(stringResource(AMR.strings.tosho_hint)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { open(null) }, enabled = !busy && query.isNotBlank() && season.isNotEmpty()) {
                            Text(stringResource(AMR.strings.tosho_search_button))
                        }
                    }
                    when {
                        busy -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        failed -> Text(stringResource(AMR.strings.tosho_error))
                        rows.isEmpty() && history.isNotEmpty() -> Text(stringResource(AMR.strings.tosho_no_files))
                        rows.isEmpty() -> Text(stringResource(AMR.strings.tosho_empty))
                    }
                }
                items(rows, key = { it.path }) { row ->
                    TextButton(onClick = { open(row) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(row.label)
                    }
                }
            }
        },
        dismissButton = {
            if (history.isNotEmpty()) {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        rows = history.last()
                        history = history.dropLast(1)
                        failed = false
                    },
                ) { Text(stringResource(AMR.strings.tosho_back)) }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(AMR.strings.tosho_close)) } },
    )
}
// ANZ <--
