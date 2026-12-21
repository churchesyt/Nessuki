package eu.kanade.tachiyomi.ui.player

// ANZ -->
internal inline fun handlePlayPress(
    ended: Boolean,
    changingEpisode: Boolean,
    rewind: () -> Unit,
    resume: () -> Unit,
    toggle: () -> Unit,
) {
    if (!ended) {
        toggle()
    } else if (!changingEpisode) {
        rewind()
        resume()
    }
}
// ANZ <--
