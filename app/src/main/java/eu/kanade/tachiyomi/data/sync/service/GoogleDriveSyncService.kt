package eu.kanade.tachiyomi.data.sync.service

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import com.google.api.client.http.InputStreamContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.google.api.services.drive.model.File
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.ui.setting.track.GoogleDriveLoginActivity
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import logcat.logcat
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.IOException
import java.io.PipedInputStream
import java.io.PipedOutputStream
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

    private val remoteFileName = "Nessuki_sync.proto.gz"

    private val googleDriveService = GoogleDriveService(context)

    private val protoBuf: ProtoBuf = Injekt.get()

    override suspend fun doSync(syncData: SyncData): Backup? {
        beforeSync()

        try {
            val remoteSData = pullSyncData()

            if (remoteSData != null) {
                // Get local unique device ID
                val localDeviceId = syncPreferences.uniqueDeviceID()
                val lastSyncDeviceId = remoteSData.deviceId

                // Log the device IDs
                logcat(LogPriority.DEBUG, "SyncService") {
                    "Local device ID: $localDeviceId, Last sync device ID: $lastSyncDeviceId"
                }

                // check if the last sync was done by the same device if so overwrite the remote data with the local data
                return if (lastSyncDeviceId == localDeviceId) {
                    pushSyncData(syncData)
                    syncData.backup
                } else {
                    // Merge the local and remote sync data
                    val mergedSyncData = mergeSyncData(syncData, remoteSData)
                    pushSyncData(mergedSyncData)
                    mergedSyncData.backup
                }
            }

            pushSyncData(syncData)
            return syncData.backup
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, "SyncService") { "Error syncing: ${e.message}" }
            return null
        }
    }

    private suspend fun beforeSync() {
        googleDriveService.refreshToken()
    }

    private fun pullSyncData(): SyncData? {
        val drive = googleDriveService.driveService
            ?: throw Exception(context.stringResource(SYMR.strings.google_drive_not_signed_in))

        val fileList = syncFiles(drive)
        if (fileList.isEmpty()) {
            logcat(LogPriority.INFO) { "No files found in Drive" }
            return null
        }

        val gdriveFileId = fileList[0].id
        logcat(LogPriority.DEBUG) { "Google Drive File ID: $gdriveFileId" }

        try {
            drive.files().get(gdriveFileId).executeMediaAsInputStream().use { inputStream ->
                GZIPInputStream(inputStream).use { gzipInputStream ->
                    val byteArray = gzipInputStream.readBytes()
                    val backup = protoBuf.decodeFromByteArray(Backup.serializer(), byteArray)
                    val deviceId = fileList[0].appProperties?.get("deviceId") ?: ""
                    return SyncData(deviceId = deviceId, backup = backup)
                }
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, throwable = e) { "Error downloading file" }
            throw Exception("Failed to download sync data: ${e.message}", e)
        }
    }

    private suspend fun pushSyncData(syncData: SyncData) {
        val drive = googleDriveService.driveService
            ?: throw Exception(context.stringResource(SYMR.strings.google_drive_not_signed_in))

        val fileList = syncFiles(drive)
        val backup = syncData.backup ?: return

        val byteArray = protoBuf.encodeToByteArray(Backup.serializer(), backup)
        if (byteArray.isEmpty()) {
            throw IllegalStateException(context.stringResource(MR.strings.empty_backup_error))
        }

        PipedOutputStream().use { pos ->
            PipedInputStream(pos).use { pis ->
                withIOContext {
                    launch {
                        GZIPOutputStream(pos).use { gzipOutputStream ->
                            gzipOutputStream.write(byteArray)
                        }
                    }

                    val mediaContent = InputStreamContent("application/gzip", pis)

                    if (fileList.isNotEmpty()) {
                        val fileId = fileList[0].id
                        val fileMetadata = File().apply {
                            name = remoteFileName
                            mimeType = "application/gzip"
                            appProperties = mapOf("deviceId" to syncData.deviceId, "nessuki" to "sync")
                        }
                        drive.files().update(fileId, fileMetadata, mediaContent).execute()
                        logcat(LogPriority.DEBUG) {
                            "Updated existing sync data file in Google Drive with file ID: $fileId"
                        }
                    } else {
                        val fileMetadata = File().apply {
                            name = remoteFileName
                            mimeType = "application/gzip"
                            appProperties = mapOf("deviceId" to syncData.deviceId, "nessuki" to "sync")
                        }
                        val uploadedFile = drive.files().create(fileMetadata, mediaContent)
                            .setFields("id")
                            .execute()
                        logcat(LogPriority.DEBUG) {
                            "Created new sync data file in Google Drive with file ID: ${uploadedFile.id}"
                        }
                    }
                }
            }
        }
    }

    private fun syncFiles(drive: Drive): List<File> = drive.files()
        .list()
        .setSpaces("drive")
        .setQ("trashed = false and name = '$remoteFileName' and appProperties has { key='nessuki' and value='sync' }")
        .setOrderBy("modifiedTime desc")
        .setFields("files(id, name, appProperties)")
        .execute()
        .files.orEmpty()

    suspend fun deleteSyncDataFromGoogleDrive(): DeleteSyncDataStatus {
        if (!googleDriveService.isSignedIn()) return DeleteSyncDataStatus.NOT_INITIALIZED
        return withIOContext {
            try {
                googleDriveService.refreshToken()
                val drive = checkNotNull(googleDriveService.driveService)
                val files = syncFiles(drive)

                if (files.isEmpty()) {
                    this@GoogleDriveSyncService
                        .logcat(LogPriority.DEBUG) { "No sync data file found in Drive of Google Drive" }
                    DeleteSyncDataStatus.NO_FILES
                } else {
                    for (file in files) {
                        drive.files().delete(file.id).execute()
                        this@GoogleDriveSyncService.logcat(
                            LogPriority.DEBUG,
                        ) { "Deleted sync data file in Drive of Google Drive with file ID: ${file.id}" }
                    }
                    DeleteSyncDataStatus.SUCCESS
                }
            } catch (e: Exception) {
                this@GoogleDriveSyncService.logcat(LogPriority.ERROR, throwable = e) {
                    "Error occurred while interacting with Google Drive"
                }
                DeleteSyncDataStatus.ERROR
            }
        }
    }
}

class GoogleDriveService(private val context: Context) {
    private val prefs = Injekt.get<SyncPreferences>()
    var driveService: Drive? = null
        private set

    fun isSignedIn() = prefs.driveEmail().get().isNotBlank()

    fun getSignInIntent() = Intent(context, GoogleDriveLoginActivity::class.java)

    fun request() = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(DriveScopes.DRIVE_FILE)))
        .build()

    fun signOut() {
        prefs.driveEmail().delete()
        prefs.googleDriveAccount().delete()
        prefs.googleDriveAccessToken().delete()
        prefs.googleDriveRefreshToken().delete()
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
        driveService = drive
    }
}
// ANZ <--
