package eu.kanade.tachiyomi.ui.library

import android.content.ContentResolver
import android.net.Uri
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.source.model.SAnime
import eu.kanade.tachiyomi.util.storage.DiskUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import tachiyomi.data.anime.toDomainAnime
import tachiyomi.domain.anime.repository.AnimeRepository
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.source.localanime.LocalAnimeSource
import tachiyomi.source.localanime.image.localCoverName
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.IOException

// ANZ -->
internal data class LocalAnimeDraft(
    val title: String,
    val author: String = "",
    val artist: String = "",
    val description: String = "",
    val genres: String = "",
    val status: Int = SAnime.UNKNOWN,
    val cover: Uri? = null,
    val plan: LocalAnimePlan = LocalAnimePlan(),
    val episodeEdits: Map<Int, LocalEpisodeEdit> = emptyMap(),
) {
    val folder: String
        get() = if (title.trim().trim('.', ' ').isBlank()) "" else DiskUtil.buildValidFilename(title.trim())

    fun toSourceAnime(): SAnime = SAnime.create().also {
        require(folder.isNotBlank())
        it.url = folder
        it.title = title.trim()
        it.author = author.trim().ifEmpty { null }
        it.artist = artist.trim().ifEmpty { null }
        it.description = description.trim().ifEmpty { null }
        it.genre = genres.split(',').map { tag -> tag.trim() }.filter { tag -> tag.isNotBlank() }
            .distinctBy { tag -> tag.lowercase() }.joinToString().ifEmpty { null }
        it.status = status
        it.initialized = true
    }
}

internal class LocalEntryExists : IOException()

internal object LocalAnimeCreator {
    private val lock = Mutex()

    suspend fun create(
        draft: LocalAnimeDraft,
        resolver: ContentResolver,
        source: LocalAnimeSource,
        storage: StorageManager = Injekt.get(),
        repository: AnimeRepository = Injekt.get(),
    ): Long = withContext(Dispatchers.IO) {
        lock.withLock {
            val anime = draft.toSourceAnime()
            val base = checkNotNull(storage.getLocalSourceDirectory())
            if (checkNotNull(base.listFiles()).any { it.name.equals(anime.url, ignoreCase = true) } ||
                repository.getAnimeByUrlAndSourceId(anime.url, source.id) != null
            ) {
                throw LocalEntryExists()
            }
            val directory = checkNotNull(base.createDirectory(anime.url))
            check(directory.name == anime.url && checkNotNull(directory.listFiles()).isEmpty())
            val created = mutableListOf<UniFile>()
            fun newFile(name: String): UniFile {
                val file = checkNotNull(directory.createFile(name))
                created.add(file)
                check(file.name == name)
                return file
            }
            var inserted = false
            try {
                draft.cover?.let { uri ->
                    checkNotNull(resolver.openInputStream(uri)).buffered().use { input ->
                        val file = newFile(input.localCoverName())
                        file.openOutputStream().use { output -> check(input.copyTo(output) > 0) }
                        anime.thumbnail_url = file.uri.toString()
                    }
                }
                source.writeAnimeDetails(newFile("details.json"), anime)
                if (draft.plan != LocalAnimePlan()) {
                    newFile(PLAN_FILE).openOutputStream().bufferedWriter().use {
                        it.write(planJson.encodeToString(draft.plan))
                    }
                }
                if (draft.plan.totalEpisodes > 0) {
                    val episodes = draft.plan.episodeDetails(draft.episodeEdits)
                    newFile("episodes.json").openOutputStream().bufferedWriter().use {
                        it.write(planJson.encodeToString(episodes))
                    }
                }
                val entry = anime.toDomainAnime(source.id).copy(favorite = true, dateAdded = System.currentTimeMillis())
                checkNotNull(repository.insert(entry)).also { inserted = true }
            } finally {
                if (!inserted) {
                    created.asReversed().forEach { it.delete() }
                    if (directory.listFiles()?.isEmpty() == true) directory.delete()
                }
            }
        }
    }
}
// ANZ <--
