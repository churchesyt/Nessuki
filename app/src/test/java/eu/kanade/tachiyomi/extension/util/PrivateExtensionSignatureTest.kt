package eu.kanade.tachiyomi.extension.util

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// ANZ -->
class PrivateExtensionSignatureTest {
    @Test
    fun rejectsMissingOrIncompleteSignatures() {
        assertFalse(matchesInstalledSignatures(null, listOf("a")))
        assertFalse(matchesInstalledSignatures(emptyList(), listOf("a")))
        assertFalse(matchesInstalledSignatures(listOf("a"), emptyList()))
        assertFalse(matchesInstalledSignatures(listOf("a", "b"), listOf("b")))
    }

    @Test
    fun acceptsSameSignerAndSigningHistory() {
        assertTrue(matchesInstalledSignatures(listOf("a"), listOf("a")))
        assertTrue(matchesInstalledSignatures(listOf("a"), listOf("a", "b")))
    }
}
// ANZ <--
