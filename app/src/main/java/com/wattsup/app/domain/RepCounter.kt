package com.wattsup.app.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.pow

enum class TrackingPhase { CALIBRATING, SEARCHING, UP, DOWN }

/**
 * What the workout UI needs to render the tracking chip and depth meter.
 *
 * [enabled] is false after [RepCounter.disable] (camera off / unavailable). The UI layers
 * paused and resting labels on top of this state.
 */
data class TrackingState(
    val enabled: Boolean = true,
    val phase: TrackingPhase = TrackingPhase.CALIBRATING,
    val faceFound: Boolean = false,
    val depth: Float = 0f,
    val calibratingProgress: Float = 0f,
    val baseline: Float = 0f,
)

/**
 * Pure face-scale rep counter. The camera layer feeds one normalized [onSample] per analysed
 * frame; the returned integer is 1 when a rep completed on that sample (never more than 1).
 *
 * See PLAN.md §4 for the full algorithm. In short:
 *  - score = sqrt(faceBoxArea / frameArea), smoothed with a time-normalized EMA so response time
 *    is consistent whether frames arrive at 15, 30 or 60 fps;
 *  - the first ~450 ms (and at least 4 samples) produce the baseline B (median), representing the
 *    top position;
 *  - UP: a sustained rise above B * downRatio moves to DOWN: both the smoothed value and the
 *    current raw sample must clear the threshold for `confirmFrames` consecutive frames, spanning
 *    at least ~50 ms per confirmation frame, so fast spikes and down-up glitches are rejected at
 *    any sample rate;
 *  - DOWN: a sustained fall below B * upRatio (again both smoothed and raw) emits a rep and
 *    returns to UP;
 *  - while UP, B drifts down toward smaller readings so a user who starts closer to the floor
 *    still calibrates naturally;
 *  - losing the face for 1.5 s drops partial DOWN state without counting.
 *
 * All public methods are synchronized because camera callbacks arrive on an analyzer thread while
 * pause/resume/reset calls arrive from the main thread.
 */
class RepCounter(initialSensitivity: Sensitivity = Sensitivity.BALANCED) {

    companion object {
        const val CALIBRATION_MS = 450L
        const val MIN_CALIBRATION_SAMPLES = 4
        const val SMOOTHING_ALPHA = 0.45f
        const val SMOOTHING_REFERENCE_MS = 50L
        const val CONFIRM_REFERENCE_MS = 50L
        const val FACE_LOSS_RESET_MS = 1_500L
        const val BASELINE_DRIFT = 0.06f
        const val MIN_SCALE = 0.01f
    }

    private var sensitivity: Sensitivity = initialSensitivity
    private var enabled: Boolean = true
    private var calibrated: Boolean = false
    private var calibrationStartMs: Long = 0L
    private val calibrationSamples = ArrayList<Float>(16)
    private var baseline: Float = 0f
    private var smoothed: Float = 0f
    private var hasSmoothed: Boolean = false
    private var lastSmoothedAtMs: Long = Long.MIN_VALUE
    private var phase: TrackingPhase = TrackingPhase.CALIBRATING
    private var faceFound: Boolean = false
    private var lastFaceAt: Long = 0L
    private var upConfirm: Int = 0
    private var upConfirmStartMs: Long = 0L
    private var downConfirm: Int = 0
    private var downConfirmStartMs: Long = 0L
    private var lastRepAt: Long = Long.MIN_VALUE
    private var depth: Float = 0f

    private val _state = MutableStateFlow(TrackingState())
    val state: StateFlow<TrackingState> = _state.asStateFlow()

    @Synchronized
    fun setSensitivity(value: Sensitivity) {
        sensitivity = value
    }

    /** Begin a new calibration window; called at session/set start and on resume. */
    @Synchronized
    fun reset() {
        enabled = true
        calibrated = false
        calibrationStartMs = 0L
        calibrationSamples.clear()
        baseline = 0f
        smoothed = 0f
        hasSmoothed = false
        lastSmoothedAtMs = Long.MIN_VALUE
        phase = TrackingPhase.CALIBRATING
        faceFound = false
        lastFaceAt = 0L
        upConfirm = 0
        upConfirmStartMs = 0L
        downConfirm = 0
        downConfirmStartMs = 0L
        lastRepAt = Long.MIN_VALUE
        depth = 0f
        _state.value = TrackingState(enabled = true, phase = TrackingPhase.CALIBRATING)
    }

