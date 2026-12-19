package com.wattsup.app.data

import com.wattsup.app.domain.GlobalSnapshot
import java.net.ServerSocket
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer

/**
 * Pure JVM contract tests for the opt-in contribution client using MockWebServer: verifies the
 * exact minimal payload, response classification and snapshot parsing without touching Android.
 */
class GlobalApiTest {

    private data class CapturedRequest(
        val method: String,
        val path: String,
        val contentType: String?,
        val body: String,
    )

    private lateinit var server: MockWebServer

    private val baseUrl: String get() = server.url("/").toString().trimEnd('/')

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(status: Int, body: String) {
        server.enqueue(
            MockResponse()
                .setResponseCode(status)
                .setHeader("Content-Type", "application/json; charset=utf-8")
                .setBody(body),
        )
    }

    private fun takeRequest(): CapturedRequest {
        val request = server.takeRequest()
        return CapturedRequest(
            method = request.method.orEmpty(),
            path = request.path.orEmpty(),
            contentType = request.getHeader("Content-Type"),
            body = request.body.readUtf8(),
        )
    }

    private fun acceptedBody(
        total: Long = 977,
        today: Long = 120,
        workoutsToday: Long = 4,
        updatedAt: Long = 123_456,
        duplicate: Boolean = false,
    ): String = """
        {"accepted":true,"duplicate":$duplicate,"reps":28,
         "snapshot":{"total":$total,"today":$today,"workoutsToday":$workoutsToday,"updatedAt":$updatedAt}}
    """.trimIndent()

    @Test
    fun acceptedContributionSendsOnlyTheMinimalOptInPayload() {
        enqueue(201, acceptedBody())
        val completedAt = Instant.parse("2026-12-18T16:17:00Z").toEpochMilli()

        val result = GlobalApi().postContribution(
            baseUrl = "$baseUrl/", // trailing slash is normalised
            deviceId = "11111111-1111-4111-8111-111111111111",
            workoutId = "22222222-2222-4222-8222-222222222222",
            reps = 28,
            completedAtMs = completedAt,
        )

        assertTrue(result is PostResult.Accepted)
        result as PostResult.Accepted
        assertFalse(result.duplicate)
        assertEquals(28, result.reps)
        assertEquals(GlobalSnapshot(977, 120, 4, 123_456), result.snapshot)

        val request = takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/contributions", request.path)
        assertTrue(request.contentType.orEmpty().startsWith("application/json"))
        val payload = Json.parseToJsonElement(request.body) as JsonObject
        assertEquals(setOf("deviceId", "workoutId", "reps", "completedAt"), payload.keys)
        assertEquals("11111111-1111-4111-8111-111111111111", payload["deviceId"]!!.jsonPrimitive.content)
        assertEquals("22222222-2222-4222-8222-222222222222", payload["workoutId"]!!.jsonPrimitive.content)
        assertEquals(28, payload["reps"]!!.jsonPrimitive.int)
        assertEquals("2026-12-18T16:17:00Z", payload["completedAt"]!!.jsonPrimitive.content)
    }

    @Test
    fun duplicateAcknowledgementIsAcceptedWithDuplicateFlag() {
        enqueue(200, acceptedBody(total = 977, duplicate = true))
        val result = GlobalApi().postContribution(baseUrl, "device", "workout", 28, 0L)
        assertTrue(result is PostResult.Accepted)
        result as PostResult.Accepted
        assertTrue(result.duplicate)
        assertEquals(28, result.reps)
        assertEquals(977L, result.snapshot.total)
        takeRequest()
    }

