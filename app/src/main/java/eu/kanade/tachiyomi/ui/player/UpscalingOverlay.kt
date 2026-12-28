package eu.kanade.tachiyomi.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.tachiyomi.ui.player.settings.DecoderPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import tachiyomi.i18n.MR
import tachiyomi.i18n.ank.AMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPref

// ANZ -->
internal data class PlaybackDiagnostics(
    val area: VideoArea,
    val fps: Double?,
    val hz: Double?,
    val dropped: Int?,
    val decoderDrops: Int?,
    val interpolating: Boolean?,
    val synced: Boolean?,
    val filter: String?,
    val speed: Double?,
    val highRate: Boolean,
    val decoder: String?,
)

@Composable
internal fun UpscalingOverlay(controller: UpscalingController, prefs: DecoderPreferences) {
    val diagnostics by produceState<PlaybackDiagnostics?>(null, controller) {
        while (isActive) {
            value = withContext(Dispatchers.Default) { controller.readDiagnostics() }
            delay(1000)
        }
    }
    val video = diagnostics ?: return
    val stats by controller.stats.collectAsState()
    val enabled by prefs.enableAnime4K().collectPref()
    val engine by prefs.upscaler().collectPref()
    val protect by prefs.protectUpscaling().collectPref()
    val motion by prefs.smoothMotion().collectPref()
    val mode by prefs.anime4kMode().collectPref()
    val quality by prefs.anime4kQuality().collectPref()
    val on = stringResource(AMR.strings.upscale_page_on)
    val off = stringResource(AMR.strings.upscale_page_off)
    val auto = enabled && engine == Upscaler.AUTO.name
    val treatment = when (stats?.treatment) {
        Treatment.C_BALANCED -> "Anime4K C · " + stringResource(MR.strings.anime4k_quality_balanced)
        Treatment.C_FAST -> "Anime4K C · " + stringResource(MR.strings.anime4k_quality_fast)
        Treatment.MANUAL -> "Anime4K " + mode.replace("_PLUS", if (mode == "B_PLUS") "+B" else "+A") + " · " + quality
        Treatment.CAS -> "CAS"
        Treatment.FSR -> "FSR 1.0"
        else -> stringResource(AMR.strings.upscale_none)
    }
    val interpolation = when {
        video.interpolating == true -> on + " · " + (video.filter ?: "—")
        !motion -> off
        (video.speed ?: 1.0) > HIGH_SPEED_THRESHOLD -> stringResource(AMR.strings.upscale_page_speed)
        video.highRate -> stringResource(AMR.strings.upscale_page_rate)
        video.interpolating == false -> off
        else -> "—"
    }
    val sync = when (video.synced) {
        true -> on
        false -> off
        null -> "—"
    }
    val area = video.area
    val title = stringResource(AMR.strings.upscale_title)
    val selected = if (auto) stringResource(AMR.strings.upscale_auto) + " → " else ""
    val drops = stringResource(
        AMR.strings.upscale_page_drops,
        video.decoderDrops?.toString() ?: "—",
        video.dropped?.toString() ?: "—",
    )
    val protection = stringResource(AMR.strings.upscale_page_guard)
    val motionLabel = stringResource(AMR.strings.upscale_page_motion)
    val syncLabel = stringResource(AMR.strings.upscale_page_sync)
    Text(
        text = buildString {
            appendLine("$title · $selected$treatment")
            if (area.valid) {
                appendLine("${area.width}×${area.height} → ${area.outWidth}×${area.outHeight}")
            }
            appendLine("${video.fps.displayRate()} FPS · ${video.hz.displayRate()} Hz · ${video.decoder ?: "—"}")
            appendLine(drops)
            if (auto) appendLine("$protection · ${if (protect) on else off}")
            appendLine("$motionLabel · $interpolation")
            append("$syncLabel · $sync")
        },
        modifier = Modifier.displayCutoutPadding().padding(12.dp)
            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        color = Color.White,
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        lineHeight = 15.sp,
    )
}

private fun Double?.displayRate() = this?.takeIf { it.isFinite() && it > 0 }?.let { "%.1f".format(it) } ?: "—"
// ANZ <--
