package eu.kanade.tachiyomi.data.sync.service

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import com.google.api.client.http.ByteArrayContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.google.api.services.drive.model.File
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.ui.setting.track.GoogleDriveLoginActivity
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import logcat.logcat
import okio.ByteString.Companion.encodeUtf8
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.i18n.sy.SYMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

// ANZ -->
class GoogleDriveSyncService(context: Context, json: Json, syncPreferences: SyncPreferences) : SyncService(
    context,
    json,
    syncPreferences,
) {
    constructor(context: Context) : this(
        context,
        Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        },
        Injekt.get<SyncPreferences>(),
    )

    enum class DeleteSyncDataStatus {
        NOT_INITIALIZED,
        NO_FILES,
        SUCCESS,
        ERROR,
    }

    internal val googleDriveService = GoogleDriveService(context)

    override suspend fun doSync(syncData: SyncData): Backup? = withIOContext {
        try {
            googleDriveService.refreshToken()
            val files = DriveSyncFiles(checkNotNull(googleDriveService.driveService), Injekt.get())
            val remote = files.pull()
            val result = if (remote == null || remote.deviceId == syncPreferences.uniqueDeviceID()) {
                syncData
            } else {
                mergeSyncData(syncData, remote)
            }
            files.push(result)
            result.backup
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Drive exceptions can contain request URLs, response bodies or authorization details.
            throw IllegalStateException(context.stringResource(tachiyomi.i18n.ank.AMR.strings.drive_sync_failed))
        }
    }

    suspend fun deleteSyncDataFromGoogleDrive(): DeleteSyncDataStatus {
        if (!googleDriveService.isSignedIn()) return DeleteSyncDataStatus.NOT_INITIALIZED
        return withIOContext {
            try {
                googleDriveService.refreshToken()
                val drive = checkNotNull(googleDriveService.driveService)
                val files = DriveSyncFiles(drive, Injekt.get()).allSyncFiles()
                if (files.isEmpty()) {
                    DeleteSyncDataStatus.NO_FILES
                } else {
                    files.forEach { drive.files().delete(it.id).execute() }
                    DeleteSyncDataStatus.SUCCESS
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                logcat(LogPriority.ERROR) { "Drive sync cleanup failed" }
                DeleteSyncDataStatus.ERROR
            }
        }
    }
}

internal class DriveSyncFiles(private val drive: Drive, private val protoBuf: ProtoBuf) {
    private val remoteFileName = "Nessuki_sync.proto.gz"

    private fun hidden() = drive.findFiles("appDataFolder", "name = '$remoteFileName'")

    private fun previous() = drive.findFiles(
        "drive",
        "name = '$remoteFileName' and appProperties has { key='nessuki' and value='sync' }",
    )

    fun allSyncFiles() = hidden() + previous()

    fun pull(): SyncData? {
        // 0.6.4 stored the sync in My Drive. Only read it to seed a missing hidden file.
        val file = hidden().firstOrNull() ?: previous().firstOrNull() ?: return null
        drive.files().get(file.id).executeMediaAsInputStream().use { input ->
            val bytes = GZIPInputStream(input).use { it.readBytes() }
            val backup = protoBuf.decodeFromByteArray(Backup.serializer(), bytes)
            return SyncData(deviceId = file.appProperties?.get("deviceId").orEmpty(), backup = backup)
        }
    }

    fun push(syncData: SyncData) {
        val bytes = protoBuf.encodeToByteArray(Backup.serializer(), checkNotNull(syncData.backup))
        check(bytes.isNotEmpty())
        val compressed = ByteArrayOutputStream()
        GZIPOutputStream(compressed).use { it.write(bytes) }
        val content = ByteArrayContent("application/gzip", compressed.toByteArray())
        val metadata = File().apply {
            name = remoteFileName
            mimeType = "application/gzip"
            appProperties = mapOf("deviceId" to syncData.deviceId, "nessuki" to "sync")
        }
        val existing = hidden().firstOrNull()
        if (existing == null) {
            metadata.parents = listOf("appDataFolder")
            drive.files().create(metadata, content).execute()
        } else {
            drive.files().update(existing.id, metadata, content).execute()
        }
    }
}

class GoogleDriveService(private val context: Context) {
    private val prefs = Injekt.get<SyncPreferences>()
    var driveService: Drive? = null
        private set

    internal var accountKey = ""
        private set

    fun isSignedIn() = prefs.driveEmail().get().isNotBlank()

    fun getSignInIntent() = Intent(context, GoogleDriveLoginActivity::class.java)

    fun request() = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(DriveScopes.DRIVE_APPDATA), Scope(DriveScopes.DRIVE_FILE)))
        .build()

    fun signOut() {
        prefs.driveEmail().delete()
        prefs.googleDriveAccount().delete()
        prefs.googleDriveAccessToken().delete()
        prefs.googleDriveRefreshToken().delete()
        accountKey = ""
        driveService = null
    }

    internal suspend fun refreshToken() = withIOContext {
        val expected = prefs.driveEmail().get()
        check(expected.isNotBlank()) { context.stringResource(SYMR.strings.google_drive_not_signed_in) }
        val result = Tasks.await(Identity.getAuthorizationClient(context).authorize(request()))
        if (result.hasResolution()) {
            signOut()
            error(context.stringResource(SYMR.strings.google_drive_not_signed_in))
        }
        connect(checkNotNull(result.accessToken), expected)
    }

    internal suspend fun connect(token: String, expected: String? = null) = withIOContext {
        val drive = Drive.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance()) { request ->
            request.headers.authorization = "Bearer $token"
        }.setApplicationName("Nessuki").build()
        val user = drive.about().get().setFields("user(emailAddress,displayName)").execute().user
        val email = checkNotNull(user.emailAddress).also { require(it.isNotBlank()) }
        if (expected != null) {
            check(email == expected && prefs.driveEmail().get() == expected) {
                context.stringResource(SYMR.strings.google_drive_not_signed_in)
            }
        } else {
            signOut()
            prefs.googleDriveAccount().set(user.displayName?.let { "$it ($email)" } ?: email)
            prefs.driveEmail().set(email)
        }
        accountKey = email.encodeUtf8().sha256().hex()
        driveService = drive
    }
}
// ANZ <--