    /** Camera switched off or unavailable. Samples are ignored until [reset]. */
    @Synchronized
    fun disable() {
        enabled = false
        calibrated = false
        calibrationStartMs = 0L
        calibrationSamples.clear()
        baseline = 0f
        smoothed = 0f
        hasSmoothed = false
        lastSmoothedAtMs = Long.MIN_VALUE
        phase = TrackingPhase.CALIBRATING
        faceFound = false
        lastFaceAt = 0L
        upConfirm = 0
        upConfirmStartMs = 0L
        downConfirm = 0
        downConfirmStartMs = 0L
        lastRepAt = Long.MIN_VALUE
        depth = 0f
        _state.value = TrackingState(enabled = false, phase = TrackingPhase.CALIBRATING)
    }

    /**
     * Feed one frame result.
     *
     * @param isFaceFound whether ML Kit returned a face for this frame.
     * @param faceScale sqrt(boxArea / frameArea); ignored when [isFaceFound] is false or invalid.
     * @param timestampMs monotonic frame timestamp (elapsedRealtime).
     * @return 1 if a rep was completed on this sample, otherwise 0.
     */
    @Synchronized
    fun onSample(isFaceFound: Boolean, faceScale: Float, timestampMs: Long): Int {
        if (!enabled) return 0

        val validScale = isFaceFound && faceScale.isFinite() && faceScale > 0f
        if (!validScale) {
            faceFound = false
            upConfirm = 0
            upConfirmStartMs = 0L
            downConfirm = 0
            downConfirmStartMs = 0L
            if (calibrated) {
                // Losing the face for 1.5 s cancels any in-progress DOWN without counting.
                if (phase == TrackingPhase.DOWN && timestampMs - lastFaceAt >= FACE_LOSS_RESET_MS) {
                    phase = TrackingPhase.UP
                    depth = 0f
                } else if (phase == TrackingPhase.UP) {
                    depth = (depth * 0.75f) - 0.02f
                    if (depth < 0f) depth = 0f
                }
                emit(phase = phase, faceFound = false)
            } else {
                // Keep any calibration samples already collected; the window completes once the
                // face returns and enough valid samples + elapsed time exist.
                emit(phase = TrackingPhase.CALIBRATING, faceFound = false)
            }
            return 0
        }

        faceFound = true

        if (!calibrated) {
            if (calibrationSamples.isEmpty()) {
                calibrationStartMs = timestampMs
            }
            calibrationSamples.add(faceScale)
            val elapsed = (timestampMs - calibrationStartMs).coerceAtLeast(0L)
            val progress = minOf(
                calibrationSamples.size.toFloat() / MIN_CALIBRATION_SAMPLES.toFloat(),
                elapsed.toFloat() / CALIBRATION_MS.toFloat(),
            ).coerceIn(0f, 1f)
            if (calibrationSamples.size >= MIN_CALIBRATION_SAMPLES && elapsed >= CALIBRATION_MS) {
                calibrated = true
                baseline = median(calibrationSamples).coerceAtLeast(MIN_SCALE)
                smoothed = baseline
                hasSmoothed = true
                lastSmoothedAtMs = timestampMs
                phase = TrackingPhase.UP
                upConfirm = 0
                upConfirmStartMs = 0L
                downConfirm = 0
                downConfirmStartMs = 0L
                lastRepAt = Long.MIN_VALUE
                lastFaceAt = timestampMs
                depth = 0f
                emit(phase = TrackingPhase.UP, faceFound = true)
                return 0
            }
            emit(phase = TrackingPhase.CALIBRATING, faceFound = true, progress = progress)
            return 0
        }

        lastFaceAt = timestampMs
        val deltaMs = if (lastSmoothedAtMs == Long.MIN_VALUE) {
            SMOOTHING_REFERENCE_MS
        } else {
            (timestampMs - lastSmoothedAtMs).coerceAtLeast(0L)
        }
        lastSmoothedAtMs = timestampMs
        if (!hasSmoothed) {
            smoothed = faceScale
            hasSmoothed = true
        } else {
            smoothed += scaledFactor(SMOOTHING_ALPHA, deltaMs) * (faceScale - smoothed)
        }

        var counted = 0
        when (phase) {
            TrackingPhase.UP -> {
                // Follow the true top position downward; never drift upward.
                if (smoothed < baseline) {
                    baseline += scaledFactor(BASELINE_DRIFT, deltaMs) * (smoothed - baseline)
                    baseline = baseline.coerceAtLeast(MIN_SCALE)
                }
                val ratio = smoothed / baseline
                val rawRatio = faceScale / baseline
                // Both the smoothed signal and the current raw sample must clear the threshold.
                // This rejects a single-frame detection spike before it can enter DOWN, while a
                // real push-up (hundreds of milliseconds of downward motion) passes easily.
                if (ratio > sensitivity.downRatio && rawRatio > sensitivity.downRatio) {
                    if (downConfirm == 0) downConfirmStartMs = timestampMs
                    downConfirm += 1
                    if (confirmationReached(downConfirm, downConfirmStartMs, timestampMs) &&
                        cooldownElapsed(timestampMs)
                    ) {
                        phase = TrackingPhase.DOWN
                        downConfirm = 0
                        downConfirmStartMs = 0L
                        upConfirm = 0
                        upConfirmStartMs = 0L
                        depth = 1f
                    }
                } else {
                    downConfirm = 0
                    downConfirmStartMs = 0L
                }
                if (phase == TrackingPhase.UP) {
                    depth = ((ratio - 1f) / (sensitivity.downRatio - 1f)).coerceIn(0f, 1f)
                }
            }

            TrackingPhase.DOWN -> {
                val ratio = smoothed / baseline
                val rawRatio = faceScale / baseline
                // Symmetric confirmation on the way up: a one-frame low glitch cannot finish a rep.
                if (ratio < sensitivity.upRatio && rawRatio < sensitivity.upRatio) {
                    if (upConfirm == 0) upConfirmStartMs = timestampMs
                    upConfirm += 1
                    if (confirmationReached(upConfirm, upConfirmStartMs, timestampMs)) {
                        counted = 1
                        lastRepAt = timestampMs
                        phase = TrackingPhase.UP
                        upConfirm = 0
                        upConfirmStartMs = 0L
                        downConfirm = 0
                        downConfirmStartMs = 0L
                        depth = ((ratio - 1f) / (sensitivity.downRatio - 1f)).coerceIn(0f, 1f)
                    }
                } else {
                    upConfirm = 0
                    upConfirmStartMs = 0L
                }
                if (phase == TrackingPhase.DOWN) {
                    val ratioNow = smoothed / baseline
                    depth = ((ratioNow - sensitivity.upRatio) / (sensitivity.downRatio - sensitivity.upRatio))
                        .coerceIn(0f, 1f)
                }
            }

            else -> Unit
        }

        emit(phase = phase, faceFound = true)
        return counted
    }

