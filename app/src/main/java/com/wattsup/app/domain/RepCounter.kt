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
 *
 * The fields after [baseline] are live diagnostics for the temporary detector-review overlay.
 * They are only populated when [RepCounter.setDiagnosticsEnabled] is true; otherwise they stay at
 * their defaults so normal workouts keep the same low-frequency state emissions as before.
 */
data class TrackingState(
    val enabled: Boolean = true,
    val phase: TrackingPhase = TrackingPhase.CALIBRATING,
    val faceFound: Boolean = false,
    val depth: Float = 0f,
    val calibratingProgress: Float = 0f,
    val baseline: Float = 0f,
    val rawScale: Float = 0f,
    val smoothedScale: Float = 0f,
    val smoothedRatio: Float = 0f,
    val rawRatio: Float = 0f,
    val downConfirm: Int = 0,
    val upConfirm: Int = 0,
    val calibrationSamples: Int = 0,
    val sampleDeltaMs: Long = 0L,
    val lastSampleAtMs: Long = 0L,
    val downRatio: Float = Sensitivity.BALANCED.downRatio,
    val upRatio: Float = Sensitivity.BALANCED.upRatio,
    val confirmFrames: Int = Sensitivity.BALANCED.confirmFrames,
    val confirmMinMs: Long = Sensitivity.BALANCED.confirmMinMs,
)

/**
 * Detailed result of one [RepCounter.onSampleDetailed] call. This is what the temporary detector
 * telemetry recorder stores for each analysed frame; [repCounted] mirrors the integer returned by
 * [RepCounter.onSample].
 */
