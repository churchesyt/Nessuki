package tachiyomi.source.localanime.image

import android.content.Context
import android.graphics.BitmapFactory
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.source.model.SAnime
import eu.kanade.tachiyomi.util.storage.DiskUtil
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.source.localanime.io.LocalAnimeSourceFileSystem
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream

// ANZ -->
private val coverExtensions = ImageUtil.ImageType.entries.map { it.extension }.toSet() +
    setOf("jpeg", "heic", "bmp", "ico", "wbmp", "jfif")

fun isLocalCoverName(name: String): Boolean =
    name.substringBeforeLast('.').equals("cover", ignoreCase = true) &&
        name.substringAfterLast('.').lowercase() in coverExtensions

fun BufferedInputStream.localCoverName(): String {
    val type = ImageUtil.findImageType(this)
    if (type != null) return "cover.${type.extension}"
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    mark(128 * 1024)
    BitmapFactory.decodeStream(this, null, bounds)
    reset()
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Invalid cover image")
    val suffix = when (bounds.outMimeType) {
        "image/bmp", "image/x-ms-bmp" -> "bmp"
        "image/x-icon", "image/vnd.microsoft.icon" -> "ico"
        "image/vnd.wap.wbmp" -> "wbmp"
        "image/jpeg" -> "jpg"
        else -> bounds.outMimeType?.substringAfterLast('/')?.takeIf { it in coverExtensions }
    } ?: throw IOException("Unsupported cover image")
    return "cover.$suffix"
}
// ANZ <--

actual class LocalAnimeSourceCoverManager(
    private val context: Context,
    private val fileSystem: LocalAnimeSourceFileSystem,
) {

    actual fun find(animeUrl: String): UniFile? {
        val animeDir = fileSystem.getAnimeDirectory(animeUrl) ?: return null
        // ANZ -->
        return animeDir.listFiles()?.firstOrNull { it.isFile && isLocalCoverName(it.name.orEmpty()) }
        // ANZ <--
    }

    actual fun update(anime: SAnime, inputStream: InputStream): UniFile? {
        val directory = fileSystem.getAnimeDirectory(anime.url)
        if (directory == null) {
            inputStream.close()
            return null
        }

        // ANZ -->
        val previous = find(anime.url)
        val targetFile = inputStream.buffered().use { input ->
            val name = input.localCoverName()
            val existing = previous?.takeIf { it.name.equals(name, ignoreCase = true) }
            val file = existing ?: checkNotNull(directory.createFile(name))
            try {
                file.openOutputStream().use { output -> check(input.copyTo(output) > 0) }
            } catch (e: Exception) {
                if (existing == null) file.delete()
                throw e
            }
            if (existing == null) previous?.delete()
            file
        }
        // ANZ <--

        DiskUtil.createNoMediaFile(directory, context)

        anime.thumbnail_url = targetFile.uri.toString()
        return targetFile
    }
}