    private fun confirmationReached(count: Int, startMs: Long, timestampMs: Long): Boolean {
        if (count < sensitivity.confirmFrames) return false
        val requiredMs = (sensitivity.confirmFrames - 1).coerceAtLeast(0) * CONFIRM_REFERENCE_MS
        return timestampMs - startMs >= requiredMs
    }

    /**
     * Converts a per-frame factor calibrated at 20 fps (50 ms) into the equivalent factor for the
     * actual time between samples, so smoothing and baseline drift have the same wall-clock
     * response at 15, 30 or 60 fps. At deltaMs == 50 ms this returns [base] unchanged.
     */
    private fun scaledFactor(base: Float, deltaMs: Long): Float {
        if (deltaMs <= 0L) return base
        val steps = deltaMs.toFloat() / SMOOTHING_REFERENCE_MS.toFloat()
        if (steps == 1f) return base
        val factor = 1f - (1f - base).pow(steps)
        return factor.coerceIn(0f, 1f)
    }

    private fun cooldownElapsed(timestampMs: Long): Boolean {
        return lastRepAt == Long.MIN_VALUE || timestampMs - lastRepAt >= sensitivity.cooldownMs
    }

    private fun emit(phase: TrackingPhase, faceFound: Boolean, progress: Float = 1f) {
        _state.value = TrackingState(
            enabled = enabled,
            phase = phase,
            faceFound = faceFound,
            depth = depth.coerceIn(0f, 1f),
            calibratingProgress = progress.coerceIn(0f, 1f),
            baseline = baseline,
        )
    }

    private fun median(values: List<Float>): Float {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2f
    }
}
