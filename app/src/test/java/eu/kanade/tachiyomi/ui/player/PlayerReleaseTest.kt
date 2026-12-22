package eu.kanade.tachiyomi.ui.player

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

// ANZ -->
class PlayerReleaseTest {
    @Test
    fun blockedNativeCloseDoesNotBlockCallerOrServerCleanup() {
        val caller = Thread.currentThread()
        val lock = Any()
        val started = CountDownLatch(1)
        val serverStopped = CountDownLatch(1)
        val finished = CountDownLatch(1)
        releasePlayerResources(
            lock,
            closePlayer = {
                if (Thread.currentThread() !== caller && Thread.holdsLock(lock)) started.countDown()
                if (serverStopped.await(3, TimeUnit.SECONDS)) finished.countDown()
            },
            stopServers = listOf({
                if (started.await(3, TimeUnit.SECONDS)) serverStopped.countDown()
            }),
        )
        assertTrue(finished.await(5, TimeUnit.SECONDS))
    }
}
// ANZ <--
