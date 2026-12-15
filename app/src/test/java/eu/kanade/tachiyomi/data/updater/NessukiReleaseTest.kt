package eu.kanade.tachiyomi.data.updater

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.release.interactor.isNewVersion
import tachiyomi.domain.release.model.Release

// ANZ -->
class NessukiReleaseTest {
    @Test
    fun comparesVersionsWithoutBuildNumbers() {
        assertFalse(isNewVersion("0.7.0-5030", "nessuki-v0.6.5-9"))
        assertFalse(isNewVersion("0.7.0", "nessuki-v0.7.0-11"))
        assertTrue(isNewVersion("0.6.5", "nessuki-v0.7.0-10"))
        assertFalse(isNewVersion("0.7.0", "bad-tag"))
    }

    @Test
    fun selectsExactArchitectureBeforeUniversal() {
        val assets = listOf("SHA256SUMS.txt", "a-x86_64-release.apk", "a-universal-release.apk", "a-x86-release.apk")
        val release = Release("v1", "", "", assets)
        assertEquals(assets[3], release.selectApk(listOf("x86")))
        assertEquals(assets[2], release.selectApk(listOf("arm64-v8a")))
    }
}
// ANZ <--