    @Test
    fun permanentClientErrorsAreInvalidWhileRetryableStatusesKeepTheQueueRow() {
        val api = GlobalApi()
        for (status in listOf(400, 413, 415, 422)) {
            enqueue(status, """{"error":"invalid_request"}""")
            val result = api.postContribution(baseUrl, "device", "workout-$status", 28, 0L)
            assertTrue("status $status should be Invalid", result is PostResult.Invalid)
        }
        for (status in listOf(401, 403, 404, 429, 500, 502, 503)) {
            enqueue(status, """{"error":"whatever"}""")
            val result = api.postContribution(baseUrl, "device", "workout-$status", 28, 0L)
            assertTrue("status $status should be Retry", result is PostResult.Retry)
        }
        assertEquals(11, server.requestCount)
    }

    @Test
    fun malformedSuccessBodiesAreRetriedInsteadOfDropped() {
        val api = GlobalApi()
        enqueue(201, "not json at all")
        assertTrue(api.postContribution(baseUrl, "device", "malformed-1", 28, 492L) is PostResult.Retry)
        takeRequest()

        enqueue(201, """{"accepted":true,"duplicate":false}""")
        assertTrue(api.postContribution(baseUrl, "device", "malformed-2", 28, 492L) is PostResult.Retry)
        takeRequest()

        enqueue(201, """{"accepted":true,"snapshot":{"today":5}}""")
        assertTrue(api.postContribution(baseUrl, "device", "malformed-3", 28, 492L) is PostResult.Retry)
        takeRequest()
    }

    @Test
    fun networkFailureAndUnusedPortAreRetried() {
        val api = GlobalApi()
        val closedPort = ServerSocket(0).use { socket -> socket.localPort }
        val result = api.postContribution("http://127.0.0.1:$closedPort", "device", "workout", 28, 0L)
        assertTrue(result is PostResult.Retry)
        result as PostResult.Retry
        assertTrue(result.reason.contains("network"))
    }

    @Test
    fun emptyOrMalformedServerUrlIsRetriedWithoutCrashing() {
        val api = GlobalApi()
        assertTrue(api.postContribution("   ", "device", "workout", 28, 0L) is PostResult.Retry)
        assertTrue(api.postContribution("not a url", "device", "workout", 28, 0L) is PostResult.Retry)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun snapshotParserHandlesValidPartialAndInvalidPayloads() {
        val full = GlobalJson.parseSnapshotText(
            """{"total":9727929,"today":12480,"workoutsToday":612,"updatedAt":1766074680000}""",
        )
        assertEquals(GlobalSnapshot(9_727_929L, 12_480L, 612L, 1_766_074_680_000L), full)

        // Missing optional counters default to zero; extra fields are ignored.
        assertEquals(
            GlobalSnapshot(10L, 0L, 0L, 0L),
            GlobalJson.parseSnapshotText("""{"total":10,"extra":"ignored"}"""),
        )
        // Negative counters are clamped.
        assertEquals(
            GlobalSnapshot(0L, 0L, 0L, 50L),
            GlobalJson.parseSnapshotText("""{"total":-5,"today":-2,"workoutsToday":-1,"updatedAt":50}"""),
        )
        assertNull(GlobalJson.parseSnapshotText(""))
        assertNull(GlobalJson.parseSnapshotText("not json"))
        assertNull(GlobalJson.parseSnapshotText("[]"))
        assertNull(GlobalJson.parseSnapshotText("""{"today":5}"""))
        assertNull(GlobalJson.parseSnapshotText("""{"total":"many"}"""))
        assertNull(GlobalJson.parseSnapshotText("""{"total":null}"""))
    }

    @Test
    fun completedAtRoundTripsAsUtcIsoInstant() {
        enqueue(201, acceptedBody())
        val instant = Instant.parse("2026-01-02T03:04:05.678Z")
        GlobalApi().postContribution(baseUrl, "device", "workout", 1, instant.toEpochMilli())
        val payload = Json.parseToJsonElement(takeRequest().body) as JsonObject
        assertEquals(instant.toString(), payload["completedAt"]!!.jsonPrimitive.content)
        assertEquals("1", payload["reps"]!!.jsonPrimitive.int.toString())
    }
}
