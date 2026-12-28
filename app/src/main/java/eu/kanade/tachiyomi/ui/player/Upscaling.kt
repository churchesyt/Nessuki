package eu.kanade.tachiyomi.ui.player

// ANZ -->
internal enum class Upscaler { AUTO, ANIME4K, FSR, CAS }

internal enum class Treatment { NONE, MANUAL, C_BALANCED, C_FAST, FSR, CAS }

internal data class VideoArea(val width: Int, val height: Int, val outWidth: Int, val outHeight: Int) {
    val valid get() = minOf(width, height, outWidth, outHeight) > 0
    private val scale get() = minOf(outWidth.toDouble() / width, outHeight.toDouble() / height)

    fun select(engine: Upscaler, gpuNext: Boolean): Treatment {
        if (engine == Upscaler.ANIME4K) return if (gpuNext) Treatment.NONE else Treatment.MANUAL
        if (engine == Upscaler.CAS) return Treatment.CAS
        if (!valid) return Treatment.NONE
        if (engine == Upscaler.FSR) return if (scale > 1.0) Treatment.FSR else Treatment.NONE
        val shortSide = minOf(width, height)
        return when {
            scale < 0.99 || shortSide > 1080 -> Treatment.NONE
            scale <= 1.05 -> Treatment.CAS
            gpuNext || scale <= 1.2 -> Treatment.FSR
            shortSide <= 480 -> Treatment.C_BALANCED
            shortSide <= 540 -> Treatment.C_FAST
            else -> Treatment.FSR
        }
    }
}

internal class DropGuard(initial: Treatment) {
    var treatment = initial
        private set
    private var previous: Int? = null
    private var streak = 0

    fun sample(drops: Int?, playing: Boolean): Treatment {
        val last = previous
        previous = if (playing) drops else null
        streak = if (playing && drops != null && last != null && drops - last >= 3) streak + 1 else 0
        if (streak >= 3) {
            streak = 0
            treatment = when (treatment) {
                Treatment.C_BALANCED -> Treatment.C_FAST
                Treatment.C_FAST -> Treatment.FSR
                else -> Treatment.NONE
            }
        }
        return treatment
    }
}
// ANZ <--
