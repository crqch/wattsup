package com.wattsup.app.data

import android.content.Context
import android.os.Build
import android.util.Size
import com.wattsup.app.BuildConfig
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * One-shot on-device camera throughput probe.
 *
 * On first launch it benchmarks ML Kit's fast face detector on locally generated face-like bitmaps
 * at two candidate analysis sizes (320x240 and 480x360). The measured throughput is persisted in
 * SharedPreferences so the workout camera can pick a target analysis resolution synchronously
 * without blocking startup. The benchmark does not need camera permission and never retains or
 * uploads any image; the generated bitmaps are only fed to the local detector and recycled.
 *
 * All failures (missing ML Kit on the lite edition, broken native library, timeout) are caught and
 * converted into a safe 320x240 fallback profile so app startup can never crash because of the
 * probe.
 */
object CameraPerformanceProbe {

    const val PREFS_NAME = "wattsup_camera_profile"
    const val KEY_SAMPLES_PER_SECOND = "samples_per_second"
    const val KEY_ANALYSIS_WIDTH = "analysis_width"
    const val KEY_ANALYSIS_HEIGHT = "analysis_height"
    const val KEY_MEASURED_AT = "measured_at"
    const val KEY_BENCHMARK_DONE = "benchmark_done"

    const val SMALL_WIDTH = 320
    const val SMALL_HEIGHT = 240
    const val LARGE_WIDTH = 480
    const val LARGE_HEIGHT = 360

    /** At or above this measured large-resolution throughput we keep 480x360 analysis frames. */
    const val LARGE_RESOLUTION_MIN_FPS = 12f

    // Implemented in the full edition (app/src/full/.../CameraPreview.kt) where ML Kit is on the
    // compile classpath. It is annotated with @Keep so its name survives minification.
    private const val FULL_BENCHMARK_CLASS = "com.wattsup.app.ui.components.MlKitFaceBenchmark"

    private val probeInFlight = AtomicBoolean(false)

    data class CameraProfile(
        val samplesPerSecond: Float,
        val analysisWidth: Int,
        val analysisHeight: Int,
        val measuredAtMs: Long,
        val benchmarkDone: Boolean = true,
    ) {
        val analysisResolution: Size get() = Size(analysisWidth, analysisHeight)
    }

    data class BenchmarkResult(
        val samplesPerSecondSmall: Float,
        val samplesPerSecondLarge: Float,
    )

    fun interface FaceThroughputBenchmark {
        fun measure(): BenchmarkResult
    }

    /**
     * Pure profile selection helper: use 480x360 only when the measured throughput at that size is
     * comfortably real-time; otherwise stay at the cheaper 320x240 analysis size. Invalid/negative
     * measurements are treated as zero so corrupt data always falls back safely.
     */
    fun selectProfile(
        samplesPerSecondSmall: Float,
        samplesPerSecondLarge: Float,
        measuredAtMs: Long,
    ): CameraProfile {
        val small = sanitizeFps(samplesPerSecondSmall)
        val large = sanitizeFps(samplesPerSecondLarge)
        return if (large >= LARGE_RESOLUTION_MIN_FPS) {
            CameraProfile(
                samplesPerSecond = large,
                analysisWidth = LARGE_WIDTH,
                analysisHeight = LARGE_HEIGHT,
                measuredAtMs = measuredAtMs,
            )
        } else {
            CameraProfile(
                samplesPerSecond = small,
                analysisWidth = SMALL_WIDTH,
                analysisHeight = SMALL_HEIGHT,
                measuredAtMs = measuredAtMs,
            )
        }
    }

    fun fallbackProfile(measuredAtMs: Long = System.currentTimeMillis()): CameraProfile =
        CameraProfile(
            samplesPerSecond = 0f,
            analysisWidth = SMALL_WIDTH,
            analysisHeight = SMALL_HEIGHT,
            measuredAtMs = measuredAtMs,
            benchmarkDone = true,
        )

