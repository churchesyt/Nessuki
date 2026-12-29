package eu.kanade.tachiyomi.ui.player.cast.dlna

import android.app.Application
import android.widget.Toast
import eu.kanade.tachiyomi.ui.player.PlayerViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.ank.AMR

// ANZ -->
internal data class TvState(
    val tv: Renderer,
    val position: Int,
    val playing: Boolean = false,
    val ready: Boolean = false,
    val volume: Int? = null,
)

internal class DlnaSession(
    private val app: Application,
    private val vm: PlayerViewModel,
    private val scope: CoroutineScope,
) {
    val state = MutableStateFlow<TvState?>(null)
    private val lock = Mutex()
    private var job: Job? = null
    val active get() = state.value != null

    private fun notifyUser(text: String) {
        scope.launch(Dispatchers.Main) { Toast.makeText(app, text, Toast.LENGTH_LONG).show() }
    }

    fun connect(tv: Renderer) {
        if (active || job?.isCompleted == false) return
        val video = vm.currentVideo.value ?: return notifyUser(app.stringResource(AMR.strings.tv_unsupported))
        val episode = vm.currentEpisode.value ?: return
        val subtitle = vm.externalSubtitleTracks.value.firstOrNull { it.isSelected }?.data?.url
        val start = vm.pos.value ?: 0
        val duration = vm.duration.value ?: 0
        val playing = !vm.isPaused
        vm.pause()
        state.value = TvState(tv, start)
        job = scope.launch(Dispatchers.IO) {
            var server: TvMediaServer? = null
            var sent = false
            var message = AMR.strings.tv_unsupported
            try {
                val media = TvMediaServer(app, tv, video, subtitle)
                server = media
                check(media.supported)
                media.checkSource()
                ensureActive()
                media.start(15000, true)
                ensureActive()
                message = AMR.strings.tv_failure
                val transport = tv.transport
                check(vm.currentEpisode.value === episode && vm.currentVideo.value === video)
                val didl = metadata(episode.name, media.url, media.mime, duration, media.captionUrl)
                try {
                    tv.load(media.url, didl)
                } catch (_: IllegalStateException) {
                    // Older renderers reject optional DIDL metadata.
                    ensureActive()
                    tv.load(media.url, "")
                }
                sent = true
                ensureActive()
                try {
                    tv.play()
                } catch (_: IllegalStateException) {
                    delay(650)
                    tv.play()
                }
                val volume = runCatching {
                    tv.volume?.call("GetVolume", "<Channel>Master</Channel>")?.field("CurrentVolume")?.toIntOrNull()
                }.getOrNull()
                var failures = 0
                var started = false
                var initial = true
                var attempts = 0
                while (isActive && vm.currentEpisode.value === episode && vm.currentVideo.value === video) {
                    delay(if (started) 1500 else 600)
                    try {
                        lock.withLock {
                            val status = transport.call("GetTransportInfo").field("CurrentTransportState")
                            if (status == "STOPPED" || status == "NO_MEDIA_PRESENT") {
                                if (started) return@launch
                                check(++attempts < 12)
                                return@withLock
                            }
                            if (status != "PLAYING" && status != "PAUSED_PLAYBACK") {
                                check(++attempts < 20)
                                return@withLock
                            }
                            attempts = 0
                            val info = transport.call("GetPositionInfo")
                            val current = info.field("TrackURI")
                            if (current.isNotBlank() && current != "NOT_IMPLEMENTED" && current != media.url) return@launch
                            started = true
                            if (initial) {
                                initial = false
                                state.update { it?.copy(ready = true, playing = status == "PLAYING", volume = volume) }
                                if (start > 2) {
                                    delay(350)
                                    if (!tv.seek(start)) notifyUser(app.stringResource(AMR.strings.tv_seek_error))
                                    return@withLock
                                }
                            }
                            val position = parseTime(info.field("RelTime")) ?: parseTime(info.field("AbsTime"))
                            if (vm.currentEpisode.value === episode && vm.currentVideo.value === video) {
                                state.update { it?.copy(position = position ?: it.position, playing = status == "PLAYING") }
                            }
                            failures = 0
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (++failures >= 3) throw e
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notifyUser(app.stringResource(message))
            } finally {
                withContext(NonCancellable) {
                    val previous = state.value
                    val expected = server?.url
                    runCatching { server?.stop() }
                    lock.withLock {
                        if (sent) runCatching {
                            val current = tv.transport.call("GetPositionInfo").field("TrackURI")
                            if (current == expected) tv.transport.call("Stop")
                        }
                        withContext(Dispatchers.Main) {
                            state.value = null
                            if (vm.currentEpisode.value === episode && vm.currentVideo.value === video && previous != null) {
                                vm.seekTo(previous.position)
                                if (playing && !previous.ready) vm.unpause()
                            }
                        }
                    }
                }
            }
        }
    }

    fun disconnect() = job?.cancel()

    private fun command(block: (TvState) -> Unit) {
        val owner = job ?: return
        scope.launch(Dispatchers.IO) {
            lock.withLock {
                val current = state.value ?: return@withLock
                if (!current.ready || owner !== job || !owner.isActive) return@withLock
                try {
                    block(current)
                } catch (_: Exception) {
                    notifyUser(app.stringResource(AMR.strings.tv_failure))
                }
            }
        }
    }

    fun toggle() = command {
        if (it.playing) it.tv.transport.call("Pause") else it.tv.play()
        state.value = it.copy(playing = !it.playing)
    }

    fun seek(target: Int) = command {
        val position = target.coerceIn(0, (vm.duration.value ?: Int.MAX_VALUE).coerceAtLeast(0))
        val tv = it.tv
        var success = tv.seek(position)
        if (!success && !it.playing && "Seek" in tv.transport.actions) {
            tv.play()
            try {
                Thread.sleep(450)
                success = tv.seek(position)
            } finally {
                tv.transport.call("Pause")
            }
        }
        if (success) state.value = it.copy(position = position) else notifyUser(app.stringResource(AMR.strings.tv_seek_error))
    }

    fun volume(value: Int, relative: Boolean = false) = command {
        val current = it.volume ?: return@command
        val level = (if (relative) current + value else value).coerceIn(0, 100)
        it.tv.volume?.call("SetVolume", "<Channel>Master</Channel><DesiredVolume>$level</DesiredVolume>")
        state.value = it.copy(volume = level)
    }
}
// ANZ <--