data class CounterSample(
    val timestampMs: Long,
    val dtMs: Long,
    val faceFound: Boolean,
    val validFace: Boolean,
    val rawScale: Float,
    val smoothedScale: Float,
    val baseline: Float,
    val smoothedRatio: Float,
    val rawRatio: Float,
    val phase: TrackingPhase,
    val depth: Float,
    val downConfirm: Int,
    val upConfirm: Int,
    val calibrationProgress: Float,
    val calibrationSamples: Int,
    val baselineDrifted: Boolean,
    val repCounted: Boolean,
    val downRatio: Float,
    val upRatio: Float,
    val confirmFrames: Int,
    val confirmMinMs: Long,
    val cooldownMs: Long,
    val elapsedSinceLastRepMs: Long?,
) {
    val downThreshold: Float get() = baseline * downRatio
    val upThreshold: Float get() = baseline * upRatio
}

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
 *    current raw sample must clear the threshold for `confirmFrames` valid frames spanning at
 *    least `confirmMinMs`, so fast spikes and down-up glitches are rejected at any sample rate;
 *  - DOWN: returning below B * upRatio (both smoothed and raw) emits a rep and returns to UP.
 *    A peak-relative fallback (well below the deepest DOWN reading) recovers reps when the top
 *    baseline drifted; a short face-loss gap does not throw away pending confirmations, and
 *    baseline drift is delta-capped so one low post-gap reading cannot collapse it;
 *  - while UP, B slowly follows smaller readings and gently adapts upward at calm top plateaus,
 *    remaining below the down-confirmation zone.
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
        const val FACE_LOSS_RESET_MS = 1_500L
        const val CONFIRM_RESUME_MS = 1_000L
        const val UP_CONFIRM_FRAMES = 1
        /** Minimum time spent in DOWN before a return can count; rejects quick head/chin dips. */
        const val MIN_DOWN_DWELL_MS = 480L
        const val BASELINE_DRIFT = 0.06f
        const val BASELINE_DRIFT_UP = 0.02f
        const val MAX_DRIFT_DELTA_MS = 150L
        const val DRIFT_GAP_SKIP_MS = 250L
        /**
         * Upward baseline drift only follows calm top settling, never an active descent. Keeping
         * this well above the up line (instead of just below the down line) stops the baseline
         * from chasing a slow head/torso descent and masking a real push-up.
         */
        const val UP_DRIFT_CEILING_MARGIN = 0.10f
        /** Ratio above the up line where active descent evidence begins for the DOWN dwell timer. */
        const val DESCENT_START_MARGIN = 0.06f
        const val PEAK_RETURN_RATIO = 0.55f
        const val PEAK_REANCHOR = 0.25f
        const val MIN_SCALE = 0.01f
    }

    private var sensitivity: Sensitivity = initialSensitivity
    private var diagnosticsEnabled: Boolean = false
    private var enabled: Boolean = true
    private var calibrated: Boolean = false
    private var calibrationStartMs: Long = 0L
    private val calibrationSamples = ArrayList<Float>(16)
    private var baseline: Float = 0f
    private var smoothed: Float = 0f
    private var hasSmoothed: Boolean = false
    private var lastSmoothedAtMs: Long = Long.MIN_VALUE
    private var lastSampleTimestampMs: Long = 0L
    private var phase: TrackingPhase = TrackingPhase.CALIBRATING
    private var faceFound: Boolean = false
    private var lastFaceAt: Long = 0L
    private var upConfirm: Int = 0
    private var upConfirmStartMs: Long = 0L
    private var downConfirm: Int = 0
    private var downConfirmStartMs: Long = 0L
    private var lastConfirmAtMs: Long = 0L
    private var downEnteredAtMs: Long = 0L
    private var descentStartedAtMs: Long = 0L
    private var lastRepAt: Long = Long.MIN_VALUE
    private var depth: Float = 0f
    private var peakSmoothed: Float = 0f

    private val _state = MutableStateFlow(TrackingState())
    val state: StateFlow<TrackingState> = _state.asStateFlow()

    @Synchronized
    fun setSensitivity(value: Sensitivity) {
        sensitivity = value
    }

    /**
     * Enables per-sample diagnostic fields in [TrackingState] for the review overlay. When off,
     * diagnostics stay at default values so normal workouts do not recompose on every frame.
     */
    @Synchronized
    fun setDiagnosticsEnabled(enabled: Boolean) {
        diagnosticsEnabled = enabled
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
        lastSampleTimestampMs = 0L
        phase = TrackingPhase.CALIBRATING
        faceFound = false
        lastFaceAt = 0L
        upConfirm = 0
        upConfirmStartMs = 0L
        downConfirm = 0
        downConfirmStartMs = 0L
        lastConfirmAtMs = 0L
        downEnteredAtMs = 0L
        descentStartedAtMs = 0L
        lastRepAt = Long.MIN_VALUE
        depth = 0f
        peakSmoothed = 0f
        _state.value = emptyState(enabled = true)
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
        lastSampleTimestampMs = 0L
        phase = TrackingPhase.CALIBRATING
        faceFound = false
        lastFaceAt = 0L
        upConfirm = 0
        upConfirmStartMs = 0L
        downConfirm = 0
        downConfirmStartMs = 0L
        lastConfirmAtMs = 0L
        downEnteredAtMs = 0L
        descentStartedAtMs = 0L
        lastRepAt = Long.MIN_VALUE
        depth = 0f
        peakSmoothed = 0f
        _state.value = emptyState(enabled = false)
    }

    private fun emptyState(enabled: Boolean): TrackingState = TrackingState(
        enabled = enabled,
        phase = TrackingPhase.CALIBRATING,
        downRatio = sensitivity.downRatio,
        upRatio = sensitivity.upRatio,
        confirmFrames = sensitivity.confirmFrames,
        confirmMinMs = sensitivity.confirmMinMs,
    )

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
        return if (onSampleDetailed(isFaceFound, faceScale, timestampMs).repCounted) 1 else 0
    }

    /**
     * Same state machine as [onSample] but returns the complete per-frame diagnostic record for the
     * review overlay and telemetry recorder.
     */
    @Synchronized
    fun onSampleDetailed(isFaceFound: Boolean, faceScale: Float, timestampMs: Long): CounterSample {
        if (!enabled) {
            return CounterSample(
                timestampMs = timestampMs,
                dtMs = 0L,
                faceFound = false,
                validFace = false,
                rawScale = 0f,
                smoothedScale = 0f,
                baseline = 0f,
                smoothedRatio = 0f,
                rawRatio = 0f,
                phase = TrackingPhase.CALIBRATING,
                depth = 0f,
                downConfirm = 0,
                upConfirm = 0,
                calibrationProgress = 0f,
                calibrationSamples = 0,
                baselineDrifted = false,
                repCounted = false,
                downRatio = sensitivity.downRatio,
                upRatio = sensitivity.upRatio,
                confirmFrames = sensitivity.confirmFrames,
                confirmMinMs = sensitivity.confirmMinMs,
                cooldownMs = sensitivity.cooldownMs,
                elapsedSinceLastRepMs = null,
            )
        }

        val dtMs = if (lastSampleTimestampMs == 0L) {
            0L
        } else {
            (timestampMs - lastSampleTimestampMs).coerceAtLeast(0L)
        }
        lastSampleTimestampMs = timestampMs

        val validScale = isFaceFound && faceScale.isFinite() && faceScale > 0f
        if (!validScale) {
            faceFound = false
            if (calibrated) {
                // Losing the face for 1.5 s cancels any in-progress DOWN without counting.
                if (phase == TrackingPhase.DOWN && timestampMs - lastFaceAt >= FACE_LOSS_RESET_MS) {
                    phase = TrackingPhase.UP
                    downEnteredAtMs = 0L
                    descentStartedAtMs = 0L
                    depth = 0f
                    peakSmoothed = 0f
                    upConfirm = 0
                    upConfirmStartMs = 0L
                    downConfirm = 0
                    downConfirmStartMs = 0L
                    lastConfirmAtMs = 0L
                } else if (phase == TrackingPhase.UP) {
                    depth = (depth * 0.75f) - 0.02f
                    if (depth < 0f) depth = 0f
                }
                // Keep pending confirmations across short face-loss gaps (the detector often loses
                // a very close face at the bottom of a push-up) but reset them on a long gap.
                if (lastConfirmAtMs != 0L &&
                    timestampMs - lastConfirmAtMs > CONFIRM_RESUME_MS
                ) {
                    upConfirm = 0
                    upConfirmStartMs = 0L
                    downConfirm = 0
                    downConfirmStartMs = 0L
                    descentStartedAtMs = 0L
                    lastConfirmAtMs = 0L
                }
                val sample = CounterSample(
                    timestampMs = timestampMs,
                    dtMs = dtMs,
                    faceFound = false,
                    validFace = false,
                    rawScale = 0f,
                    smoothedScale = if (hasSmoothed) smoothed else 0f,
                    baseline = baseline,
                    smoothedRatio = if (baseline > 0f && hasSmoothed) smoothed / baseline else 0f,
                    rawRatio = 0f,
                    phase = phase,
                    depth = depth,
                    downConfirm = downConfirm,
                    upConfirm = upConfirm,
                    calibrationProgress = 1f,
                    calibrationSamples = calibrationSamples.size,
                    baselineDrifted = false,
                    repCounted = false,
                    downRatio = sensitivity.downRatio,
                    upRatio = sensitivity.upRatio,
                    confirmFrames = sensitivity.confirmFrames,
                    confirmMinMs = sensitivity.confirmMinMs,
                    cooldownMs = sensitivity.cooldownMs,
                    elapsedSinceLastRepMs = elapsedSinceLastRep(timestampMs),
                )
                publish(sample)
                return sample
            } else {
                // Keep any calibration samples already collected; the window completes once the
                // face returns and enough valid samples + elapsed time exist.
                val sample = CounterSample(
                    timestampMs = timestampMs,
                    dtMs = dtMs,
                    faceFound = false,
                    validFace = false,
                    rawScale = 0f,
                    smoothedScale = 0f,
                    baseline = 0f,
                    smoothedRatio = 0f,
                    rawRatio = 0f,
                    phase = TrackingPhase.CALIBRATING,
                    depth = 0f,
                    downConfirm = 0,
                    upConfirm = 0,
                    calibrationProgress = calibrationProgress(timestampMs),
                    calibrationSamples = calibrationSamples.size,
                    baselineDrifted = false,
                    repCounted = false,
                    downRatio = sensitivity.downRatio,
                    upRatio = sensitivity.upRatio,
                    confirmFrames = sensitivity.confirmFrames,
                    confirmMinMs = sensitivity.confirmMinMs,
                    cooldownMs = sensitivity.cooldownMs,
                    elapsedSinceLastRepMs = elapsedSinceLastRep(timestampMs),
                )
                publish(sample)
                return sample
            }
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
                lastConfirmAtMs = timestampMs
                downEnteredAtMs = 0L
                descentStartedAtMs = 0L
                lastRepAt = Long.MIN_VALUE
                lastFaceAt = timestampMs
                depth = 0f
                peakSmoothed = 0f
                val sample = CounterSample(
                    timestampMs = timestampMs,
                    dtMs = dtMs,
                    faceFound = true,
                    validFace = true,
                    rawScale = faceScale,
                    smoothedScale = smoothed,
                    baseline = baseline,
                    smoothedRatio = 1f,
                    rawRatio = faceScale / baseline,
                    phase = TrackingPhase.UP,
                    depth = 0f,
                    downConfirm = 0,
                    upConfirm = 0,
                    calibrationProgress = 1f,
                    calibrationSamples = calibrationSamples.size,
                    baselineDrifted = false,
                    repCounted = false,
                    downRatio = sensitivity.downRatio,
                    upRatio = sensitivity.upRatio,
                    confirmFrames = sensitivity.confirmFrames,
                    confirmMinMs = sensitivity.confirmMinMs,
                    cooldownMs = sensitivity.cooldownMs,
                    elapsedSinceLastRepMs = null,
                )
                publish(sample)
                return sample
            }
            val sample = CounterSample(
                timestampMs = timestampMs,
                dtMs = dtMs,
                faceFound = true,
                validFace = true,
                rawScale = faceScale,
                smoothedScale = 0f,
                baseline = 0f,
                smoothedRatio = 0f,
                rawRatio = 0f,
                phase = TrackingPhase.CALIBRATING,
                depth = 0f,
                downConfirm = 0,
                upConfirm = 0,
                calibrationProgress = progress,
                calibrationSamples = calibrationSamples.size,
                baselineDrifted = false,
                repCounted = false,
                downRatio = sensitivity.downRatio,
                upRatio = sensitivity.upRatio,
                confirmFrames = sensitivity.confirmFrames,
                confirmMinMs = sensitivity.confirmMinMs,
                cooldownMs = sensitivity.cooldownMs,
                elapsedSinceLastRepMs = null,
            )
            publish(sample)
            return sample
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
        var drifted = false
        when (phase) {
            TrackingPhase.UP -> {
                // Track the true top position in both directions, but only on normal frame spacing
                // and outside the down-confirmation zone. Capping the drift delta stops a long
                // face-loss gap plus one low reading from collapsing the baseline.
                if (deltaMs > 0L && deltaMs <= DRIFT_GAP_SKIP_MS) {
                    val driftDelta = deltaMs.coerceAtMost(MAX_DRIFT_DELTA_MS)
                    if (smoothed < baseline) {
                        baseline += scaledFactor(BASELINE_DRIFT, driftDelta) * (smoothed - baseline)
                        baseline = baseline.coerceAtLeast(MIN_SCALE)
                        drifted = true
                    } else if (downConfirm == 0 &&
                        smoothed / baseline < sensitivity.upRatio + UP_DRIFT_CEILING_MARGIN
                    ) {
                        baseline += scaledFactor(BASELINE_DRIFT_UP, driftDelta) * (smoothed - baseline)
                        drifted = true
                    }
                }
                val ratio = smoothed / baseline
                val rawRatio = faceScale / baseline
                val descentThreshold = sensitivity.upRatio + DESCENT_START_MARGIN
                if (descentStartedAtMs == 0L && (ratio > descentThreshold || rawRatio > descentThreshold)) {
                    descentStartedAtMs = timestampMs
                } else if (downConfirm == 0 && ratio < sensitivity.upRatio && rawRatio < sensitivity.upRatio) {
                    descentStartedAtMs = 0L
                }
                // Raw samples build the confirmation count immediately (important at ~10 fps
                // where the smoothed signal lags by one frame), and entry into DOWN still
                // requires the smoothed signal to agree. Two-frame glitches stay rejected by the
                // frame/time windows, and quick chin/head dips are then rejected by the dwell.
                if (rawRatio > sensitivity.downRatio) {
                    if (downConfirm == 0) downConfirmStartMs = timestampMs
                    downConfirm += 1
                    lastConfirmAtMs = timestampMs
                    if (ratio > sensitivity.downRatio &&
                        downConfirmationReached(downConfirm, downConfirmStartMs, timestampMs) &&
                        cooldownElapsed(timestampMs)
                    ) {
                        phase = TrackingPhase.DOWN
                        downConfirm = 0
                        downConfirmStartMs = 0L
                        upConfirm = 0
                        upConfirmStartMs = 0L
                        downEnteredAtMs = timestampMs
                        if (descentStartedAtMs == 0L) descentStartedAtMs = timestampMs
                        depth = 1f
                        peakSmoothed = smoothed
                        lastConfirmAtMs = timestampMs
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
                if (peakSmoothed <= 0f || smoothed > peakSmoothed) {
                    peakSmoothed = smoothed
                }
                val baseReturn = ratio < sensitivity.upRatio && rawRatio < sensitivity.upRatio
                // Fallback for a top baseline that drifted low: a deep descent returning well
                // below its peak is still a completed rep even if it sits above B * upRatio.
                val peakThreshold = peakSmoothed * PEAK_RETURN_RATIO
                val peakReturn = peakSmoothed > 0f &&
                    smoothed < peakThreshold &&
                    faceScale < peakThreshold
                if (baseReturn || peakReturn) {
                    val descentStart = if (descentStartedAtMs != 0L) descentStartedAtMs else downEnteredAtMs
                    if (timestampMs - descentStart < MIN_DOWN_DWELL_MS) {
                        // A quick bob down and straight back up (for example a chin/head dip) is
                        // cancelled instead of being counted once the dwell window would pass.
                        phase = TrackingPhase.UP
                        downEnteredAtMs = 0L
                        descentStartedAtMs = 0L
                        upConfirm = 0
                        upConfirmStartMs = 0L
                        downConfirm = 0
                        downConfirmStartMs = 0L
                        peakSmoothed = 0f
                        depth = ((ratio - 1f) / (sensitivity.downRatio - 1f)).coerceIn(0f, 1f)
                    } else {
                        if (upConfirm == 0) upConfirmStartMs = timestampMs
                        upConfirm += 1
                        lastConfirmAtMs = timestampMs
                        if (upConfirm >= UP_CONFIRM_FRAMES) {
                            counted = 1
                            lastRepAt = timestampMs
                            phase = TrackingPhase.UP
                            downEnteredAtMs = 0L
                            descentStartedAtMs = 0L
                            upConfirm = 0
                            upConfirmStartMs = 0L
                            downConfirm = 0
                            downConfirmStartMs = 0L
                            if (peakReturn && !baseReturn) {
                                baseline = (baseline + PEAK_REANCHOR * (smoothed - baseline))
                                    .coerceAtLeast(MIN_SCALE)
                            }
                            val finalRatio = smoothed / baseline
                            depth = ((finalRatio - 1f) / (sensitivity.downRatio - 1f)).coerceIn(0f, 1f)
                            peakSmoothed = 0f
                        }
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

        val finalRatio = if (baseline > 0f) smoothed / baseline else 0f
        val finalRawRatio = if (baseline > 0f) faceScale / baseline else 0f
        val sample = CounterSample(
            timestampMs = timestampMs,
            dtMs = dtMs,
            faceFound = true,
            validFace = true,
            rawScale = faceScale,
            smoothedScale = smoothed,
            baseline = baseline,
            smoothedRatio = finalRatio,
            rawRatio = finalRawRatio,
            phase = phase,
            depth = depth,
            downConfirm = downConfirm,
            upConfirm = upConfirm,
            calibrationProgress = 1f,
            calibrationSamples = calibrationSamples.size,
            baselineDrifted = drifted,
            repCounted = counted > 0,
            downRatio = sensitivity.downRatio,
            upRatio = sensitivity.upRatio,
            confirmFrames = sensitivity.confirmFrames,
            confirmMinMs = sensitivity.confirmMinMs,
            cooldownMs = sensitivity.cooldownMs,
            elapsedSinceLastRepMs = elapsedSinceLastRep(timestampMs),
        )
        publish(sample)
        return sample
    }

    private fun calibrationProgress(timestampMs: Long): Float {
        if (calibrationSamples.isEmpty()) return 0f
        val elapsed = (timestampMs - calibrationStartMs).coerceAtLeast(0L)
        return minOf(
            calibrationSamples.size.toFloat() / MIN_CALIBRATION_SAMPLES.toFloat(),
            elapsed.toFloat() / CALIBRATION_MS.toFloat(),
        ).coerceIn(0f, 1f)
    }

    private fun elapsedSinceLastRep(timestampMs: Long): Long? =
        if (lastRepAt == Long.MIN_VALUE) null else (timestampMs - lastRepAt).coerceAtLeast(0L)

    private fun publish(sample: CounterSample) {
        val showDiagnostics = diagnosticsEnabled
        _state.value = TrackingState(
            enabled = enabled,
            phase = sample.phase,
            faceFound = sample.faceFound,
            depth = sample.depth.coerceIn(0f, 1f),
            calibratingProgress = sample.calibrationProgress.coerceIn(0f, 1f),
            baseline = sample.baseline,
            rawScale = if (showDiagnostics) sample.rawScale else 0f,
            smoothedScale = if (showDiagnostics) sample.smoothedScale else 0f,
            smoothedRatio = if (showDiagnostics) sample.smoothedRatio else 0f,
            rawRatio = if (showDiagnostics) sample.rawRatio else 0f,
            downConfirm = if (showDiagnostics) sample.downConfirm else 0,
            upConfirm = if (showDiagnostics) sample.upConfirm else 0,
            calibrationSamples = if (showDiagnostics) sample.calibrationSamples else 0,
            sampleDeltaMs = if (showDiagnostics) sample.dtMs else 0L,
            lastSampleAtMs = if (showDiagnostics) sample.timestampMs else 0L,
            downRatio = sensitivity.downRatio,
            upRatio = sensitivity.upRatio,
            confirmFrames = sensitivity.confirmFrames,
            confirmMinMs = sensitivity.confirmMinMs,
        )
    }

    private fun downConfirmationReached(count: Int, startMs: Long, timestampMs: Long): Boolean {
        if (count < sensitivity.confirmFrames) return false
        return timestampMs - startMs >= sensitivity.confirmMinMs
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

    private fun median(values: List<Float>): Float {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2f
    }
}
