package eu.kanade.tachiyomi.ui.library

import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryFolder

// ANZ -->
class LibraryCategorySearchTest {
    private val first = Category(1, "A", 0, 0, false)
    private val second = Category(2, "B", 1, 0, false)

    @Test
    fun searchHidesEmptyTabsAndPreservesRepeatedTitlesAcrossCategories() {
        val shared = mockk<LibraryItem>()
        val state = LibraryScreenModel.State(
            library = linkedMapOf(first to listOf(shared), second to listOf(shared)),
            searchQuery = "abc",
        )
        for (page in 0..1) {
            assertEquals(listOf(LibraryDisplayItem.Anime(shared)), state.buildDisplayItemsForPage(page, false))
        }
        val filtered = state.copy(library = linkedMapOf(first to emptyList(), second to listOf(shared)))
        assertEquals(listOf(0, 1), state.visiblePages)
        assertEquals(listOf(1), filtered.visiblePages)
        assertEquals(1, filtered.activePage(0))
        assertEquals(listOf(0, 1), filtered.copy(searchQuery = "").visiblePages)
        assertEquals(0, filtered.copy(searchQuery = null).activePage(0))
        assertTrue(filtered.buildDisplayItemsForPage(0, false).isEmpty())
        assertEquals(listOf(LibraryDisplayItem.Anime(shared)), filtered.buildDisplayItemsForPage(1, false))
    }

    @Test
    fun noMatchesHideAllTabsAndClearingRestoresSavedPosition() {
        val state = LibraryScreenModel.State(
            library = linkedMapOf(first to emptyList(), second to emptyList()),
            searchQuery = "missing",
            searchCategoryId = first.id,
        )
        assertTrue(state.visiblePages.isEmpty())
        assertEquals(-1, state.activePage(1))
        assertEquals(listOf(0, 1), state.copy(searchQuery = " ").visiblePages)
        assertEquals(1, state.copy(searchQuery = null).activePage(1))
    }

    @Test
    fun onlyPositiveDownloadedOrGlobalModeHidesEmptyCategories() {
        assertTrue(includeDownloaded(false, TriState.ENABLED_IS))
        assertTrue(includeDownloaded(true, TriState.ENABLED_NOT))
        assertTrue(includeDownloaded(true, TriState.DISABLED))
        assertTrue(!includeDownloaded(false, TriState.ENABLED_NOT))
        assertTrue(!includeDownloaded(false, TriState.DISABLED))
    }

    @Test
    fun downloadingAndDeletingPreservesOriginalCategoryIndicesAndSavedPage() {
        val video = mockk<LibraryItem>()
        val empty = LibraryScreenModel.State(
            library = linkedMapOf(first to emptyList(), second to emptyList()),
            downloadedOnly = true,
        )
        assertTrue(empty.visiblePages.isEmpty())
        assertEquals(-1, empty.activePage(0))
        val downloaded = empty.copy(library = linkedMapOf(first to emptyList(), second to listOf(video)))
        assertEquals(listOf(1), downloaded.visiblePages)
        assertEquals(1, downloaded.activePage(0))
        val deleted = downloaded.copy(
            library = linkedMapOf(first to listOf(video), second to emptyList()),
            downloadCategoryId = second.id,
        )
        assertEquals(0, deleted.activePage(1))
        val restored = downloaded.copy(downloadedOnly = false)
        assertEquals(listOf(first, second), restored.categories)
        assertEquals(listOf(0, 1), restored.visiblePages)
        assertEquals(0, restored.activePage(0))
        assertEquals(listOf(1), downloaded.copy(searchQuery = "match").visiblePages)
    }

    @Test
    fun collapsedFolderShowsOnlyMatchesInCurrentCategory() {
        val folder = LibraryFolder(7, "Folder", first.id)
        val a = mockk<LibraryItem> { every { libraryAnime.folderId } returns folder.id }
        val b = mockk<LibraryItem> { every { libraryAnime.folderId } returns folder.id }
        val state = LibraryScreenModel.State(
            library = linkedMapOf(first to listOf(a), second to listOf(b)),
            folders = listOf(folder),
            searchQuery = "abc",
        )
        assertEquals(listOf(LibraryDisplayItem.Folder(folder, listOf(b))), state.buildDisplayItemsForPage(1, true))
    }
}
// ANZ <--
