package eu.kanade.tachiyomi.data.download

import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.source.localanime.io.LocalAnimeSourceFileSystem
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.InputStream
import java.util.concurrent.TimeUnit

// ANZ -->
internal const val LOCAL_PROGRESS = "percent"
internal const val LOCAL_ERROR = "error"
internal const val LOCAL_NUMBER = "number"
internal const val NOT_VIDEO = "not-video"
internal const val EXISTS = "exists"

internal fun localTransferTag(id: Long) = "local-episode-$id"

internal fun enqueueLocalEpisode(
    context: Context,
    animeId: Long,
    folder: String,
    title: String,
    number: Int,
    input: String,
    fromFile: Boolean,
) {
    val tag = localTransferTag(animeId)
    val request = OneTimeWorkRequestBuilder<LocalEpisodeWorker>()
        .addTag(tag)
        .addTag("$tag-$number")
        .addTag("episode:$number:${System.currentTimeMillis()}")
        .setInputData(
            workDataOf(
                "folder" to folder,
                "title" to title,
                LOCAL_NUMBER to number,
                "input" to if (fromFile) input else input.substringBefore('#'),
                "file" to fromFile,
            ),
        )
    if (!fromFile) {
        val wifiOnly = Injekt.get<DownloadPreferences>().downloadOnlyOverWifi().get()
        val network = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        request.setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
    }
    WorkManager.getInstance(context).enqueueUniqueWork("$tag-$number", ExistingWorkPolicy.KEEP, request.build())
}

class LocalEpisodeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val number = inputData.getInt(LOCAL_NUMBER, 0)

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val notification = applicationContext.notificationBuilder(Notifications.CHANNEL_DOWNLOADER_PROGRESS) {
            setSmallIcon(R.drawable.ic_notification_nessuki)
            setContentTitle(applicationContext.getString(R.string.download_notifier_downloader_title))
            setContentText(episodeBaseName(number))
            setOngoing(true)
            setProgress(0, 0, true)
        }.build()
        return ForegroundInfo(
            id.hashCode(),
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
        )
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            setForegroundSafely()
            val folder = checkNotNull(inputData.getString("folder"))
            val title = checkNotNull(inputData.getString("title"))
            val input = checkNotNull(inputData.getString("input"))
            require(folder.isNotBlank() && folder !in listOf(".", "..") && '/' !in folder && '\\' !in folder)
            val directory = checkNotNull(Injekt.get<LocalAnimeSourceFileSystem>().getAnimeDirectory(folder))
            checkEpisodeMissing(directory, title, number)
            if (inputData.getBoolean("file", false)) {
                val uri = Uri.parse(input)
                require(uri.scheme == "content")
                val resolver = applicationContext.contentResolver
                checkNotNull(resolver.openInputStream(uri)).use { save(directory, title, it, -1) }
            } else {
                require(validEpisodeLink(input) && !providerPage(input))
                val request = Request.Builder().url(input).build()
                client.newCall(request).await().use { response ->
                    if (response.code != 200 || response.header("Content-Type").orEmpty().startsWith("text/", true)) {
                        throw InvalidLocalVideo()
                    }
                    val body = checkNotNull(response.body)
                    save(directory, title, body.byteStream(), body.contentLength())
                }
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: InvalidLocalVideo) {
            Result.failure(workDataOf(LOCAL_ERROR to NOT_VIDEO))
        } catch (_: LocalVideoExists) {
            Result.failure(workDataOf(LOCAL_ERROR to EXISTS))
        } catch (_: Exception) {
            Result.failure(workDataOf(LOCAL_ERROR to "failed"))
        }
    }

    private suspend fun save(directory: UniFile, title: String, input: InputStream, expected: Long) {
        val partName = "nessuki-$id.part"
        val part = directory.findFile(partName) ?: checkNotNull(directory.createFile(partName))
        var saved = false
        try {
            val extension = part.openOutputStream().use { output ->
                copyEpisodeVideo(input, output, expected) { percent ->
                    setProgress(workDataOf(LOCAL_PROGRESS to percent))
                }
            }
            currentCoroutineContext().ensureActive()
            val name = "${episodeBaseName(number)}.$extension"
            checkEpisodeMissing(directory, title, number)
            if (directory.findFile(name) != null) throw LocalVideoExists()
            check(part.renameTo(name))
            saved = true
        } finally {
            if (!saved) part.delete()
        }
    }

    private companion object {
        val client by lazy {
            OkHttpClient.Builder()
                .followSslRedirects(false)
                .readTimeout(45, TimeUnit.SECONDS)
                .build()
        }
    }
}
// ANZ <--
