package eu.kanade.tachiyomi.ui.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import logcat.LogPriority
import logcat.logcat

// ANZ -->
// onCleared runs after viewModelScope cancellation. Native destruction may wait
// for a worker that is still reading from one of the local HTTP servers.
private val releaseScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

internal fun releasePlayerResources(lock: Any, closePlayer: () -> Unit, stopServers: List<() -> Unit>) {
    stopServers.forEach { stop ->
        releaseScope.launch {
            runCatching { stop() }.onFailure { logcat(LogPriority.WARN) { "Player server shutdown failed" } }
        }
    }
    releaseScope.launch {
        runCatching { synchronized(lock) { closePlayer() } }
            .onFailure { logcat(LogPriority.ERROR) { "Native player shutdown failed" } }
    }
}
// ANZ <--