    /**
     * Synchronous preference reader used by the camera pipeline on the main thread. Never throws;
     * missing or corrupt values fall back to 320x240.
     */
    fun preferredProfile(context: Context): CameraProfile {
        return runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val storedWidth = prefs.getInt(KEY_ANALYSIS_WIDTH, SMALL_WIDTH)
            val storedHeight = prefs.getInt(KEY_ANALYSIS_HEIGHT, SMALL_HEIGHT)
            val useLarge = storedWidth == LARGE_WIDTH && storedHeight == LARGE_HEIGHT
            CameraProfile(
                samplesPerSecond = sanitizeFps(prefs.getFloat(KEY_SAMPLES_PER_SECOND, 0f)),
                analysisWidth = if (useLarge) LARGE_WIDTH else SMALL_WIDTH,
                analysisHeight = if (useLarge) LARGE_HEIGHT else SMALL_HEIGHT,
                measuredAtMs = prefs.getLong(KEY_MEASURED_AT, 0L).coerceAtLeast(0L),
                benchmarkDone = prefs.getBoolean(KEY_BENCHMARK_DONE, false),
            )
        }.getOrElse {
            CameraProfile(
                samplesPerSecond = 0f,
                analysisWidth = SMALL_WIDTH,
                analysisHeight = SMALL_HEIGHT,
                measuredAtMs = 0L,
                benchmarkDone = false,
            )
        }
    }

    fun preferredAnalysisResolution(context: Context): Size =
        preferredProfile(context).analysisResolution

    /** Measured throughput of the chosen analysis resolution, or 0 if not measured yet. */
    fun samplesPerSecond(context: Context): Float =
        preferredProfile(context).samplesPerSecond

    fun isBenchmarkDone(context: Context): Boolean =
        preferredProfile(context).benchmarkDone

    /**
     * Launch the first-launch probe in [scope] if it has not completed yet. Returns immediately and
     * never blocks the caller. Safe to call repeatedly and from both editions; Robolectric and the
     * lite edition return without touching the detector or SharedPreferences.
     */
    fun ensureMeasured(context: Context, scope: CoroutineScope) {
        if (!BuildConfig.CAMERA_COUNTING) return
        if (isRobolectric()) return
        if (!probeInFlight.compareAndSet(false, true)) return

        val appContext = context.applicationContext
        scope.launch(Dispatchers.Default) {
            try {
                if (!isBenchmarkDone(appContext)) {
                    runProbeAndStore(appContext, loadFullBenchmark())
                }
            } catch (_: Throwable) {
                runCatching { storeProfile(appContext, fallbackProfile()) }
            } finally {
                probeInFlight.set(false)
            }
        }
    }

    /**
     * Run [benchmark] synchronously and persist the chosen profile. Any thrown error (including
     * `Error` subclasses such as `UnsatisfiedLinkError`) is converted into the safe fallback profile
     * and still marked done so the probe runs only once. Exposed for tests; call off the main thread.
     */
    fun runProbeAndStore(
        context: Context,
        benchmark: FaceThroughputBenchmark,
    ): CameraProfile {
        val now = System.currentTimeMillis()
        val profile = try {
            val result = benchmark.measure()
            selectProfile(
                samplesPerSecondSmall = result.samplesPerSecondSmall,
                samplesPerSecondLarge = result.samplesPerSecondLarge,
                measuredAtMs = now,
            )
        } catch (_: Throwable) {
            fallbackProfile(now)
        }
        storeProfile(context.applicationContext, profile)
        return profile
    }

    private fun loadFullBenchmark(): FaceThroughputBenchmark {
        val loader = CameraPerformanceProbe::class.java.classLoader
        val benchmarkClass = Class.forName(FULL_BENCHMARK_CLASS, true, loader)
        val instance = benchmarkClass.getMethod("create").invoke(null)
            ?: error("Camera benchmark factory returned null")
        return instance as? FaceThroughputBenchmark
            ?: error("Camera benchmark does not implement FaceThroughputBenchmark")
    }

    private fun storeProfile(context: Context, profile: CameraProfile) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putFloat(KEY_SAMPLES_PER_SECOND, sanitizeFps(profile.samplesPerSecond))
                .putInt(KEY_ANALYSIS_WIDTH, profile.analysisWidth)
                .putInt(KEY_ANALYSIS_HEIGHT, profile.analysisHeight)
                .putLong(KEY_MEASURED_AT, profile.measuredAtMs)
                .putBoolean(KEY_BENCHMARK_DONE, profile.benchmarkDone)
                .commit()
        }
    }

    private fun sanitizeFps(value: Float): Float =
        if (value.isFinite() && value > 0f) value else 0f

    private fun isRobolectric(): Boolean {
        val robolectricClassPresent = runCatching {
            Class.forName("org.robolectric.Robolectric", false, javaClass.classLoader)
        }.isSuccess
        if (robolectricClassPresent) return true
        return runCatching {
            Build.FINGERPRINT.orEmpty().contains("robolectric", ignoreCase = true) ||
                Build.MODEL.orEmpty().contains("robolectric", ignoreCase = true) ||
                Build.PRODUCT.orEmpty().contains("robolectric", ignoreCase = true)
        }.getOrDefault(false)
    }
}
