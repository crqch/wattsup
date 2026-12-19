package com.wattsup.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CameraPerformanceProbeTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefs().edit().clear().commit()
    }

    @After
    fun tearDown() {
        prefs().edit().clear().commit()
    }

    private fun prefs() =
        context.getSharedPreferences(CameraPerformanceProbe.PREFS_NAME, Context.MODE_PRIVATE)

    @Test
    fun selectProfilePrefersLargeOnlyWhenMeasuredFastEnough() {
        val large = CameraPerformanceProbe.selectProfile(
            samplesPerSecondSmall = 28f,
            samplesPerSecondLarge = 14f,
            measuredAtMs = 1234L,
        )
        assertEquals(CameraPerformanceProbe.LARGE_WIDTH, large.analysisWidth)
        assertEquals(CameraPerformanceProbe.LARGE_HEIGHT, large.analysisHeight)
        assertEquals(14f, large.samplesPerSecond, 0.001f)
        assertEquals(1234L, large.measuredAtMs)
        assertTrue(large.benchmarkDone)

        val atThreshold = CameraPerformanceProbe.selectProfile(
            samplesPerSecondSmall = 25f,
            samplesPerSecondLarge = CameraPerformanceProbe.LARGE_RESOLUTION_MIN_FPS,
            measuredAtMs = 11L,
        )
        assertEquals(CameraPerformanceProbe.LARGE_WIDTH, atThreshold.analysisWidth)
        assertEquals(
            CameraPerformanceProbe.LARGE_RESOLUTION_MIN_FPS,
            atThreshold.samplesPerSecond,
            0.001f,
        )

        val small = CameraPerformanceProbe.selectProfile(
            samplesPerSecondSmall = 24f,
            samplesPerSecondLarge = 11.9f,
            measuredAtMs = 99L,
        )
        assertEquals(CameraPerformanceProbe.SMALL_WIDTH, small.analysisWidth)
        assertEquals(CameraPerformanceProbe.SMALL_HEIGHT, small.analysisHeight)
        assertEquals(24f, small.samplesPerSecond, 0.001f)
    }

    @Test
    fun selectProfileFallsBackOnNonFiniteOrNegativeThroughput() {
        val invalid = CameraPerformanceProbe.selectProfile(Float.NaN, -3f, 55L)
        assertEquals(CameraPerformanceProbe.SMALL_WIDTH, invalid.analysisWidth)
        assertEquals(CameraPerformanceProbe.SMALL_HEIGHT, invalid.analysisHeight)
        assertEquals(0f, invalid.samplesPerSecond, 0f)
        assertTrue(invalid.benchmarkDone)

        val infinite = CameraPerformanceProbe.selectProfile(
            Float.POSITIVE_INFINITY,
            Float.NaN,
            56L,
        )
        assertEquals(CameraPerformanceProbe.SMALL_WIDTH, infinite.analysisWidth)
        assertEquals(0f, infinite.samplesPerSecond, 0f)

        val validSmall = CameraPerformanceProbe.selectProfile(
            21f,
            Float.POSITIVE_INFINITY,
            57L,
        )
        assertEquals(CameraPerformanceProbe.SMALL_WIDTH, validSmall.analysisWidth)
        assertEquals(21f, validSmall.samplesPerSecond, 0.001f)
    }

    @Test
    fun missingProfileUsesSafe320x240Defaults() {
        val resolution = CameraPerformanceProbe.preferredAnalysisResolution(context)
        assertEquals(CameraPerformanceProbe.SMALL_WIDTH, resolution.width)
        assertEquals(CameraPerformanceProbe.SMALL_HEIGHT, resolution.height)
        assertEquals(0f, CameraPerformanceProbe.samplesPerSecond(context), 0f)
        assertFalse(CameraPerformanceProbe.isBenchmarkDone(context))
    }

    @Test
    fun probeStoresSelectedProfileAndResolution() {
        val profile = CameraPerformanceProbe.runProbeAndStore(context) {
            CameraPerformanceProbe.BenchmarkResult(
                samplesPerSecondSmall = 30f,
                samplesPerSecondLarge = 15f,
            )
        }
        assertEquals(CameraPerformanceProbe.LARGE_WIDTH, profile.analysisWidth)
        assertEquals(CameraPerformanceProbe.LARGE_HEIGHT, profile.analysisHeight)
        assertEquals(15f, profile.samplesPerSecond, 0.001f)
        assertTrue(profile.measuredAtMs > 0L)
        assertTrue(profile.benchmarkDone)

        val stored = prefs()
        assertTrue(stored.getBoolean(CameraPerformanceProbe.KEY_BENCHMARK_DONE, false))
        assertEquals(
            CameraPerformanceProbe.LARGE_WIDTH,
            stored.getInt(CameraPerformanceProbe.KEY_ANALYSIS_WIDTH, -1),
        )
        assertEquals(
            CameraPerformanceProbe.LARGE_HEIGHT,
            stored.getInt(CameraPerformanceProbe.KEY_ANALYSIS_HEIGHT, -1),
        )
        assertEquals(
            15f,
            stored.getFloat(CameraPerformanceProbe.KEY_SAMPLES_PER_SECOND, 0f),
            0.001f,
        )
        assertEquals(
            profile.measuredAtMs,
            stored.getLong(CameraPerformanceProbe.KEY_MEASURED_AT, 0L),
        )

        val resolution = CameraPerformanceProbe.preferredAnalysisResolution(context)
        assertEquals(CameraPerformanceProbe.LARGE_WIDTH, resolution.width)
        assertEquals(CameraPerformanceProbe.LARGE_HEIGHT, resolution.height)
        assertEquals(15f, CameraPerformanceProbe.samplesPerSecond(context), 0.001f)
        assertTrue(CameraPerformanceProbe.isBenchmarkDone(context))
    }

    @Test
    fun probeStoresSmallResolutionWhenLargeIsSlow() {
        val profile = CameraPerformanceProbe.runProbeAndStore(context) {
            CameraPerformanceProbe.BenchmarkResult(
                samplesPerSecondSmall = 26f,
                samplesPerSecondLarge = 8f,
            )
        }
        assertEquals(CameraPerformanceProbe.SMALL_WIDTH, profile.analysisWidth)
        assertEquals(CameraPerformanceProbe.SMALL_HEIGHT, profile.analysisHeight)
        assertEquals(26f, profile.samplesPerSecond, 0.001f)
        assertEquals(
            CameraPerformanceProbe.SMALL_WIDTH,
            CameraPerformanceProbe.preferredAnalysisResolution(context).width,
        )
    }

    @Test
    fun probeFailureFallsBackAndStillMarksDone() {
        val profile = CameraPerformanceProbe.runProbeAndStore(context) {
            throw UnsatisfiedLinkError("missing native detector")
        }
        assertEquals(CameraPerformanceProbe.SMALL_WIDTH, profile.analysisWidth)
        assertEquals(CameraPerformanceProbe.SMALL_HEIGHT, profile.analysisHeight)
        assertEquals(0f, profile.samplesPerSecond, 0f)
        assertTrue(profile.benchmarkDone)
        assertTrue(CameraPerformanceProbe.isBenchmarkDone(context))
        val resolution = CameraPerformanceProbe.preferredAnalysisResolution(context)
        assertEquals(CameraPerformanceProbe.SMALL_WIDTH, resolution.width)
        assertEquals(CameraPerformanceProbe.SMALL_HEIGHT, resolution.height)
    }

    @Test
    fun corruptPreferencesFallBackToSmallResolution() {
        prefs().edit()
            .putBoolean(CameraPerformanceProbe.KEY_BENCHMARK_DONE, true)
            .putInt(CameraPerformanceProbe.KEY_ANALYSIS_WIDTH, 9999)
            .putInt(CameraPerformanceProbe.KEY_ANALYSIS_HEIGHT, -1)
            .putFloat(CameraPerformanceProbe.KEY_SAMPLES_PER_SECOND, Float.NaN)
            .putLong(CameraPerformanceProbe.KEY_MEASURED_AT, -5L)
            .commit()

        val profile = CameraPerformanceProbe.preferredProfile(context)
        assertEquals(CameraPerformanceProbe.SMALL_WIDTH, profile.analysisWidth)
        assertEquals(CameraPerformanceProbe.SMALL_HEIGHT, profile.analysisHeight)
        assertEquals(0f, profile.samplesPerSecond, 0f)
        assertEquals(0L, profile.measuredAtMs)
    }

    @Test
    fun ensureMeasuredSkipsSynchronouslyUnderRobolectric() {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        CameraPerformanceProbe.ensureMeasured(context, scope)
        assertFalse(prefs().getBoolean(CameraPerformanceProbe.KEY_BENCHMARK_DONE, false))
        assertFalse(CameraPerformanceProbe.isBenchmarkDone(context))
    }
}
