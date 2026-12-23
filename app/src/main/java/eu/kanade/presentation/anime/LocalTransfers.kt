package eu.kanade.presentation.anime

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.work.WorkInfo
import androidx.work.WorkManager
import eu.kanade.tachiyomi.data.download.EXISTS
import eu.kanade.tachiyomi.data.download.LOCAL_ERROR
import eu.kanade.tachiyomi.data.download.LOCAL_PROGRESS
import eu.kanade.tachiyomi.data.download.NOT_VIDEO
import eu.kanade.tachiyomi.data.download.enqueueLocalEpisode
import eu.kanade.tachiyomi.data.download.episodeBaseName
import eu.kanade.tachiyomi.data.download.localTransferTag
import eu.kanade.tachiyomi.data.download.managerIntent
import eu.kanade.tachiyomi.data.download.providerPage
import eu.kanade.tachiyomi.data.download.validEpisodeLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.ank.AMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.localanime.io.LocalAnimeSourceFileSystem
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// ANZ -->
internal data class LocalTransfers(val jobs: Map<Int, WorkInfo>, val select: (Int) -> Unit)

@Composable
internal fun rememberLocalTransfers(animeId: Long, folder: String, title: String, onRefresh: () -> Unit): LocalTransfers {
    val context = LocalContext.current
    val manager = remember { WorkManager.getInstance(context) }
    val flow = remember(animeId) { manager.getWorkInfosByTagFlow(localTransferTag(animeId)) }
    val work by flow.collectAsState(initial = null)
    val jobs = remember(work) {
        work.orEmpty().mapNotNull { info ->
            val tag = info.tags.firstOrNull { it.startsWith("episode:") } ?: return@mapNotNull null
            val (_, number, time) = tag.split(':')
            Triple(number.toInt(), time.toLong(), info)
        }.sortedBy { it.second }.associate { it.first to it.third }
    }
    val refresh by rememberUpdatedState(onRefresh)
    var seen by remember(animeId) { mutableStateOf<Set<String>?>(null) }
    val completed = jobs.values.filter { it.state == WorkInfo.State.SUCCEEDED }.map { it.id.toString() }.toSet()
    LaunchedEffect(completed, work != null) {
        if (work != null) {
            if (seen?.let { (completed - it).isNotEmpty() } == true) refresh()
            seen = completed
        }
    }
    var selected by rememberSaveable(animeId) { mutableIntStateOf(0) }
    val number = selected
    if (number > 0) {
        val job = jobs[number]
        val dismiss = { selected = 0 }
        EpisodeTransferDialog(
            folder,
            number,
            job,
            dismiss,
            onStop = {
                job?.let { manager.cancelWorkById(it.id) }
                dismiss()
            },
            onTransfer = { value, file ->
                enqueueLocalEpisode(context, animeId, folder, title, number, value, file)
                dismiss()
            },
        )
    }
    return LocalTransfers(jobs) { selected = it }
}

@Composable
internal fun transferLabel(job: WorkInfo?): String = when (job?.state) {
    WorkInfo.State.RUNNING -> {
        val percent = job.progress.getInt(LOCAL_PROGRESS, -1)
        stringResource(AMR.strings.local_transfer_running) + if (percent >= 0) " $percent%" else ""
    }
    WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> stringResource(AMR.strings.local_transfer_wait)
    WorkInfo.State.FAILED -> when (job.outputData.getString(LOCAL_ERROR)) {
        NOT_VIDEO -> stringResource(AMR.strings.local_transfer_invalid)
        EXISTS -> stringResource(AMR.strings.local_transfer_exists)
        else -> stringResource(AMR.strings.local_transfer_failed)
    }
    WorkInfo.State.SUCCEEDED -> stringResource(AMR.strings.local_transfer_done)
    else -> stringResource(AMR.strings.plan_pending)
}

@Composable
private fun EpisodeTransferDialog(
    folder: String,
    number: Int,
    job: WorkInfo?,
    dismiss: () -> Unit,
    onStop: () -> Unit,
    onTransfer: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    var link by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var external by remember { mutableStateOf(false) }
    var path by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(folder) {
        path = withContext(Dispatchers.IO) {
            runCatching { Injekt.get<LocalAnimeSourceFileSystem>().getAnimeDirectory(folder)?.filePath }.getOrNull()
        }
    }
    val url = link.trim()
    val valid = validEpisodeLink(url) && url.length <= 4000
    val page = providerPage(url)
    val busy = job?.state?.isFinished == false
    val failed = stringResource(AMR.strings.local_transfer_failed)
    val noApp = stringResource(AMR.strings.local_transfer_missing)
    fun transfer(value: String, file: Boolean) {
        runCatching { onTransfer(value, file) }.onFailure { message = failed }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) transfer(uri.toString(), true)
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(MR.strings.display_mode_episode, number.toString())) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (busy) {
                    Text(transferLabel(job))
                    TextButton(onClick = onStop) { Text(stringResource(AMR.strings.local_transfer_stop)) }
                } else {
                    if (job?.state == WorkInfo.State.FAILED) Text(transferLabel(job))
                    OutlinedTextField(
                        value = link,
                        singleLine = true,
                        onValueChange = {
                            link = it
                            message = null
                            external = false
                        },
                        label = { Text(stringResource(AMR.strings.local_transfer_link)) },
                        isError = link.isNotBlank() && !valid,
                    )
                    if (!page) {
                        TextButton(enabled = valid, onClick = { transfer(url, false) }) {
                            Text(stringResource(AMR.strings.local_transfer_download))
                        }
                    }
                    TextButton(
                        enabled = valid,
                        onClick = {
                            external = runCatching { sendToManager(context, url, number, path) }.isSuccess
                            message = if (external) null else noApp
                        },
                    ) { Text(stringResource(AMR.strings.local_transfer_external)) }
                    TextButton(
                        enabled = valid,
                        onClick = {
                            message = null
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                .onFailure { message = noApp }
                        },
                    ) { Text(stringResource(AMR.strings.local_transfer_open)) }
                    Text(stringResource(if (external) AMR.strings.local_transfer_external_help else AMR.strings.local_transfer_help))
                    TextButton(
                        onClick = {
                            runCatching { picker.launch(arrayOf("video/*", "application/octet-stream")) }
                                .onFailure { message = noApp }
                        },
                    ) {
                        Text(stringResource(AMR.strings.local_transfer_pick))
                    }
                    message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(MR.strings.action_cancel)) } },
    )
}

private fun sendToManager(context: Context, url: String, number: Int, path: String?) {
    val selected = Injekt.get<DownloadPreferences>().externalDownloaderSelection().get()
    val intent = managerIntent(context, url, selected)
    if (intent == null) {
        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
        context.startActivity(Intent.createChooser(share, null))
        return
    }
    if (providerPage(url)) {
        context.startActivity(intent)
        return
    }
    val suffix = Uri.parse(url).lastPathSegment?.substringAfterLast('.')?.lowercase()
        ?.takeIf { it in listOf("mp4", "mkv", "webm", "avi", "mov") } ?: "mp4"
    val filename = "${episodeBaseName(number)}.$suffix"
    if (intent.component?.packageName?.startsWith("com.dv.adm") == true) {
        intent.putExtra("com.dv.get.ACTION_LIST_ADD", "$url<info>$filename")
        if (path != null) intent.putExtra("com.dv.get.ACTION_LIST_PATH", path)
    } else {
        intent.putExtra("extra_filename", filename)
        if (path != null) intent.putExtra("extra_path", path)
    }
    context.startActivity(intent)
}
// ANZ <--
