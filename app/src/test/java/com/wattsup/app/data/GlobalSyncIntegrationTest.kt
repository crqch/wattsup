package com.wattsup.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.AppContainer
import com.wattsup.app.domain.ConnectionState
import com.wattsup.app.domain.Workout
import java.time.Instant
import java.util.Collections
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Robolectric integration test for opt-in delivery with real DataStore, Room and OkHttp against a
 * MockWebServer: a workout queued while opted in survives a 503, retries with the exact same
 * idempotent payload, updates the local shared-rep counter and cached global snapshot on success,
 * and turning opt-in off clears anything still queued without sending it.
 *
 * The SSE endpoint returns 503 throughout so this test controls every drain explicitly through
 * [GlobalRepository.requestDrain] rather than relying on stream-triggered retries.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class GlobalSyncIntegrationTest {

    private lateinit var server: MockWebServer
    private val contributionRequests = Collections.synchronizedList(mutableListOf<String>())
    private val contributionResponses = ConcurrentLinkedQueue<MockResponse>()
    private val streamRequests = AtomicInteger(0)

    @Before
    fun setUp() {
        contributionRequests.clear()
        contributionResponses.clear()
        streamRequests.set(0)
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/api/v1/contributions" -> {
                        contributionRequests += request.body.readUtf8()
                        contributionResponses.poll() ?: MockResponse().setResponseCode(500).setBody("{}")
                    }

                    "/api/v1/stream" -> {
                        streamRequests.incrementAndGet()
                        MockResponse().setResponseCode(503).setBody("stream disabled in this test")
                    }

                    else -> MockResponse().setResponseCode(404).setBody("not found")
                }
            }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun jsonResponse(status: Int, body: String): MockResponse =
        MockResponse()
            .setResponseCode(status)
            .setHeader("Content-Type", "application/json; charset=utf-8")
            .setBody(body)

    private fun acceptedResponse(total: Long, today: Long, workouts: Int, updatedAt: Long, duplicate: Boolean = false): MockResponse =
        jsonResponse(
            if (duplicate) 200 else 201,
            """{"accepted":true,"duplicate":$duplicate,"reps":12,"snapshot":{"total":$total,"today":$today,"workoutsToday":$workouts,"updatedAt":$updatedAt}}""",
        )

    private fun workout(id: String, reps: Int = 12): Workout = Workout(
        id = id,
        startedAt = 1_700_000_000_000L,
        completedAt = 1_700_000_060_000L,
        localDate = "2023-11-14",
        reps = reps,
        sets = listOf(reps),
        durationMs = 25_000L,
        restMs = 0L,
    )

    @Test
    fun optedInContributionRetriesIdenticallyAfterServerErrorThenClearsQueueAndOptOutClearsPending() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(context, server.url("/").toString().trimEnd('/'))

        // Complete onboarding with an explicit opt-in before the global repository starts.
        container.settingsRepository.completeOnboarding(true)
        val defaults = withTimeout(10_000L) {
            container.settingsRepository.settings.first { it.deviceId.isNotBlank() }
        }
        assertTrue(defaults.globalOptIn)
        assertEquals(0, container.workoutRepository.pendingCount())

        val global = container.globalRepository

        // First delivery attempt fails with 503: the queue row must stay and be retried later.
        contributionResponses += jsonResponse(503, """{"error":"unavailable"}""")
        val first = workout("11111111-1111-4111-8111-111111111111")
        container.workoutRepository.saveWorkout(first, queueContribution = true)
        assertEquals(1, container.workoutRepository.pendingCount())
        global.requestDrain()
        withTimeout(10_000L) { while (contributionRequests.size < 1) delay(25) }
        delay(200)
        assertEquals("503 must keep the pending row", 1, container.workoutRepository.pendingCount())
        assertEquals(0, container.settingsRepository.settings.first().sharedReps)

        // Server recovers. The retry posts the exact same payload and drains the queue.
        val acceptedAt = 1_700_000_200_000L
        contributionResponses += acceptedResponse(total = 112, today = 22, workouts = 3, updatedAt = acceptedAt)
        global.requestDrain()
        withTimeout(10_000L) { while (container.workoutRepository.pendingCount() > 0) delay(25) }

        assertEquals(2, contributionRequests.size)
        assertEquals("retry payload must be byte-identical", contributionRequests[0], contributionRequests[1])
        val payload = Json.parseToJsonElement(contributionRequests.first()) as JsonObject
        assertEquals(setOf("deviceId", "workoutId", "reps", "completedAt"), payload.keys)
        assertEquals(defaults.deviceId, payload["deviceId"]!!.jsonPrimitive.content)
        assertEquals(first.id, payload["workoutId"]!!.jsonPrimitive.content)
        assertEquals(12, payload["reps"]!!.jsonPrimitive.int)
        assertEquals(Instant.ofEpochMilli(first.completedAt).toString(), payload["completedAt"]!!.jsonPrimitive.content)

        // The queue row is removed just before the shared-rep counter edit completes, so poll for it.
        withTimeout(10_000L) {
            while (container.settingsRepository.settings.first().sharedReps != 12) delay(25)
        }
        val afterFirst = container.settingsRepository.settings.first()
        assertEquals(12, afterFirst.sharedReps)
        assertEquals(true, afterFirst.globalOptIn)
        // The accepted POST updates state/cache immediately even though SSE is unavailable here.
        val live = global.state.first { it.snapshot?.total == 112L && it.connection == ConnectionState.LIVE }
        assertEquals(22L, live.snapshot?.today)
        withTimeout(10_000L) { while ((container.settingsRepository.settings.first().cachedGlobalTotal ?: 0L) != 112L) delay(25) }

        // A queued workout that has not been delivered yet is discarded when opt-in is turned off.
        contributionResponses += jsonResponse(503, """{"error":"unavailable"}""")
        val second = workout("22222222-2222-4222-8222-222222222222", reps = 9)
        container.workoutRepository.saveWorkout(second, queueContribution = true)
        global.requestDrain()
        withTimeout(10_000L) { while (contributionRequests.size < 3) delay(25) }
        delay(200)
        assertEquals(1, container.workoutRepository.pendingCount())

        container.settingsRepository.setGlobalOptIn(false)
        global.onOptInChanged(false)
        withTimeout(10_000L) { while (container.workoutRepository.pendingCount() > 0) delay(25) }
        delay(250)
        assertEquals("no request may be sent after opting out", 3, contributionRequests.size)
        assertEquals("sharedReps only counts acknowledged workouts", 12, container.settingsRepository.settings.first().sharedReps)
        assertFalse(container.settingsRepository.settings.first().globalOptIn)

        // Workouts saved while opted out are stored locally without creating a queue row.
        val third = workout("33333333-3333-4333-8333-333333333333", reps = 5)
        container.workoutRepository.saveWorkout(third, queueContribution = false)
        assertEquals(0, container.workoutRepository.pendingCount())
        assertEquals(3, container.workoutRepository.workouts.first().size)
        assertTrue(streamRequests.get() >= 1)
    }
}
