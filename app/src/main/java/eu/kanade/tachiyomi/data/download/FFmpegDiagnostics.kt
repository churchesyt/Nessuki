package eu.kanade.tachiyomi.data.download

// ANZ -->
internal object FFmpegDiagnostics {
    // Extension hint for a transport stream, never a positional output filename.
    fun options(args: List<Pair<String, String>>) = args.filterNot { (key, value) ->
        key.trim().removePrefix("-").equals("force_mpegts", true) || value.trim().equals("force_mpegts", true)
    }

    private val url = Regex("""(?i)https?://[^\s'"]+""")
    private val header = Regex("""(?im)^(?:[a-z0-9_-]+: )[^\r\n]*""")
    private val credential = Regex("""(?i)(?:cookie|authorization|token|api[-_]key)\s*[:=].*""")
    private val error = Regex("""(?i)invalid|failed|denied|unable|error|not found|no space|forbidden|unauthorized""")

    fun safe(value: String): String = value.replace(url) {
        it.value.substringBefore('?').substringBefore('#').replace(Regex("://[^/]*@"), "://")
    }.replace(header) { it.value.substringBefore(':') + ": ***" }.replace(credential, "***")

    fun reason(stderr: String) = stderr.lineSequence()
        .map { it.substringAfter("] ").trim() }
        .firstOrNull { error.containsMatchIn(it) && !it.startsWith("Error opening output files") }
        ?.take(180)
}
// ANZ <--
