package eu.kanade.tachiyomi.data.sync.service

import android.content.Context
import com.google.api.client.http.ByteArrayContent
import com.google.api.services.drive.Drive
import com.google.api.services.drive.model.File
import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.sync.SyncNotifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import logcat.logcat
import okio.buffer
import okio.gzip
import okio.source
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.storage.service.StorageManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// ANZ -->
internal fun Drive.findFiles(space: String, query: String): List<File> = buildList {
    var token: String? = null
    do {
        val page = files().list()
            .setSpaces(space)
            .setQ("trashed = false and ($query)")
            .setOrderBy("modifiedTime desc")
            .setFields("nextPageToken,incompleteSearch,files(id,name,appProperties,shared,ownedByMe)")
            .setPageToken(token)
            .execute()
        check(page.incompleteSearch != true)
        addAll(page.files.orEmpty())
        token = page.nextPageToken
    } while (!token.isNullOrEmpty())
}

internal object DriveBackup {
    private const val NAME = "Nessuki-backup.${BackupCreator.EXTENSION}"
    private val lock = Mutex()

    // Keep exactly the compressed bytes validated, even if rotation replaces the local file.
    internal fun newest(files: Map<String, () -> ByteArray>, parser: ProtoBuf): ByteArray? {
        val names = files.keys.filter(BackupCreator.FILENAME_REGEX::matches).sortedDescending()
        for (name in names) {
            try {
                val bytes = files.getValue(name)()
                val payload = bytes.inputStream().source().gzip().buffer().use { it.readByteArray() }
                val backup = parser.decodeFromByteArray(Backup.serializer(), payload)
                if (backup.backupAnime.isNotEmpty()) return bytes
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // A newer backup can still be in progress. Try the preceding snapshot.
            }
        }
        return null
    }

    internal fun upload(drive: Drive, bytes: ByteArray) {
        val matches = drive.findFiles(
            "drive",
            "name = '$NAME' or appProperties has { key='nessuki' and value='autobackup' }",
        )
        val existing = matches.firstOrNull { it.appProperties?.get("nessuki") == "autobackup" }
            ?: matches.firstOrNull()
        val metadata = File().apply {
            name = NAME
            mimeType = "application/gzip"
            appProperties = mapOf("nessuki" to "autobackup")
        }
        val content = ByteArrayContent("application/gzip", bytes)
        if (existing == null) {
            drive.files().create(metadata, content).execute()
        } else {
            // The native backup may include tracker credentials. Never publish to a shared file.
            check(existing.ownedByMe == true && existing.shared == false)
            drive.files().update(existing.id, metadata, content).execute()
        }
    }

    suspend fun publish(context: Context, account: String, session: GoogleDriveService? = null) {
        val result = try {
            withIOContext {
                lock.withLock {
                    val directory = Injekt.get<StorageManager>().getAutomaticBackupsDirectory()
                    val files = directory?.listFiles().orEmpty().filter { it.isFile }.associate { file ->
                        file.name.orEmpty() to { file.openInputStream().use { it.readBytes() } }
                    }
                    val bytes = newest(files, Injekt.get()) ?: return@withLock Result.MISSING
                    val service = session ?: GoogleDriveService(context).also { it.refreshToken() }
                    check(account.isNotBlank() && account == service.accountKey)
                    upload(checkNotNull(service.driveService), bytes)
                    Result.UPLOADED
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.FAILED
        }
        if (result != Result.UPLOADED) logcat(LogPriority.WARN) { "Drive autobackup: $result" }
        try {
            SyncNotifier(context).showDriveBackupResult(result)
        } catch (_: Exception) {
            logcat(LogPriority.WARN) { "Drive backup notification unavailable" }
        }
    }

    enum class Result { UPLOADED, MISSING, FAILED }
}
// ANZ <--
