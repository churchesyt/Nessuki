package eu.kanade.tachiyomi.ui.player

import eu.kanade.tachiyomi.ui.player.settings.DecoderPreferences
import eu.kanade.tachiyomi.ui.player.utils.Anime4KManager
import eu.kanade.tachiyomi.ui.player.utils.Anime4KManager.Mode
import eu.kanade.tachiyomi.ui.player.utils.Anime4KManager.Quality
import `is`.xyz.mpv.MPV
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// ANZ -->
internal data class UpscalingStats(
    val area: VideoArea,
    val treatment: Treatment,
    val fps: Double?,
    val dropped: Int?,
)

internal class UpscalingController(
    private val session: MpvSessionController,
    private val prefs: DecoderPreferences,
    private val manager: Anime4KManager,
    private val scope: CoroutineScope,
) {
    val stats = MutableStateFlow<UpscalingStats?>(null)
    private var worker: Job? = null
    @Volatile private var applied: String? = null

    @Synchronized
    fun refresh() {
        worker?.cancel()
        stats.value = null
        val enabled = prefs.enableAnime4K().get()
        if (!enabled && worker == null) return
        worker = scope.launch(Dispatchers.Default) {
            val engine = Upscaler.entries.find { it.name == prefs.upscaler().get() } ?: Upscaler.ANIME4K
            val protect = engine == Upscaler.AUTO && prefs.protectUpscaling().get()
            val gpuNext = prefs.gpuNext().get()
            var previous: VideoArea? = null
            var guard = DropGuard(Treatment.NONE)
            var last: Treatment? = null
            while (isActive) {
                val sample = session.withSession<UpscalingStats?>(null) { mpv ->
                    if (!enabled) {
                        if (isActive) {
                            mpv.setPropertyString("glsl-shaders", "")
                            applied = null
                        }
                        return@withSession null
                    }
                    val area = mpv.videoArea()
                    if (area != previous) {
                        previous = area
                        guard = DropGuard(area.select(engine, gpuNext))
                    }
                    val drops = mpv.getPropertyInt("frame-drop-count")
                    val treatment = if (protect) {
                        guard.sample(drops, mpv.getPropertyBoolean("pause") == false && mpv.getPropertyBoolean("seeking") != true)
                    } else {
                        guard.treatment
                    }
                    UpscalingStats(area, treatment, mpv.getPropertyDouble("estimated-vf-fps"), drops)
                } ?: break
                if (last != sample.treatment) {
                    val chain = shader(sample.treatment)
                    session.withSession(Unit) { mpv ->
                        if (isActive && applied != chain) {
                            mpv.setPropertyString("glsl-shaders", chain)
                            applied = chain
                        }
                    }
                    last = sample.treatment
                }
                if (isActive) stats.value = if (applied.isNullOrBlank()) sample.copy(treatment = Treatment.NONE) else sample
                delay(2000)
            }
        }
    }

    private fun shader(treatment: Treatment): String = when (treatment) {
        Treatment.NONE -> ""
        Treatment.FSR -> manager.mobileShader(true)
        Treatment.CAS -> manager.mobileShader(false)
        Treatment.C_FAST -> manager.getShaderChain(Mode.C, Quality.FAST)
        Treatment.C_BALANCED -> manager.getShaderChain(Mode.C, Quality.BALANCED)
        Treatment.MANUAL -> manager.getShaderChain(
            Mode.entries.find { it.name == prefs.anime4kMode().get() } ?: Mode.OFF,
            Quality.entries.find { it.name == prefs.anime4kQuality().get() } ?: Quality.BALANCED,
        )
    }

    internal fun readDiagnostics(): PlaybackDiagnostics? = session.withSession(null) { mpv ->
        PlaybackDiagnostics(
            area = mpv.videoArea(),
            fps = mpv.getPropertyDouble("estimated-vf-fps")?.takeIf { it > 0 }
                ?: mpv.getPropertyDouble("container-fps"),
            hz = mpv.getPropertyDouble("display-fps")?.takeIf { it > 0 }
                ?: mpv.getPropertyDouble("estimated-display-fps"),
            dropped = mpv.getPropertyInt("frame-drop-count"),
            decoderDrops = mpv.getPropertyInt("decoder-frame-drop-count"),
            interpolating = mpv.getPropertyBoolean("interpolation"),
            synced = mpv.getPropertyBoolean("display-sync-active"),
            filter = mpv.getPropertyString("tscale"),
            speed = mpv.getPropertyDouble("speed"),
            highRate = mpv.isHighRateVideo(),
            decoder = mpv.getPropertyString("hwdec-current"),
        )
    }

    private fun MPV.videoArea(): VideoArea {
        fun dim(key: String) = getPropertyInt("osd-dimensions/$key") ?: 0
        val rotated = (getPropertyInt("video-params/rotate") ?: 0) % 180 != 0
        val width = getPropertyInt("video-params/w") ?: 0
        val height = getPropertyInt("video-params/h") ?: 0
        return VideoArea(
            if (rotated) height else width,
            if (rotated) width else height,
            dim("w") - dim("ml") - dim("mr"),
            dim("h") - dim("mt") - dim("mb"),
        )
    }
}
// ANZ <--
