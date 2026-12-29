package eu.kanade.tachiyomi.ui.player.cast.dlna

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import tachiyomi.i18n.ank.AMR
import tachiyomi.presentation.core.i18n.stringResource

// ANZ -->
@Composable
internal fun TvBackdrop(state: TvState) {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.TopCenter) {
        Text(
            "DLNA · " + state.tv.name + if (state.ready) " · " + timeCode(state.position) else " …",
            color = Color.White,
            modifier = Modifier.padding(top = 64.dp),
        )
    }
}

@Composable
internal fun TvPicker(session: DlnaSession, dismiss: () -> Unit) {
    val remote by session.state.collectAsState()
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dlna", 0) }
    var query by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    var devices by remember { mutableStateOf(listOf<Renderer>()) }
    var searching by remember { mutableStateOf(true) }
    var manual by remember { mutableStateOf(false) }
    var ip by remember { mutableStateOf(prefs.getString("ip", "").orEmpty()) }
    val current = remote
    if (current != null) {
        Text(current.tv.name + " · " + timeCode(current.position))
        current.volume?.let { level ->
            var target by remember(level) { mutableStateOf(level.toFloat()) }
            Text(stringResource(AMR.strings.tv_volume) + " " + target.toInt())
            Slider(
                value = target,
                onValueChange = { target = it },
                onValueChangeFinished = { session.volume(target.toInt()) },
                valueRange = 0f..100f,
            )
        }
        TextButton(onClick = { session.disconnect(); dismiss() }) { Text(stringResource(AMR.strings.tv_disconnect)) }
        return
    }
    LaunchedEffect(attempt) {
        searching = true
        devices = emptyList()
        val target = query
        try {
            runInterruptible(Dispatchers.IO) {
                discover(target) { tv -> devices = devices + tv }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
        } finally {
            searching = false
        }
    }
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 144.dp),
    ) {
        items(devices.size) { index ->
            val tv = devices[index]
            ListItem(
                headlineContent = { Text(tv.name) },
                supportingContent = { Text("DLNA · " + tv.address) },
                modifier = Modifier.clickable {
                    prefs.edit().putString("ip", tv.address).apply()
                    session.connect(tv)
                    dismiss()
                },
            )
        }
    }
    if (devices.isEmpty()) {
        Text(stringResource(if (searching) AMR.strings.tv_search else AMR.strings.tv_missing))
    }
    Row(Modifier.fillMaxWidth()) {
        TextButton(onClick = { manual = true }) { Text(stringResource(AMR.strings.tv_manual)) }
        TextButton(onClick = { query = null; attempt++ }, enabled = !searching) {
            Text(stringResource(AMR.strings.tv_retry))
        }
        val intent = Intent(Settings.ACTION_CAST_SETTINGS)
        if (intent.resolveActivity(context.packageManager) != null) {
            TextButton(onClick = { runCatching { context.startActivity(intent) } }) {
                Text(stringResource(AMR.strings.tv_mirror))
            }
        }
    }
    if (manual) {
        AlertDialog(
            onDismissRequest = { manual = false },
            title = { Text(stringResource(AMR.strings.tv_manual)) },
            text = {
                Column(Modifier.padding(4.dp)) {
                    OutlinedTextField(
                        value = ip,
                        onValueChange = { ip = it.trim().take(15) },
                        singleLine = true,
                        label = { Text("IPv4") },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = privateIp(ip) != null,
                    onClick = { query = ip; attempt++; manual = false },
                ) { Text(stringResource(AMR.strings.tv_find)) }
            },
        )
    }
}
// ANZ <--
