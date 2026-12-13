package eu.kanade.tachiyomi.data.download

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// ANZ -->
class FFmpegDiagnosticsTest {
    @Test
    fun ignoresTransportHints() {
        val valid = "-allowed_extensions" to "ALL"
        assertEquals(
            listOf(valid),
            FFmpegDiagnostics.options(listOf("force_mpegts" to "1", "" to "force_mpegts", valid)),
        )
    }

    @Test
    fun protectsCredentialsAndFindsFirstError() {
        val log = "Cookie: sid=secret\r\n[http] HTTP error 403 Forbidden https://test.example/a?token=secret"
        val safe = FFmpegDiagnostics.safe(log)
        assertEquals(false, safe.contains("secret"))
        assertEquals("HTTP error 403 Forbidden https://test.example/a", FFmpegDiagnostics.reason(safe))
    }
}
// ANZ <--
