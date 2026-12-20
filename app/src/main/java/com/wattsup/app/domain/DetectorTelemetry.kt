package com.wattsup.app.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Numeric camera metadata for one analysed frame. No pixel data or images are ever carried in this
 * object; only the detector's bounding-box geometry, timing and the derived face scale. Used by the
 * temporary detector-review overlay and telemetry recorder.
 */
data class FaceFrameInfo(
    val timestampMs: Long,
    val faceFound: Boolean,
    val faceScale: Float,
    val frameWidth: Int = 0,
    val frameHeight: Int = 0,
    val rotationDegrees: Int = 0,
    val faceCount: Int = 0,
    val boxLeft: Float = 0f,
    val boxTop: Float = 0f,
    val boxRight: Float = 0f,
    val boxBottom: Float = 0f,
    val detectLatencyMs: Long = 0L,
)

data class TelemetrySessionMeta(
    val sessionId: String,
    val startedAtWallMs: Long,
    val startedAtElapsedMs: Long,
    val appVersion: String,
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidSdk: Int,
    val sensitivity: String,
    val downRatio: Float,
    val upRatio: Float,
    val confirmFrames: Int,
    val confirmMinMs: Long,
    val cooldownMs: Long,
    val analysisWidth: Int,
    val analysisHeight: Int,
    val probeSamplesPerSecond: Float,
)

data class TelemetryEvent(
    val tMs: Long,
    val timestampMs: Long,
    val type: String,
    val detail: String = "",
)

data class TelemetrySample(
    val tMs: Long,
    val timestampMs: Long,
    val dtMs: Long,
    val faceFound: Boolean,
    val validFace: Boolean,
    val faceScale: Float,
    val smoothedScale: Float,
    val baseline: Float,
    val smoothedRatio: Float,
    val rawRatio: Float,
    val downThreshold: Float,
    val upThreshold: Float,
    val phase: String,
    val depth: Float,
    val downConfirm: Int,
    val upConfirm: Int,
    val calibrationProgress: Float,
    val calibrationSamples: Int,
    val baselineDrifted: Boolean,
    val repCounted: Boolean,
    val elapsedSinceLastRepMs: Long?,
    val setNumber: Int,
    val currentReps: Int,
    val faceCount: Int,
    val frameWidth: Int,
    val frameHeight: Int,
    val rotationDegrees: Int,
    val boxLeft: Float?,
    val boxTop: Float?,
    val boxRight: Float?,
    val boxBottom: Float?,
    val detectLatencyMs: Long?,
)

data class TelemetrySession(
    val meta: TelemetrySessionMeta,
    val stoppedAtWallMs: Long,
    val durationMs: Long,
    val events: List<TelemetryEvent>,
    val samples: List<TelemetrySample>,
)

data class TelemetrySessionInfo(
    val fileName: String,
    val savedAtMs: Long,
    val sizeBytes: Long,
)

data class TelemetryUiState(
    val recording: Boolean = false,
    val sessions: List<TelemetrySessionInfo> = emptyList(),
    val lastSavedFileName: String? = null,
)

/**
 * Collects per-frame counter samples and coarse workout events while a review session is active.
 * The recorder is deliberately dumb and thread-safe; encoding happens on a background dispatcher
 * when the session ends.
 */
class DetectorTelemetryRecorder {

    private val lock = Any()
    private var meta: TelemetrySessionMeta? = null
    private val events = ArrayList<TelemetryEvent>()
    private val samples = ArrayList<TelemetrySample>()

    val isRecording: Boolean
        get() = synchronized(lock) { meta != null }

    val sampleCount: Int
        get() = synchronized(lock) { samples.size }

    fun start(sessionMeta: TelemetrySessionMeta): Boolean = synchronized(lock) {
        if (meta != null) return false
        meta = sessionMeta
        events.clear()
        samples.clear()
        true
    }

    fun recordEvent(type: String, timestampMs: Long, detail: String = ""): Boolean =
        synchronized(lock) {
            val active = meta ?: return false
            events.add(
                TelemetryEvent(
                    tMs = (timestampMs - active.startedAtElapsedMs).coerceAtLeast(0L),
                    timestampMs = timestampMs,
                    type = type,
                    detail = detail,
                ),
            )
            true
        }

    fun recordSample(
        sample: CounterSample,
        frame: FaceFrameInfo?,
        setNumber: Int,
        currentReps: Int,
    ): Boolean = synchronized(lock) {
        val active = meta ?: return false
        val matchingFrame = frame?.takeIf { it.timestampMs == sample.timestampMs }
        samples.add(
            TelemetrySample(
                tMs = (sample.timestampMs - active.startedAtElapsedMs).coerceAtLeast(0L),
                timestampMs = sample.timestampMs,
                dtMs = sample.dtMs,
                faceFound = sample.faceFound,
                validFace = sample.validFace,
                faceScale = sample.rawScale,
                smoothedScale = sample.smoothedScale,
                baseline = sample.baseline,
                smoothedRatio = sample.smoothedRatio,
                rawRatio = sample.rawRatio,
                downThreshold = sample.downThreshold,
                upThreshold = sample.upThreshold,
                phase = sample.phase.name,
                depth = sample.depth,
                downConfirm = sample.downConfirm,
                upConfirm = sample.upConfirm,
                calibrationProgress = sample.calibrationProgress,
                calibrationSamples = sample.calibrationSamples,
                baselineDrifted = sample.baselineDrifted,
                repCounted = sample.repCounted,
                elapsedSinceLastRepMs = sample.elapsedSinceLastRepMs,
                setNumber = setNumber,
                currentReps = currentReps,
                faceCount = matchingFrame?.faceCount ?: 0,
                frameWidth = matchingFrame?.frameWidth ?: 0,
                frameHeight = matchingFrame?.frameHeight ?: 0,
                rotationDegrees = matchingFrame?.rotationDegrees ?: 0,
                boxLeft = matchingFrame?.takeIf { it.faceFound }?.boxLeft,
                boxTop = matchingFrame?.takeIf { it.faceFound }?.boxTop,
                boxRight = matchingFrame?.takeIf { it.faceFound }?.boxRight,
                boxBottom = matchingFrame?.takeIf { it.faceFound }?.boxBottom,
                detectLatencyMs = matchingFrame?.detectLatencyMs,
            ),
        )
        true
    }

