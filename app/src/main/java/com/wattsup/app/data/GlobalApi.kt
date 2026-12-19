package com.wattsup.app.data

import com.wattsup.app.domain.GlobalSnapshot
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Parsing helpers shared by the SSE stream and the contribution POST response. */
object GlobalJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseSnapshot(element: kotlinx.serialization.json.JsonElement): GlobalSnapshot? {
        val obj = element as? JsonObject ?: return null
        val total = (obj["total"] as? JsonPrimitive)?.longOrNull ?: return null
        val today = (obj["today"] as? JsonPrimitive)?.longOrNull ?: 0L
        val workoutsToday = (obj["workoutsToday"] as? JsonPrimitive)?.longOrNull ?: 0L
        val updatedAt = (obj["updatedAt"] as? JsonPrimitive)?.longOrNull ?: 0L
        return GlobalSnapshot(
            total = total.coerceAtLeast(0L),
            today = today.coerceAtLeast(0L),
            workoutsToday = workoutsToday.coerceAtLeast(0L),
            updatedAt = updatedAt,
        )
    }

    fun parseSnapshotText(text: String): GlobalSnapshot? = runCatching {
        parseSnapshot(json.parseToJsonElement(text))
    }.getOrNull()
}

/** Result of one contribution delivery attempt. */
sealed interface PostResult {
    data class Accepted(
        val snapshot: GlobalSnapshot,
        val duplicate: Boolean,
        val reps: Int,
    ) : PostResult

    /** Transient failure (network, 429, 5xx, misconfigured route): keep the queue row and retry. */
    data class Retry(val reason: String) : PostResult

    /** The server permanently rejected the payload (400/413/415/422): drop the queue row. */
    data class Invalid(val reason: String) : PostResult
}

/**
 * Blocking HTTP client for `POST /api/v1/contributions`. Always called from an IO dispatcher by
 * [GlobalRepository]. Uses only the minimal opt-in payload: install ID, workout ID, rep total and
 * finish timestamp.
 */
class GlobalApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build(),
) {
    fun postContribution(
        baseUrl: String,
        deviceId: String,
        workoutId: String,
        reps: Int,
        completedAtMs: Long,
    ): PostResult {
        val trimmedBase = baseUrl.trim().trimEnd('/')
        if (trimmedBase.isEmpty()) return PostResult.Retry("server URL is not configured")
        return try {
            val payload = buildJsonObject {
                put("deviceId", deviceId)
                put("workoutId", workoutId)
                put("reps", reps)
                put("completedAt", Instant.ofEpochMilli(completedAtMs).toString())
            }
            val request = Request.Builder()
                .url("$trimmedBase/api/v1/contributions")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()
            client.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val obj = runCatching {
                        Json.parseToJsonElement(bodyText) as? JsonObject
                    }.getOrNull()
                    val snapshot = obj?.get("snapshot")?.let { GlobalJson.parseSnapshot(it) }
                    if (obj == null || snapshot == null) {
                        PostResult.Retry("server returned a malformed response")
                    } else {
                        val duplicate = (obj["duplicate"] as? JsonPrimitive)?.booleanOrNull
                            ?: (response.code == 200)
                        val acceptedReps = (obj["reps"] as? JsonPrimitive)?.intOrNull ?: reps
                        PostResult.Accepted(snapshot = snapshot, duplicate = duplicate, reps = acceptedReps)
                    }
                } else {
                    when (response.code) {
                        400, 413, 415, 422 -> PostResult.Invalid("server rejected the contribution (${response.code})")
                        else -> PostResult.Retry("server responded ${response.code}")
                    }
                }
            }
        } catch (error: IOException) {
            PostResult.Retry("network error: ${error.message ?: error.javaClass.simpleName}")
        } catch (error: IllegalArgumentException) {
            PostResult.Retry("invalid server URL")
        } catch (error: Exception) {
            PostResult.Retry("unexpected error: ${error.javaClass.simpleName}")
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
