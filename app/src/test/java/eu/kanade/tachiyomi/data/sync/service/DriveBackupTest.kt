package eu.kanade.tachiyomi.data.sync.service

import com.google.api.client.json.gson.GsonFactory
import com.google.api.client.testing.http.MockHttpTransport
import com.google.api.client.testing.http.MockLowLevelHttpRequest
import com.google.api.client.testing.http.MockLowLevelHttpResponse
import com.google.api.services.drive.Drive
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.data.backup.create.creators.PreferenceBackupCreator
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

// ANZ -->
class DriveBackupTest {
    private val prefix = BuildConfig.APPLICATION_ID + "_2026-12-14_"
    private val parser = ProtoBuf

    private fun snapshot(): ByteArray {
        val backup = Backup(isLegacy = false, backupAnime = listOf(BackupAnime(1L, "/example")))
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { it.write(parser.encodeToByteArray(Backup.serializer(), backup)) }
        return output.toByteArray()
    }

    @Test
    fun selectsNewestIntactNativeSnapshotWithoutRepacking() {
        val valid = snapshot()
        val files = mapOf(
            prefix + "01-00.tachibk" to { error("Older snapshot should not be read") },
            prefix + "02-00.tachibk" to { valid },
            prefix + "03-00.tachibk" to { valid.copyOf(valid.size - 3) },
            prefix + "04-00.tachibk" to { throw IOException() },
            "Nessuki_sync.proto.gz" to { byteArrayOf(1) },
        )
        assertTrue(DriveBackup.newest(files, parser) === valid)
    }

    @Test
    fun refusesInvalidOrUnrelatedFilesAndPropagatesCancellation() {
        assertNull(DriveBackup.newest(emptyMap(), parser))
        val files = mapOf(
            "manual.tachibk" to { snapshot() },
            prefix + "01-00.tachibk" to { byteArrayOf(1, 2) },
            prefix + "02-00.tachibk.tmp" to { snapshot() },
        )
        assertNull(DriveBackup.newest(files, parser))
        assertThrows(CancellationException::class.java) {
            DriveBackup.newest(mapOf(prefix + "01-00.tachibk" to { throw CancellationException() }), parser)
        }
    }

    @Test
    fun onlyAllowlistedTrackerPreferencesBypassPrivateFilter() {
        val store = mockk<PreferenceStore>()
        val keys = setOf("track_token_2", "track_api_key_2", "pref_mangasync_username_2", "pref_mangasync_password_2")
            .map { Preference.privateKey(it) }.toSet()
        every { store.getAll() } returns keys.associateWith { "fixture" } + mapOf(
            Preference.privateKey("other") to "excluded",
            Preference.appStateKey("google_drive_access_token") to "excluded",
            "theme" to "dark",
        )
        val creator = PreferenceBackupCreator(mockk(), store)
        assertEquals(listOf("theme"), creator.createApp(false).map { it.key })
        val prefs = creator.createApp(false, keys)
        assertEquals(keys + "theme", prefs.map { it.key }.toSet())
        val backup = Backup(backupAnime = emptyList(), backupPreferences = prefs)
        val bytes = parser.encodeToByteArray(Backup.serializer(), backup)
        assertEquals(prefs, parser.decodeFromByteArray(Backup.serializer(), bytes).backupPreferences)
    }

    private class FakeDrive(val listing: String, val failUpload: Boolean = false) : MockHttpTransport() {
        val calls = mutableListOf<String>()
        var hiddenListing = listing
        var media = byteArrayOf()
        var metadata = ""
        val content = ByteArrayOutputStream()
        val drive = Drive.Builder(this, GsonFactory.getDefaultInstance(), null).setApplicationName("test").build()

        override fun buildRequest(method: String, url: String) = object : MockLowLevelHttpRequest(url) {
            override fun execute(): MockLowLevelHttpResponse {
                calls.add("$method $url")
                val response = MockLowLevelHttpResponse().setContentType("application/json")
                return when (method) {
                    "GET" -> when {
                        "alt=media" in url -> response.setContentType("application/gzip").setContent(media)
                        "spaces=appDataFolder" in url -> response.setContent(hiddenListing)
                        else -> response.setContent(listing)
                    }
                    "PUT" -> {
                        if (failUpload) throw IOException()
                        streamingContent.writeTo(content)
                        response.setContent("{}")
                    }
                    else -> {
                        metadata = contentAsString
                        response.addHeader("Location", "https://example.invalid/session")
                    }
                }
            }
        }
    }

    @Test
    fun seedsHiddenSyncFromPreviousDriveFileAndKeepsTheWireFormat() {
        val server = FakeDrive("""{"files":[{"id":"previous","appProperties":{"deviceId":"phone"}}]}""")
        server.hiddenListing = """{"files":[]}"""
        server.media = snapshot()
        val files = DriveSyncFiles(server.drive, parser)
        val data = checkNotNull(files.pull())
        assertEquals("phone", data.deviceId)
        assertTrue(server.calls.first().contains("spaces=appDataFolder"))
        assertTrue(server.calls[1].contains("spaces=drive"))
        files.push(data)
        assertTrue(server.metadata.contains("Nessuki_sync.proto.gz"))
        assertTrue(server.metadata.contains("appDataFolder"))
        assertTrue(server.metadata.contains("phone"))
        val decoded = GZIPInputStream(server.content.toByteArray().inputStream()).use { it.readBytes() }
        assertEquals(data.backup, parser.decodeFromByteArray(Backup.serializer(), decoded))
    }

    @Test
    fun hiddenSyncUsesExistingIdWithoutReadingMyDrive() {
        val server = FakeDrive("""{"files":[{"id":"hidden"}]}""")
        server.media = snapshot()
        val files = DriveSyncFiles(server.drive, parser)
        files.push(checkNotNull(files.pull()))
        assertTrue(server.calls.none { "spaces=drive" in it })
        assertTrue(server.calls.any { "/files/hidden" in it && "uploadType" in it })
        assertTrue("parents" !in server.metadata)
    }

    @Test
    fun createsOnceAndUpdatesByIdWithOriginalBytes() {
        val bytes = snapshot()
        val create = FakeDrive("""{"files":[]}""")
        DriveBackup.upload(create.drive, bytes)
        assertTrue(create.calls.first().contains("Nessuki-backup.tachibk"))
        assertTrue(create.calls.first().contains("spaces=drive"))
        assertTrue(create.calls[1].startsWith("POST "))
        assertArrayEquals(bytes, create.content.toByteArray())
        val update = FakeDrive("""{"files":[{"id":"existing","ownedByMe":true,"shared":false}]}""")
        DriveBackup.upload(update.drive, bytes)
        assertTrue(update.calls[1].contains("/files/existing"))
        assertArrayEquals(bytes, update.content.toByteArray())
    }

    @Test
    fun neverDeletesOrRecreatesOnFailureOrWritesSharedFiles() {
        val shared = FakeDrive("""{"files":[{"id":"existing","ownedByMe":true,"shared":true}]}""")
        assertThrows(IllegalStateException::class.java) { DriveBackup.upload(shared.drive, snapshot()) }
        assertEquals(1, shared.calls.size)
        val failed = FakeDrive("""{"files":[{"id":"existing","ownedByMe":true,"shared":false}]}""", true)
        assertThrows(IOException::class.java) { DriveBackup.upload(failed.drive, snapshot()) }
        assertTrue(failed.calls.none { it.startsWith("DELETE ") })
        assertTrue(failed.calls.drop(1).all { it.contains("/files/existing") || it.startsWith("PUT ") })
    }
}
// ANZ <--