    /**
     * Ends the active session and returns an immutable snapshot. Returns null if nothing was being
     * recorded. The recorder is ready for a new [start] immediately afterwards.
     */
    fun stop(stoppedAtElapsedMs: Long, stoppedAtWallMs: Long): TelemetrySession? =
        synchronized(lock) {
            val active = meta ?: return null
            val session = TelemetrySession(
                meta = active,
                stoppedAtWallMs = stoppedAtWallMs,
                durationMs = (stoppedAtElapsedMs - active.startedAtElapsedMs).coerceAtLeast(0L),
                events = events.toList(),
                samples = samples.toList(),
            )
            meta = null
            events.clear()
            samples.clear()
            session
        }
}

object DetectorTelemetryCodec {

    const val FORMAT = "wattsup-detector-telemetry"
    const val SCHEMA_VERSION = 1
    const val MAX_SESSIONS = 20

    private val json = Json

    fun encode(session: TelemetrySession): String {
        val root = buildJsonObject {
            put("format", FORMAT)
            put("schemaVersion", SCHEMA_VERSION)
            put("sessionId", session.meta.sessionId)
            put("startedAtWallMs", session.meta.startedAtWallMs)
            put("stoppedAtWallMs", session.stoppedAtWallMs)
            put("durationMs", session.durationMs)
            putJsonObject("meta") {
                put("appVersion", session.meta.appVersion)
                put("deviceManufacturer", session.meta.deviceManufacturer)
                put("deviceModel", session.meta.deviceModel)
                put("androidSdk", session.meta.androidSdk)
                put("sensitivity", session.meta.sensitivity)
                put("downRatio", round(session.meta.downRatio, 5))
                put("upRatio", round(session.meta.upRatio, 5))
                put("confirmFrames", session.meta.confirmFrames)
                put("confirmMinMs", session.meta.confirmMinMs)
                put("cooldownMs", session.meta.cooldownMs)
                put("analysisWidth", session.meta.analysisWidth)
                put("analysisHeight", session.meta.analysisHeight)
                put("probeSamplesPerSecond", round(session.meta.probeSamplesPerSecond, 3))
            }
            putJsonArray("events") {
                session.events.forEach { event ->
                    addJsonObject {
                        put("tMs", event.tMs)
                        put("timestampMs", event.timestampMs)
                        put("type", event.type)
                        if (event.detail.isNotEmpty()) put("detail", event.detail)
                    }
                }
            }
            putJsonArray("samples") {
                session.samples.forEach { sample ->
                    addJsonObject {
                        put("tMs", sample.tMs)
                        put("timestampMs", sample.timestampMs)
                        put("dtMs", sample.dtMs)
                        put("faceFound", sample.faceFound)
                        put("validFace", sample.validFace)
                        put("faceScale", round(sample.faceScale, 6))
                        put("smoothedScale", round(sample.smoothedScale, 6))
                        put("baseline", round(sample.baseline, 6))
                        put("smoothedRatio", round(sample.smoothedRatio, 5))
                        put("rawRatio", round(sample.rawRatio, 5))
                        put("downThreshold", round(sample.downThreshold, 6))
                        put("upThreshold", round(sample.upThreshold, 6))
                        put("phase", sample.phase)
                        put("depth", round(sample.depth, 5))
                        put("downConfirm", sample.downConfirm)
                        put("upConfirm", sample.upConfirm)
                        put("calibrationProgress", round(sample.calibrationProgress, 4))
                        put("calibrationSamples", sample.calibrationSamples)
                        put("baselineDrifted", sample.baselineDrifted)
                        put("repCounted", sample.repCounted)
                        put("elapsedSinceLastRepMs", sample.elapsedSinceLastRepMs?.let { kotlinx.serialization.json.JsonPrimitive(it) } ?: JsonNull)
                        put("setNumber", sample.setNumber)
                        put("currentReps", sample.currentReps)
                        put("faceCount", sample.faceCount)
                        put("frameWidth", sample.frameWidth)
                        put("frameHeight", sample.frameHeight)
                        put("rotationDegrees", sample.rotationDegrees)
                        put("boxLeft", sample.boxLeft?.let { kotlinx.serialization.json.JsonPrimitive(round(it, 5)) } ?: JsonNull)
                        put("boxTop", sample.boxTop?.let { kotlinx.serialization.json.JsonPrimitive(round(it, 5)) } ?: JsonNull)
                        put("boxRight", sample.boxRight?.let { kotlinx.serialization.json.JsonPrimitive(round(it, 5)) } ?: JsonNull)
                        put("boxBottom", sample.boxBottom?.let { kotlinx.serialization.json.JsonPrimitive(round(it, 5)) } ?: JsonNull)
                        put("detectLatencyMs", sample.detectLatencyMs?.let { kotlinx.serialization.json.JsonPrimitive(it) } ?: JsonNull)
                    }
                }
            }
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }

    private fun round(value: Float, digits: Int): Double {
        if (!value.isFinite()) return 0.0
        var factor = 1.0
        repeat(digits) { factor *= 10.0 }
        return Math.round(value * factor) / factor
    }
}
