package tachiyomi.data.anime

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

// ANZ -->
class EpisodeSubtitleStore(private val root: File) {
    @Synchronized
    fun tracks(animeId: Long, episodeId: Long): List<File> =
        root.resolve("$animeId/$episodeId").listFiles().orEmpty()
            .filter { it.isFile && !it.name.startsWith(".") && it.length() > 0 }
            .map { restoreExtension(it) }
            .sortedByDescending { it.lastModified() }

    // Older imports used the language label alone as the filename.
    private fun restoreExtension(file: File): File {
        if (file.extension.isNotEmpty()) return file
        return runCatching {
            val bytes = ByteArray(512)
            val size = file.inputStream().use { it.read(bytes) }
            if (size <= 0) return file
            val prefix = String(bytes, 0, size, Charsets.UTF_8).removePrefix("\uFEFF").trimStart()
            val extension = when {
                prefix.startsWith("[Script Info]", ignoreCase = true) -> "ass"
                prefix.startsWith("WEBVTT") -> "vtt"
                SRT_START.containsMatchIn(prefix) -> "srt"
                else -> return file
            }
            val target = file.resolveSibling(file.name + "." + extension)
            if (!target.exists() && file.renameTo(target)) target else file
        }.getOrDefault(file)
    }

    fun save(animeId: Long, episodeId: Long, name: String, input: InputStream): File {
        val folder = root.resolve("$animeId/$episodeId")
        check(folder.mkdirs() || folder.isDirectory)
        val temp = File.createTempFile(".sub", ".part", folder)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            temp.outputStream().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var size = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    size += count
                    require(size <= MAX_BYTES)
                    output.write(buffer, 0, count)
                    digest.update(buffer, 0, count)
                }
                require(size > 0)
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            val label = name.replace(Regex("""[^\p{L}\p{N} ._()-]"""), "_").takeLast(58).ifBlank { "Subtitle" }
            synchronized(this) {
                val existing = tracks(animeId, episodeId).firstOrNull { it.name.startsWith("$hash-") }
                if (existing != null) {
                    existing.setLastModified(System.currentTimeMillis())
                    return existing
                }
                val target = folder.resolve("$hash-$label")
                check(temp.renameTo(target))
                return restoreExtension(target)
            }
        } finally {
            temp.delete()
        }
    }

    @Synchronized
    fun remove(animeId: Long) {
        root.resolve(animeId.toString()).deleteRecursively()
    }

    private companion object {
        val SRT_START = Regex("""^(?:\d+\s+)?\d+:\d\d:\d\d[,.]\d+\s*-->""")
        const val MAX_BYTES = 32L * 1024 * 1024
    }
}
// ANZ <--
