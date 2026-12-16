package eu.kanade.tachiyomi.ui.browse.migration.search

import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SourceFilter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

// ANZ -->
class MigrationSearchTest {
    @Test
    fun pinnedFilterExcludesOtherSources() {
        val sources = listOf(1L, 2L, 3L)
        val pinned = setOf("2")
        assertEquals(listOf(2L), sources.filter { SourceFilter.PinnedOnly.includesMigrationSource(it, pinned) })
        assertEquals(sources, sources.filter { SourceFilter.All.includesMigrationSource(it, pinned) })
    }

    @Test
    fun migrationRouteSurvivesAndroidStateSerialization() {
        val route = SourceSearchScreen(42L, 17L, "Bleach")
        val bytes = ByteArrayOutputStream()
        ObjectOutputStream(bytes).use { it.writeObject(route) }
        assertEquals(route, ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).use { it.readObject() })
    }
}
// ANZ <--
