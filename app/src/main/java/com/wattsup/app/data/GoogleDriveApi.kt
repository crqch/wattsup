package com.wattsup.app.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/** Metadata for the single watts up backup file stored in the user's Google Drive. */
data class DriveBackupFile(
    val id: String,
    val name: String,
    val modifiedAtMs: Long?,
    val sizeBytes: Long?,
)

sealed interface DriveApiResult<out T> {
    data class Success<T>(val value: T) : DriveApiResult<T>
    data class AuthExpired(val message: String) : DriveApiResult<Nothing>
    data class Failure(val message: String) : DriveApiResult<Nothing>
}

/**
 * Minimal blocking Google Drive v3 REST client for the app's visible backup file
 * `wattsup-backup.json`. Auth tokens are passed in by the caller and never stored or logged.
 *
 * Base URLs are constructor parameters so tests can point at a local MockWebServer.
 */
class GoogleDriveApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build(),
    private val driveBaseUrl: String = "https://www.googleapis.com/drive/v3",
    private val uploadBaseUrl: String = "https://www.googleapis.com/upload/drive/v3",
    private val maxBackupBytes: Int = 8_000_000,
) {
    fun findBackup(accessToken: String): DriveApiResult<DriveBackupFile?> {
        val base = apiUrl(driveBaseUrl, "files")
            ?: return DriveApiResult.Failure("google drive isn't configured.")
        val url = base.newBuilder()
            .addQueryParameter("spaces", "drive")
            .addQueryParameter("q", "name = '$BACKUP_FILE_NAME' and trashed = false")
            .addQueryParameter("orderBy", "modifiedTime desc")
            .addQueryParameter("pageSize", "1")
            .addQueryParameter("fields", "files(id,name,modifiedTime,size)")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return apiFailure(response, "couldn't check google drive for a backup")
                val body = response.body?.string().orEmpty()
                val root = parseObject(body)
                    ?: return DriveApiResult.Failure("google drive returned an unexpected response. try again.")
                val files = root["files"] as? JsonArray
                    ?: return DriveApiResult.Failure("google drive returned an unexpected response. try again.")
                val first = files.firstOrNull() as? JsonObject
                    ?: return DriveApiResult.Success(null)
                val file = parseFile(first)
                    ?: return DriveApiResult.Failure("google drive returned an unexpected response. try again.")
                DriveApiResult.Success(file)
            }
        } catch (_: IOException) {
            DriveApiResult.Failure("couldn't reach google drive. check your connection and try again.")
        } catch (_: Exception) {
            DriveApiResult.Failure("couldn't check google drive for a backup. try again.")
        }
    }

    /**
     * Uploads [json] as `wattsup-backup.json` using a resumable upload session. If [existingFileId]
     * is set the existing file is updated in place, otherwise a new visible file is created in
     * My Drive.
     */
    fun uploadBackup(
        accessToken: String,
        json: String,
        existingFileId: String?,
    ): DriveApiResult<DriveBackupFile> {
        val bytes = json.toByteArray(Charsets.UTF_8)
        if (bytes.size > maxBackupBytes) {
            return DriveApiResult.Failure("backup is too large for google drive (${bytes.size} bytes).")
        }
        val base = if (existingFileId.isNullOrBlank()) {
            apiUrl(uploadBaseUrl, "files")
        } else {
            apiUrl(uploadBaseUrl, "files", existingFileId)
        } ?: return DriveApiResult.Failure("google drive isn't configured.")
        val initUrl = base.newBuilder()
            .addQueryParameter("uploadType", "resumable")
            .addQueryParameter("fields", FILE_FIELDS)
            .build()
        val metadata = buildJsonObject {
            put("name", BACKUP_FILE_NAME)
            put("mimeType", JSON_MIME_TYPE)
            if (existingFileId.isNullOrBlank()) {
                put("parents", buildJsonArray { add(JsonPrimitive("root")) })
            }
        }
        val metadataBody = metadata.toString().toRequestBody(JSON_MEDIA_TYPE)
        val initRequestBuilder = Request.Builder()
            .url(initUrl)
            .header("Authorization", "Bearer $accessToken")
            .header("X-Upload-Content-Type", JSON_MIME_TYPE)
            .header("X-Upload-Content-Length", bytes.size.toString())
        val initRequest = if (existingFileId.isNullOrBlank()) {
            initRequestBuilder.post(metadataBody).build()
        } else {
            initRequestBuilder.patch(metadataBody).build()
        }
        return try {
            val uploadUrl = client.newCall(initRequest).execute().use { response ->
                if (!response.isSuccessful) return apiFailure(response, "couldn't start the google drive upload")
                val location = response.header("Location")
                    ?: return DriveApiResult.Failure("google drive didn't provide an upload session. try again.")
                response.request.url.resolve(location)
                    ?: return DriveApiResult.Failure("google drive returned an invalid upload session.")
            }
            val uploadRequest = Request.Builder()
                .url(uploadUrl)
                .header("Authorization", "Bearer $accessToken")
                .put(bytes.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            client.newCall(uploadRequest).execute().use { response ->
                if (!response.isSuccessful) return apiFailure(response, "couldn't upload the backup to google drive")
                val obj = parseObject(response.body?.string().orEmpty())
                    ?: return DriveApiResult.Failure("google drive didn't return the saved file details. try again.")
                val file = parseFile(obj, fallbackId = existingFileId)
                    ?: return DriveApiResult.Failure("google drive didn't return the saved file details. try again.")
                DriveApiResult.Success(file)
            }
        } catch (_: IOException) {
            DriveApiResult.Failure("couldn't reach google drive. check your connection and try again.")
        } catch (_: Exception) {
            DriveApiResult.Failure("couldn't upload the backup to google drive. try again.")
        }
    }

    fun downloadBackup(accessToken: String, fileId: String): DriveApiResult<String> {
        val base = apiUrl(driveBaseUrl, "files", fileId)
            ?: return DriveApiResult.Failure("google drive isn't configured.")
        val url = base.newBuilder().addQueryParameter("alt", "media").build()
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return apiFailure(response, "couldn't download the backup from google drive")
                val length = response.body?.contentLength() ?: -1L
                if (length > maxBackupBytes.toLong()) {
                    return DriveApiResult.Failure("the backup in google drive is too large to import.")
                }
                val stream = response.body?.byteStream()
                    ?: return DriveApiResult.Failure("google drive returned an empty backup.")
                stream.use { input ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8 * 1024)
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > maxBackupBytes) {
                            return DriveApiResult.Failure("the backup in google drive is too large to import.")
                        }
                        output.write(buffer, 0, read)
                    }
                    DriveApiResult.Success(output.toString("UTF-8"))
                }
            }
        } catch (_: IOException) {
            DriveApiResult.Failure("couldn't reach google drive. check your connection and try again.")
        } catch (_: Exception) {
            DriveApiResult.Failure("couldn't download the backup from google drive. try again.")
        }
    }

    private fun apiUrl(base: String, vararg pathSegments: String): HttpUrl? {
        val builder = base.trim().trimEnd('/').toHttpUrlOrNull()?.newBuilder() ?: return null
        pathSegments.forEach { builder.addPathSegment(it) }
        return builder.build()
    }

    private fun parseObject(text: String): JsonObject? =
        runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()

    private fun parseFile(obj: JsonObject, fallbackId: String? = null): DriveBackupFile? {
        val id = (obj["id"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: fallbackId
            ?: return null
        val name = (obj["name"] as? JsonPrimitive)?.contentOrNull ?: BACKUP_FILE_NAME
        val modifiedAtMs = (obj["modifiedTime"] as? JsonPrimitive)?.contentOrNull?.let { raw ->
            runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
        }
        val sizeBytes = (obj["size"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
        return DriveBackupFile(id = id, name = name, modifiedAtMs = modifiedAtMs, sizeBytes = sizeBytes)
    }

    private fun apiFailure(response: Response, fallback: String): DriveApiResult<Nothing> {
        val code = response.code
        if (code == 401) {
            return DriveApiResult.AuthExpired("google sign-in expired. tap again to reconnect to google drive.")
        }
        val body = runCatching { response.body?.string() }.getOrNull().orEmpty()
        val message = when {
            code == 403 && body.contains("storageQuotaExceeded", ignoreCase = true) ->
                "your google drive is out of space. free up space or use export data instead."
            code == 403 ->
                "google drive didn't allow access to the backup. try again or use export data instead."
            code == 404 ->
                "no watts up backup found in google drive."
            code == 429 || code >= 500 ->
                "google drive is busy right now. try again in a bit."
            else -> fallback
        }
        return DriveApiResult.Failure(message)
    }

    companion object {
        const val BACKUP_FILE_NAME = "wattsup-backup.json"
        private const val JSON_MIME_TYPE = "application/json"
        private const val FILE_FIELDS = "id,name,modifiedTime,size"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
