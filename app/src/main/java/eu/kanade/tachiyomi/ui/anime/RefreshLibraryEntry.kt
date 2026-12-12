package eu.kanade.tachiyomi.ui.anime

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

// ANZ -->
internal suspend fun refreshLibraryEntry(
    animeId: Long,
    details: suspend () -> Boolean,
    contents: suspend () -> Boolean,
    clearError: suspend (Long) -> Unit,
) {
    val detailsUpdated = details()
    // Still try episodes or seasons if metadata failed, but keep the previous error.
    val contentsUpdated = contents()
    currentCoroutineContext().ensureActive()
    if (detailsUpdated && contentsUpdated) clearError(animeId)
}
// ANZ <--
