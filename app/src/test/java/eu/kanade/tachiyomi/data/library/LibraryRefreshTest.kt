package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.ui.anime.refreshLibraryEntry
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.service.SourceManager

// ANZ -->
class LibraryRefreshTest {
    @Test
    fun coldStartWaitsForRegisteredSources() = runTest {
        val ready = MutableStateFlow(false)
        val sources = mockk<SourceManager> { every { isInitialized } returns ready }
        val pending = async { sources.awaitLibrarySources() }
        yield()
        assertFalse(pending.isCompleted)
        ready.value = true
        assertTrue(pending.await())
        assertTrue(sources.awaitLibrarySources())
    }

    @Test
    fun stalledSourceLoaderRequestsRetry() = runTest {
        val sources = mockk<SourceManager> { every { isInitialized } returns MutableStateFlow(false) }
        assertFalse(sources.awaitLibrarySources())
    }

    @Test
    fun successfulRefreshClearsOnlyThatTitleEvenWithNoNewEpisodes() = runTest {
        val errors = mutableSetOf(11L, 12L)
        refreshLibraryEntry(11L, { true }, { true }) { errors.remove(it) }
        assertEquals(setOf(12L), errors)
    }

    @Test
    fun partialFailureNeverClearsThePreviousError() = runTest {
        var contentAttempts = 0
        for ((details, contents) in listOf(false to true, true to false, false to false)) {
            refreshLibraryEntry(11L, { details }, { contentAttempts++; contents }) { error("Deleted on failure") }
        }
        assertEquals(3, contentAttempts)
    }

    @Test
    fun cancelledRefreshPreservesThePreviousError() = runTest {
        val result = runCatching {
            refreshLibraryEntry(11L, { true }, { throw CancellationException() }) { error("Deleted on cancel") }
        }
        assertTrue(result.exceptionOrNull() is CancellationException)
    }
}
// ANZ <--
