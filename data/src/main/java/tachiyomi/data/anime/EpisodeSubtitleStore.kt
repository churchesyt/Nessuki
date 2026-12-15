package tachiyomi.data.anime

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

// ANZ -->
class EpisodeSubtitleStore(private val root: File) {
    fun tracks(animeId: Long, episodeId: Long): List<File> =
        root.resolve("$animeId/$episodeId").listFiles().orEmpty()
            .filter { it.isFile && !it.name.startsWith(".") && it.length() > 0 }
            .sortedByDescending { it.lastModified() }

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
                return target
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
        const val MAX_BYTES = 32L * 1024 * 1024
    }
}
// ANZ <--
