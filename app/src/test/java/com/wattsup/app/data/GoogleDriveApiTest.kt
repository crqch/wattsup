package com.wattsup.app.data

import com.wattsup.app.domain.BackupCodec
import com.wattsup.app.domain.Workout
import java.time.Instant
import java.time.LocalDate
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GoogleDriveApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: GoogleDriveApi

    private val auth = object : GoogleDriveAuth {
        override suspend fun authorize(): DriveAuthOutcome = DriveAuthOutcome.Authorized("unused")
        override fun resultFromActivity(data: android.content.Intent?): DriveAuthOutcome =
            DriveAuthOutcome.Authorized("unused")
    }

    private fun buildApi(maxBytes: Int = 8_000_000) = GoogleDriveApi(
        driveBaseUrl = server.url("/drive/v3").toString().trimEnd('/'),
        uploadBaseUrl = server.url("/upload/drive/v3").toString().trimEnd('/'),
        maxBackupBytes = maxBytes,
    )

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = buildApi()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun sampleWorkout(): Workout = Workout(
        id = "11111111-1111-4111-8111-111111111111",
        startedAt = 1_700_000_000_000L,
        completedAt = 1_700_000_060_000L,
        localDate = "2026-12-18",
        reps = 28,
        sets = listOf(10, 8, 10),
        durationMs = 92_000L,
        restMs = 28_000L,
    )

    private fun validBackup(): String = BackupCodec.encode(
        trackingSince = LocalDate.of(2026, 12, 13),
        workouts = listOf(sampleWorkout()),
        exportedAt = Instant.parse("2026-12-19T08:30:00Z"),
    )

    private fun response(code: Int, body: String = "") = MockResponse()
        .setResponseCode(code)
        .setHeader("Content-Type", "application/json; charset=utf-8")
        .setBody(body)

    private fun fileJson(
        id: String = "file-123",
        modified: String = "2026-12-19T08:30:00.000Z",
        size: String = "720",
    ) = """{"files":[{"id":"$id","name":"wattsup-backup.json","modifiedTime":"$modified","size":"$size"}]}"""

    private fun savedFileJson(
        id: String = "new-file-1",
        modified: String = "2026-12-19T08:31:00.000Z",
        size: String = "1234",
    ) = """{"id":"$id","name":"wattsup-backup.json","modifiedTime":"$modified","size":"$size"}"""

    @Test
    fun backupCreatesVisibleDriveFileWithResumableUpload() {
        val uploadUrl = server.url("/upload-session/session-1").toString()
        server.enqueue(response(200, """{"files":[]}"""))
        server.enqueue(
            MockResponse().setResponseCode(200).setHeader("Location", uploadUrl),
        )
        server.enqueue(response(200, savedFileJson()))

        val json = validBackup()
        val result = GoogleDriveClient(auth, api).saveBackup("token-123", json)

        val saved = (result as DriveApiResult.Success).value
        assertEquals("new-file-1", saved.id)
        assertEquals(Instant.parse("2026-12-19T08:31:00Z").toEpochMilli(), saved.modifiedAtMs)

        val listRequest = server.takeRequest()
        assertEquals("GET", listRequest.method)
        assertEquals("/drive/v3/files", listRequest.requestUrl?.encodedPath)
        assertEquals("bearer token-123", listRequest.getHeader("Authorization")?.lowercase())
        assertEquals("name = 'wattsup-backup.json' and trashed = false", listRequest.requestUrl?.queryParameter("q"))
        assertEquals("drive", listRequest.requestUrl?.queryParameter("spaces"))
        assertEquals("files(id,name,modifiedTime,size)", listRequest.requestUrl?.queryParameter("fields"))

        val initRequest = server.takeRequest()
        assertEquals("POST", initRequest.method)
        assertEquals("/upload/drive/v3/files", initRequest.requestUrl?.encodedPath)
        assertEquals("resumable", initRequest.requestUrl?.queryParameter("uploadType"))
        assertEquals("bearer token-123", initRequest.getHeader("Authorization")?.lowercase())
        assertEquals("application/json", initRequest.getHeader("X-Upload-Content-Type"))
        assertEquals(json.toByteArray(Charsets.UTF_8).size.toString(), initRequest.getHeader("X-Upload-Content-Length"))
        val initBody = initRequest.body.readUtf8()
        assertTrue(initBody.contains("\"name\":\"wattsup-backup.json\""))
        assertTrue(initBody.contains("\"mimeType\":\"application/json\""))
        assertTrue(initBody.contains("\"parents\":[\"root\"]"))

        val uploadRequest = server.takeRequest()
        assertEquals("PUT", uploadRequest.method)
        assertEquals("/upload-session/session-1", uploadRequest.requestUrl?.encodedPath)
        assertEquals("bearer token-123", uploadRequest.getHeader("Authorization")?.lowercase())
        assertEquals(json, uploadRequest.body.readUtf8())
    }

    @Test
    fun backupUpdatesExistingDriveFileInPlace() {
        val uploadUrl = server.url("/upload-session/session-2").toString()
        server.enqueue(response(200, fileJson(id = "file-123")))
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Location", uploadUrl))
        server.enqueue(response(200, savedFileJson(id = "file-123")))

        val json = validBackup()
        val result = GoogleDriveClient(auth, api).saveBackup("token-123", json)
        assertEquals("file-123", (result as DriveApiResult.Success).value.id)

        server.takeRequest()
        val initRequest = server.takeRequest()
        assertEquals("PATCH", initRequest.method)
        assertEquals("/upload/drive/v3/files/file-123", initRequest.requestUrl?.encodedPath)
        assertEquals("resumable", initRequest.requestUrl?.queryParameter("uploadType"))
        val initBody = initRequest.body.readUtf8()
        assertTrue(initBody.contains("\"name\":\"wattsup-backup.json\""))
        assertTrue(!initBody.contains("parents"))

        val uploadRequest = server.takeRequest()
        assertEquals("PUT", uploadRequest.method)
        assertEquals(json, uploadRequest.body.readUtf8())
    }

    @Test
    fun restoreDownloadsAndDecodesTheBackup() {
        server.enqueue(response(200, fileJson(id = "file-123", modified = "2026-12-19T08:30:00.000Z")))
        server.enqueue(response(200, validBackup()))

        val result = GoogleDriveClient(auth, api).loadBackup("token-123")
        val restore = (result as DriveApiResult.Success).value

        assertEquals("file-123", restore.file.id)
        assertEquals(Instant.parse("2026-12-19T08:30:00Z").toEpochMilli(), restore.file.modifiedAtMs)
        assertEquals(LocalDate.of(2026, 12, 13), restore.effectiveTrackingSince)
        assertEquals(28, restore.totalReps)
        assertEquals(listOf(sampleWorkout()), restore.workouts)

        server.takeRequest()
        val downloadRequest = server.takeRequest()
        assertEquals("GET", downloadRequest.method)
        assertEquals("/drive/v3/files/file-123", downloadRequest.requestUrl?.encodedPath)
        assertEquals("media", downloadRequest.requestUrl?.queryParameter("alt"))
        assertEquals("bearer token-123", downloadRequest.getHeader("Authorization")?.lowercase())
    }

    @Test
    fun restoreReportsMissingOrInvalidBackup() {
        server.enqueue(response(200, """{"files":[]}"""))
        val missing = GoogleDriveClient(auth, api).loadBackup("token-123") as DriveApiResult.Failure
        assertTrue(missing.message.contains("no watts up backup found"))

        server.enqueue(response(200, fileJson()))
        server.enqueue(response(200, "not a watts up backup"))
        val invalid = GoogleDriveClient(auth, api).loadBackup("token-123") as DriveApiResult.Failure
        assertTrue(invalid.message.contains("isn't a valid watts up backup"))
    }

    @Test
    fun unauthorizedResponsesAskTheUserToReconnect() {
        server.enqueue(response(401, """{"error":{"code":401,"message":"invalid token"}}"""))
        val result = GoogleDriveClient(auth, api).loadBackup("expired-token")
        assertTrue(result is DriveApiResult.AuthExpired)
        assertTrue((result as DriveApiResult.AuthExpired).message.contains("sign-in expired"))
    }

    @Test
    fun driveErrorsAreTranslatedToFriendlyMessages() {
        server.enqueue(response(403, """{"error":{"errors":[{"reason":"storageQuotaExceeded"}]}}"""))
        val quota = GoogleDriveClient(auth, api).saveBackup("token", validBackup()) as DriveApiResult.Failure
        assertTrue(quota.message.contains("out of space"))

        server.enqueue(response(429, """{"error":"rate limit"}"""))
        val busy = GoogleDriveClient(auth, api).loadBackup("token") as DriveApiResult.Failure
        assertTrue(busy.message.contains("busy"))

        server.enqueue(response(200, """{"files":[]}"""))
        server.enqueue(MockResponse().setResponseCode(200))
        val noSession = GoogleDriveClient(auth, api).saveBackup("token", validBackup()) as DriveApiResult.Failure
        assertTrue(noSession.message.contains("upload session"))
    }

    @Test
    fun oversizedDownloadIsRejectedBeforeDecode() {
        val tinyApi = buildApi(maxBytes = 100)
        server.enqueue(response(200, fileJson(size = "1000")))
        server.enqueue(response(200, "x".repeat(101)))
        val tooLarge = GoogleDriveClient(auth, tinyApi).loadBackup("token") as DriveApiResult.Failure
        assertTrue(tooLarge.message.contains("too large"))
    }

    @Test
    fun networkFailureIsRetryFriendly() {
        server.shutdown()
        val result = api.findBackup("token")
        assertTrue(result is DriveApiResult.Failure)
        assertTrue((result as DriveApiResult.Failure).message.contains("check your connection"))
    }

    @Test
    fun metadataWithoutModifiedTimeStillRestores() {
        server.enqueue(response(200, """{"files":[{"id":"file-9","name":"wattsup-backup.json"}]}"""))
        server.enqueue(response(200, validBackup()))
        val result = GoogleDriveClient(auth, api).loadBackup("token") as DriveApiResult.Success
        assertNull(result.value.file.modifiedAtMs)
        assertNotNull(result.value.effectiveTrackingSince)
    }
}
