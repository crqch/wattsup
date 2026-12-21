package com.wattsup.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.TrackingPhase
import com.wattsup.app.domain.TrackingState
import com.wattsup.app.ui.components.CircleIconButton
import com.wattsup.app.ui.components.GhostTextButton
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.PillStyle
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.components.RollingNumber
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.ui.theme.WorkoutBg
import com.wattsup.app.ui.theme.WorkoutDanger
import com.wattsup.app.ui.theme.WorkoutDock
import com.wattsup.app.ui.theme.WorkoutGlass
import com.wattsup.app.ui.theme.WorkoutGlassBorder
import com.wattsup.app.ui.theme.WorkoutMuted
import com.wattsup.app.ui.theme.WorkoutText
import com.wattsup.app.ui.theme.WorkoutVolt
import com.wattsup.app.util.AppHaptics
import com.wattsup.app.util.formatCountdown
import com.wattsup.app.util.formatTimer
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Hold duration for finishing a set or confirming the end of a session. */
const val HOLD_TO_FINISH_MS = 1_500L

private val ReviewTextStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Medium,
    fontSize = 9.sp,
    lineHeight = 12.sp,
    letterSpacing = 0.1.sp,
)

private fun reviewFloat(value: Float, digits: Int): String =
    String.format(Locale.US, "%.${digits}f", value)

/**
 * Stateless full-screen workout UI. Sits on a fixed near-black palette so the camera preview,
 * oversized live count and volt depth meter stay legible in both app themes.
 */
@Composable
fun WorkoutScreen(
    active: ActiveWorkout,
    tracking: TrackingState,
    cameraActive: Boolean,
    cameraSupported: Boolean = true,
    showCameraNudge: Boolean,
    nudgeText: String,
    nudgeActionLabel: String?,
    onNudgeAction: () -> Unit,
    onToggleCamera: () -> Unit,
    onTogglePause: () -> Unit,
    onAddRep: () -> Unit,
    onFinishSet: () -> Unit,
    onAddRest: () -> Unit,
    onSkipRest: () -> Unit,
    onFinishWorkout: () -> Unit,
    onSkipPrepare: () -> Unit = {},
    modifier: Modifier = Modifier,
    preview: (@Composable () -> Unit)? = null,
    hapticsEnabled: Boolean = true,
    reviewOverlay: Boolean = false,
    reviewRecording: Boolean = false,
    reviewSampleCount: Int = 0,
) {
    val context = LocalContext.current
    val haptics = remember(context) { AppHaptics(context) }
    var showFinishDialog by rememberSaveable { mutableStateOf(false) }
    // Navigating back while a session is active opens a confirmation overlay instead of ending
    // the workout. Finishing from the overlay uses the hold action, never a single tap.
    BackHandler(enabled = !showFinishDialog) { showFinishDialog = true }
    val requestFinish: () -> Unit = { showFinishDialog = true }
    // 0 = normal, 1 = recessed behind the finish drawer. Driven by the drawer's drag/animation.
    val finishBackdrop = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(active.repPulse) {
        if (active.repPulse > 0 && !active.preparing && hapticsEnabled) {
            haptics.repTick()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WorkoutBg),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("workoutScaledContent")
                .graphicsLayer {
                    val fraction = finishBackdrop.floatValue.coerceIn(0f, 1f)
                    val scale = 1f - 0.08f * fraction
                    scaleX = scale
                    scaleY = scale
                    shape = RoundedCornerShape(24.dp * fraction)
                    clip = fraction > 0f
                },
        ) {
            if (preview != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.40f),
                ) {
                    preview()
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to WorkoutBg.copy(alpha = 0.18f),
                                    0.42f to WorkoutBg.copy(alpha = 0.40f),
                                    0.78f to WorkoutBg.copy(alpha = 0.86f),
                                    1.0f to WorkoutBg.copy(alpha = 0.97f),
                                ),
                            ),
                        ),
                )
            } else {
                RadialGlow(
                    modifier = Modifier.matchParentSize(),
                    color = WorkoutVolt,
                    alpha = 0.10f,
                    centerXFraction = 0.5f,
                    centerYFraction = 0.36f,
                    radiusFraction = 0.62f,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                WorkoutTopBar(
                    active = active,
                    tracking = tracking,
                    cameraActive = cameraActive,
                    cameraSupported = cameraSupported,
                    onToggleCamera = onToggleCamera,
                    onRequestFinish = requestFinish,
                )

                if (showCameraNudge) {
                    CameraNudge(
                        text = nudgeText,
                        actionLabel = nudgeActionLabel,
                        onAction = onNudgeAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (active.preparing) {
                        PrepareCenterStage(active = active, cameraSupported = cameraSupported)
                    } else {
                        WorkoutCenterStage(
                            active = active,
                            tracking = tracking,
                            cameraActive = cameraActive,
                            cameraSupported = cameraSupported,
                        )
                    }
                }

                when {
                    active.preparing -> PrepareDock(
                        onSkipPrepare = onSkipPrepare,
                        cameraSupported = cameraSupported,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )

                    active.resting -> RestSheet(
                        active = active,
                        onAddRest = onAddRest,
                        onSkipRest = {
                            if (hapticsEnabled) haptics.controlTick()
                            onSkipRest()
                        },
                        onFinishWorkout = requestFinish,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )

                    else -> WorkoutDock(
                        active = active,
                        onTogglePause = {
                            if (hapticsEnabled) haptics.controlTick()
                            onTogglePause()
                        },
                        onAddRep = onAddRep,
                        onFinishSet = onFinishSet,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }

            if (reviewOverlay) {
                DetectorReviewOverlay(
                    active = active,
                    tracking = tracking,
                    recording = reviewRecording,
                    sampleCount = reviewSampleCount,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 62.dp, start = 12.dp, end = 12.dp),
                )
            }
        }

        if (showFinishDialog) {
            FinishSessionOverlay(
                active = active,
                onKeepGoing = {
                    finishBackdrop.floatValue = 0f
                    showFinishDialog = false
                },
                onConfirmFinish = {
                    finishBackdrop.floatValue = 0f
                    showFinishDialog = false
                    onFinishWorkout()
                },
                hapticsEnabled = hapticsEnabled,
                onBackdropFraction = { fraction ->
                    finishBackdrop.floatValue = fraction.coerceIn(0f, 1f)
                },
            )
        }
    }
}

/**
 * Temporary debug overlay showing the live face-scale signal, baseline, thresholds and
 * confirmation counters. Makes it obvious why a return to the top position does or does not close
 * a rep. Only shown when detector review is enabled in a debug build.
 */
@Composable
private fun DetectorReviewOverlay(
    active: ActiveWorkout,
    tracking: TrackingState,
    recording: Boolean,
    sampleCount: Int,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val phase = tracking.phase
    val baseline = tracking.baseline
    val fps = if (tracking.sampleDeltaMs > 0L) 1000f / tracking.sampleDeltaMs else 0f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xD90A0C09), shape)
            .border(1.dp, WorkoutGlassBorder, shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("DETECTOR REVIEW", color = WorkoutVolt, style = ReviewTextStyle)
            Text(
                text = if (recording) "● REC $sampleCount" else "OVERLAY ONLY",
                color = if (recording) WorkoutVolt else WorkoutMuted,
                style = ReviewTextStyle,
            )
        }
        Spacer(Modifier.height(4.dp))
        val statusLine = when {
            active.paused -> "paused · samples skipped"
            active.resting -> "resting · samples skipped"
            active.preparing -> "preparing · tracker idle"
            phase == TrackingPhase.CALIBRATING ->
                "calibrating ${(tracking.calibratingProgress * 100f).toInt()}% · samples ${tracking.calibrationSamples}" +
                    if (tracking.faceFound) "" else " · no face"
            !tracking.faceFound -> "phase ${phase.name} · NO FACE · confirmations reset"
            else -> "phase ${phase.name} · face · ${reviewFloat(fps, 1)} fps · dt ${tracking.sampleDeltaMs}ms"
        }
        Text(
            text = statusLine,
            color = when {
                !tracking.faceFound && phase != TrackingPhase.CALIBRATING -> WorkoutDanger
                phase == TrackingPhase.UP -> WorkoutVolt
                else -> WorkoutText
            },
            style = ReviewTextStyle,
        )
        if (phase != TrackingPhase.CALIBRATING && baseline > 0f) {
            Text(
                text = "raw ${reviewFloat(tracking.rawScale, 5)}  smooth ${reviewFloat(tracking.smoothedScale, 5)}  base ${reviewFloat(baseline, 5)}",
                color = WorkoutMuted,
                style = ReviewTextStyle,
            )
            Text(
                text = "ratio ${reviewFloat(tracking.smoothedRatio, 4)}x  raw ${reviewFloat(tracking.rawRatio, 4)}x  down>${reviewFloat(tracking.downRatio, 3)}x  up<${reviewFloat(tracking.upRatio, 3)}x",
                color = WorkoutMuted,
                style = ReviewTextStyle,
            )
        }
        if (!active.paused && !active.resting && !active.preparing) {
            when (phase) {
                TrackingPhase.DOWN -> {
                    val smoothOk = tracking.faceFound && tracking.smoothedRatio > 0f &&
                        tracking.smoothedRatio < tracking.upRatio
                    val rawOk = tracking.faceFound && tracking.rawRatio > 0f &&
                        tracking.rawRatio < tracking.upRatio
                    Text(
                        text = "UP CHECK  smooth ${if (smoothOk) "ok" else "FAIL"}  raw ${if (rawOk) "ok" else "FAIL"}  upConf ${tracking.upConfirm}/${tracking.confirmFrames}",
                        color = if (smoothOk && rawOk) WorkoutVolt else WorkoutDanger,
                        style = ReviewTextStyle,
                    )
                    when {
                        !tracking.faceFound -> Text(
                            text = "face lost: confirmations reset; 1.5s without face cancels DOWN",
                            color = WorkoutDanger,
                            style = ReviewTextStyle,
                        )
                        !smoothOk || !rawOk -> {
                            val over = maxOf(tracking.smoothedRatio, tracking.rawRatio) - tracking.upRatio
                            Text(
                                text = "above up line by ${reviewFloat(over, 4)}x: both smooth and raw must be < ${reviewFloat(tracking.upRatio, 3)}x",
                                color = WorkoutDanger,
                                style = ReviewTextStyle,
                            )
                            Text(
                                text = "baseline never drifts up; if your top reading is above baseline this rep stays open",
                                color = WorkoutMuted,
                                style = ReviewTextStyle,
                            )
                        }
                        tracking.upConfirm < tracking.confirmFrames -> Text(
                            text = "in range: hold top to confirm ${tracking.upConfirm}/${tracking.confirmFrames}",
                            color = WorkoutMuted,
                            style = ReviewTextStyle,
                        )
                        else -> Text(
                            text = "confirming rep return…",
                            color = WorkoutVolt,
                            style = ReviewTextStyle,
                        )
                    }
                }
                TrackingPhase.UP -> {
                    val smoothOk = tracking.faceFound && tracking.smoothedRatio > tracking.downRatio
                    val rawOk = tracking.faceFound && tracking.rawRatio > tracking.downRatio
                    Text(
                        text = "DOWN CHECK smooth ${if (smoothOk) "ok" else "—"} raw ${if (rawOk) "ok" else "—"}  downConf ${tracking.downConfirm}/${tracking.confirmFrames} (${tracking.confirmMinMs}ms)  depth ${reviewFloat(tracking.depth, 2)}",
                        color = if (smoothOk && rawOk) WorkoutVolt else WorkoutMuted,
                        style = ReviewTextStyle,
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun WorkoutTopBar(
    active: ActiveWorkout,
    tracking: TrackingState,
    cameraActive: Boolean,
    cameraSupported: Boolean,
    onToggleCamera: () -> Unit,
    onRequestFinish: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(78.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            PillButton(
                text = "stop",
                onClick = onRequestFinish,
                style = PillStyle.Glass,
                height = 46.dp,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                modifier = Modifier.semantics { contentDescription = "end workout" },
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RollingNumber(
                value = active.setNumber,
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    letterSpacing = 1.7.sp,
                ),
                color = WorkoutText,
                durationMs = 320,
                formatter = { String.format(Locale.US, "SET %02d", it) },
            )
            Spacer(Modifier.height(5.dp))
            TrackingStatus(
                active = active,
                tracking = tracking,
                cameraActive = cameraActive,
                cameraSupported = cameraSupported,
            )
        }
        Box(
            modifier = Modifier.width(78.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (cameraSupported) {
                CircleIconButton(
                    icon = if (cameraActive) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                    contentDescription = if (cameraActive) "turn camera off" else "turn camera on",
                    onClick = onToggleCamera,
                    containerColor = WorkoutGlass,
                    contentColor = if (cameraActive) WorkoutText else WorkoutMuted,
                    borderColor = WorkoutGlassBorder,
                    size = 46.dp,
                    iconSize = 22.dp,
                )
            }
        }
    }
}

private data class StatusVisual(val text: String, val accent: Boolean)

@Composable
private fun TrackingStatus(
    active: ActiveWorkout,
    tracking: TrackingState,
    cameraActive: Boolean,
    cameraSupported: Boolean,
) {
    val visual = when {
        active.preparing -> StatusVisual("get ready", accent = true)
        active.paused -> StatusVisual("paused", accent = false)
        active.resting -> StatusVisual("resting", accent = false)
        !cameraSupported -> StatusVisual("manual mode", accent = true)
        !cameraActive -> StatusVisual("camera off", accent = false)
        !tracking.enabled -> StatusVisual("camera off", accent = false)
        tracking.phase == TrackingPhase.CALIBRATING && tracking.faceFound ->
            StatusVisual("calibrating · hold your plank", accent = true)

        tracking.phase == TrackingPhase.CALIBRATING || tracking.phase == TrackingPhase.SEARCHING ->
            StatusVisual("find a spot for your phone", accent = false)

        tracking.faceFound -> StatusVisual("counting", accent = true)
        else -> StatusVisual("find a spot for your phone", accent = false)
    }
    Text(
        text = visual.text,
        color = if (visual.accent) WorkoutVolt else WorkoutMuted,
        style = TextStyle(
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            letterSpacing = 0.2.sp,
        ),
        maxLines = 1,
    )
}

@Composable
private fun CameraNudge(
    text: String,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = WorkoutMuted,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                letterSpacing = (-0.05).sp,
            ),
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        if (actionLabel != null) {
            GhostTextButton(
                text = actionLabel,
                onClick = onAction,
                color = WorkoutVolt,
                fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
private fun WorkoutCenterStage(
    active: ActiveWorkout,
    tracking: TrackingState,
    cameraActive: Boolean,
    cameraSupported: Boolean,
) {
    val countText = active.currentReps.toString()
    val heroSize = when {
        countText.length <= 2 -> 148.sp
        countText.length == 3 -> 124.sp
        countText.length == 4 -> 100.sp
        else -> 82.sp
    }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(active.repPulse) {
        if (active.repPulse > 0) {
            pop.snapTo(1f)
            pop.animateTo(1.10f, animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing))
            pop.animateTo(1f, animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f))
        }
    }
    val countColor = if (active.paused || active.resting) WorkoutText.copy(alpha = 0.45f) else WorkoutText
    val meterActive = cameraActive && tracking.enabled && !active.paused && !active.resting

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RollingNumber(
            value = active.currentReps,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Black,
                fontSize = heroSize,
                lineHeight = heroSize * 0.86f,
                letterSpacing = (-0.045f * heroSize.value).sp,
            ),
            color = countColor,
            modifier = Modifier.graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
            durationMs = 420,
            formatter = { it.toString() },
            contentDescription = active.currentReps.toString(),
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "TOTAL ",
                color = if (active.totalReps > 0) WorkoutText else WorkoutMuted,
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    letterSpacing = 1.8.sp,
                ),
            )
            RollingNumber(
                value = active.totalReps,
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    letterSpacing = 1.8.sp,
                ),
                color = if (active.totalReps > 0) WorkoutText else WorkoutMuted,
                durationMs = 380,
                formatter = { it.toString() },
            )
        }
        Spacer(Modifier.height(24.dp))
        val showDepthMeter = cameraSupported &&
            tracking.enabled &&
            !active.resting &&
            !active.paused &&
            !active.preparing
        if (showDepthMeter) {
            DepthMeter(
                depth = if (meterActive) tracking.depth else 0f,
                active = meterActive,
            )
        } else {
            Text(
                text = "TAP +1 FOR EVERY REP",
                color = WorkoutMuted,
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    letterSpacing = 1.6.sp,
                ),
            )
        }
    }
}

/** Eight symmetric energy bars that fill left-to-right as the tracked face nears the "down" line. */
@Composable
private fun DepthMeter(depth: Float, active: Boolean) {
    val barHeights = listOf(8.dp, 12.dp, 16.dp, 20.dp, 20.dp, 16.dp, 12.dp, 8.dp)
    val filledBars = if (active) (depth.coerceIn(0f, 1f) * barHeights.size).toInt() else 0
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        barHeights.forEachIndexed { index, barHeight ->
            val filled = index < filledBars
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(barHeight)
                    .background(
                        color = if (filled) WorkoutVolt else WorkoutText.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(percent = 50),
                    ),
            )
        }
    }
}

@Composable
private fun WorkoutDock(
    active: ActiveWorkout,
    onTogglePause: () -> Unit,
    onAddRep: () -> Unit,
    onFinishSet: () -> Unit,
    modifier: Modifier = Modifier,
    hapticsEnabled: Boolean = true,
) {
    val elapsedSeconds = (active.elapsedMs.coerceAtLeast(0L) / 1000L).toInt()
    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(percent = 50))
                    .background(WorkoutGlass)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = WorkoutMuted,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
                RollingNumber(
                    value = elapsedSeconds,
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.5.sp,
                    ),
                    color = WorkoutText,
                    durationMs = 250,
                    formatter = { formatTimer(it * 1000L) },
                )
            }
            if (active.paused) {
                Text(
                    text = "PAUSED",
                    color = WorkoutMuted,
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        letterSpacing = 1.3.sp,
                    ),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircleIconButton(
                icon = if (active.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                contentDescription = if (active.paused) "resume workout" else "pause workout",
                onClick = onTogglePause,
                containerColor = WorkoutGlass,
                contentColor = WorkoutText,
                borderColor = WorkoutGlassBorder,
                size = 56.dp,
                iconSize = 25.dp,
            )
            CircleIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "add a rep",
                onClick = onAddRep,
                containerColor = WorkoutGlass,
                contentColor = WorkoutText,
                borderColor = WorkoutGlassBorder,
                size = 56.dp,
                iconSize = 25.dp,
            )
            HoldPillButton(
                text = "finish set",
                onComplete = onFinishSet,
                enabled = active.canFinishSet,
                holdMillis = HOLD_TO_FINISH_MS,
                height = 58.dp,
                modifier = Modifier.weight(1f),
                hapticsEnabled = hapticsEnabled,
            )
        }
    }
}

@Composable
private fun RestSheet(
    active: ActiveWorkout,
    onAddRest: () -> Unit,
    onSkipRest: () -> Unit,
    onFinishWorkout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(32.dp)
    val loggedSet = active.completedSets.lastOrNull() ?: 0
    val loggedSetCount = (active.setNumber - 1).coerceAtLeast(0)
    val restSeconds = ceil(active.restRemainingMs.coerceAtLeast(0L) / 1000.0).toInt()
    val restDurationSeconds = (active.restMs.coerceAtLeast(0L) / 1000L).toInt()
    val rawProgress = (active.restRemainingMs / 30_000f).coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 240, easing = LinearEasing),
        label = "restProgress",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WorkoutDock.copy(alpha = 0.96f), shape)
            .border(1.dp, WorkoutGlassBorder, shape)
            .padding(horizontal = 22.dp, vertical = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "REST",
                    color = WorkoutVolt,
                    style = WattsType.label.copy(letterSpacing = 1.6.sp),
                )
                Spacer(Modifier.height(6.dp))
                RollingNumber(
                    value = loggedSetCount,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        lineHeight = 28.sp,
                        letterSpacing = (-0.7).sp,
                    ),
                    color = WorkoutText,
                    durationMs = 320,
                    formatter = { "set $it logged." },
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(percent = 50))
                    .background(WorkoutGlass)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = WorkoutVolt,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(4.dp))
                RollingNumber(
                    value = loggedSet,
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        letterSpacing = 0.4.sp,
                    ),
                    color = WorkoutText,
                    durationMs = 280,
                    formatter = { "$it reps" },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            RollingNumber(
                value = restSeconds,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = 64.sp,
                    lineHeight = 56.sp,
                    letterSpacing = (-2.6).sp,
                ),
                color = WorkoutText,
                modifier = Modifier.weight(1f),
                durationMs = 300,
                formatter = { formatCountdown(it * 1000L) },
            )
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 4.dp)) {
                Text(
                    text = "next set in",
                    color = WorkoutMuted,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                    ),
                )
                Spacer(Modifier.height(3.dp))
                RollingNumber(
                    value = restDurationSeconds,
                    style = WattsType.caption.copy(fontSize = 10.sp, lineHeight = 12.sp),
                    color = WorkoutMuted,
                    durationMs = 260,
                    formatter = { "rest ${formatTimer(it * 1000L)}" },
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(WorkoutText.copy(alpha = 0.12f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .background(WorkoutVolt, RoundedCornerShape(percent = 50)),
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton(
                text = "+30s",
                onClick = onAddRest,
                style = PillStyle.Glass,
                height = 52.dp,
                modifier = Modifier.weight(1f),
            )
            PillButton(
                text = "skip rest",
                onClick = onSkipRest,
                style = PillStyle.White,
                height = 52.dp,
                modifier = Modifier.weight(1.25f),
            )
        }
        Spacer(Modifier.height(4.dp))
        GhostTextButton(
            text = "finish workout",
            onClick = onFinishWorkout,
            color = WorkoutMuted,
            fontSize = 14.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun PrepareCenterStage(active: ActiveWorkout, cameraSupported: Boolean) {
    val seconds = ceil(active.prepareRemainingMs.coerceAtLeast(0L) / 1000.0).toInt().coerceAtLeast(1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "GET READY",
            color = WorkoutVolt,
            style = WattsType.label.copy(letterSpacing = 2.0.sp),
        )
        Spacer(Modifier.height(10.dp))
        RollingNumber(
            value = seconds,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Black,
                fontSize = 136.sp,
                lineHeight = 136.sp,
                letterSpacing = (-6).sp,
            ),
            color = WorkoutText,
            durationMs = 320,
            formatter = { it.toString() },
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = "get into plank position.",
            color = WorkoutText,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Bold,
                fontSize = 25.sp,
                lineHeight = 28.sp,
                letterSpacing = (-0.7).sp,
            ),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (cameraSupported) {
                "phone on the floor, facing you. counting starts in a moment."
            } else {
                "get set, then tap +1 after every rep. counting starts in a moment."
            },
            color = WorkoutMuted,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                letterSpacing = (-0.05).sp,
            ),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PrepareDock(
    onSkipPrepare: () -> Unit,
    cameraSupported: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(32.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WorkoutDock.copy(alpha = 0.94f), shape)
            .border(1.dp, WorkoutGlassBorder, shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "SET STARTS AUTOMATICALLY",
                color = WorkoutVolt,
                style = WattsType.label.copy(fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 1.3.sp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (cameraSupported) {
                    "hold your plank at the top position."
                } else {
                    "get comfortable and ready to count your reps."
                },
                color = WorkoutMuted,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                ),
            )
        }
        PillButton(
            text = "start now",
            onClick = onSkipPrepare,
            style = PillStyle.Glass,
            height = 46.dp,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/**
 * Pill button that only completes after a continuous hold of [holdMillis]. A soft volt fluid bloom
 * expands organically from the centre while the button gently compresses; releasing early drains
 * the fill back to zero. Disabled state removes pointer handling and exposes disabled semantics.
 */
@Composable
fun HoldPillButton(
    text: String,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    holdMillis: Long = HOLD_TO_FINISH_MS,
    height: Dp = 56.dp,
    hapticsEnabled: Boolean = true,
) {
    val context = LocalContext.current
    val haptics = remember(context) { AppHaptics(context) }
    val progress = remember { Animatable(0f) }
    val p = progress.value.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(percent = 50)
    val holdSeconds = (holdMillis / 1000f).let { if (it % 1f == 0f) it.toInt().toString() else String.format(Locale.US, "%.1f", it) }
    Box(
        modifier = modifier
            .graphicsLayer {
                val scale = 1f - 0.028f * p
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.35f)
            .heightIn(min = height)
            .clip(shape)
            .background(WorkoutText, shape)
            .drawBehind {
                if (p > 0f) {
                    drawFluidHoldFill(progress = p, fill = WorkoutVolt)
                }
            }
            .then(
                if (enabled) {
                    Modifier.pointerInput(holdMillis, hapticsEnabled, haptics) {
                        detectTapGestures(
                            onPress = {
                                var finished = false
                                progress.snapTo(0f)
                                coroutineScope {
                                    val pulseJob = launch {
                                        if (hapticsEnabled) {
                                            val pulseCount = (holdMillis / 180L).coerceIn(3L, 12L).toInt()
                                            val intervalMs = (holdMillis / pulseCount).coerceAtLeast(60L)
                                            for (index in 1..pulseCount) {
                                                haptics.holdPulse(
                                                    intensity = index.toFloat() / pulseCount,
                                                    enabled = hapticsEnabled,
                                                )
                                                delay(intervalMs)
                                            }
                                        }
                                    }
                                    val animationJob = launch {
                                        progress.animateTo(
                                            targetValue = 1f,
                                            animationSpec = tween(
                                                durationMillis = holdMillis.toInt(),
                                                easing = LinearEasing,
                                            ),
                                        )
                                        if (progress.value >= 1f) {
                                            finished = true
                                            pulseJob.cancel()
                                            if (hapticsEnabled) {
                                                haptics.cancel()
                                                haptics.holdComplete()
                                            }
                                            onComplete()
                                        }
                                    }
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        animationJob.cancel()
                                        pulseJob.cancel()
                                        if (!finished && hapticsEnabled) {
                                            haptics.cancel()
                                        }
                                    }
                                    if (finished) {
                                        progress.snapTo(0f)
                                    } else {
                                        progress.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                                        )
                                    }
                                }
                            },
                        )
                    }
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            AnimatedContent(
                targetState = if (p > 0.02f && enabled) "keep holding" else text,
                transitionSpec = {
                    (
                        slideInVertically(
                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                        ) { height -> height } +
                            fadeIn(tween(140))
                        ) togetherWith (
                        slideOutVertically(
                            animationSpec = tween(150, easing = FastOutSlowInEasing),
                        ) { height -> -height } +
                            fadeOut(tween(110))
                        ) using SizeTransform(clip = false)
                },
                label = "holdButtonLabel",
            ) { label ->
                Text(
                    text = label,
                    color = WorkoutBg,
                    style = WattsType.button.copy(fontSize = 16.sp),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "hold ${holdSeconds}s",
                color = WorkoutBg.copy(alpha = 0.55f),
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    letterSpacing = 0.3.sp,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Organic radial bloom used by the hold buttons instead of a hard left-to-right wipe. */
private fun DrawScope.drawFluidHoldFill(progress: Float, fill: Color) {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0f) return
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val eased = p * p * (3f - 2f * p)
    val maxRadius = sqrt(w * w + h * h) * 0.56f
    val baseRadius = maxRadius * (0.10f + eased * 0.90f)
    val phase = p * 4.4f
    val center = Offset(
        x = w * 0.5f + sin(phase * 1.7f) * w * 0.022f * (1f - eased * 0.65f),
        y = h * 0.5f + cos(phase * 1.3f) * h * 0.07f * (1f - eased * 0.7f),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to fill,
                0.68f to fill,
                0.86f to fill.copy(alpha = 0.95f),
                0.94f to fill.copy(alpha = 0.55f),
                1f to fill.copy(alpha = 0f),
            ),
            center = center,
            radius = baseRadius,
        ),
        radius = baseRadius,
        center = center,
    )
    // Two trailing lobes keep the advancing edge curved and liquid rather than a straight front.
    for (index in 0 until 2) {
        val direction = if (index == 0) -1f else 1f
        val lobePhase = p * (3.1f + index * 0.65f) + index * 1.7f
        val lobeCenter = Offset(
            x = center.x + direction * w * (0.09f + 0.34f * eased) * (0.7f + 0.3f * sin(lobePhase)),
            y = center.y + sin(lobePhase * 1.25f) * h * 0.20f * (1f - eased * 0.55f),
        )
        val lobeRadius = baseRadius * (0.56f + 0.09f * cos(lobePhase))
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to fill,
                    0.72f to fill,
                    0.90f to fill.copy(alpha = 0.78f),
                    1f to fill.copy(alpha = 0f),
                ),
                center = lobeCenter,
                radius = lobeRadius,
            ),
            radius = lobeRadius,
            center = lobeCenter,
        )
    }
    // Guarantee a fully opaque pill once the hold completes.
    if (p > 0.86f) {
        val settle = ((p - 0.86f) / 0.14f).coerceIn(0f, 1f)
        drawRect(color = fill.copy(alpha = settle), size = size)
    }
    // Soft glossy highlight skims the top of the liquid.
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.20f * p), Color.Transparent),
            center = Offset(w * 0.42f, h * 0.10f),
            radius = w * 0.34f,
        ),
        topLeft = Offset(w * 0.06f, -h * 0.26f),
        size = Size(w * 0.88f, h * 0.72f),
    )
}

/**
 * In-window finish-session drawer. Composed inside the workout screen instead of a separate
 * ModalBottomSheet/Dialog window so opening it reuses the existing composition and window with
 * no first-frame window setup lag behind the camera preview.
 */
@Composable
private fun FinishSessionOverlay(
    active: ActiveWorkout,
    onKeepGoing: () -> Unit,
    onConfirmFinish: () -> Unit,
    hapticsEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    onBackdropFraction: (Float) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    // 0 = fully open, 1 = fully below the screen edge. Drives both sheet slide and scrim fade.
    var sheetFraction by remember { mutableFloatStateOf(1f) }
    val sheetJob = remember { mutableStateOf<Job?>(null) }
    val scrimInteraction = remember { MutableInteractionSource() }

    fun animateSheet(target: Float, spec: androidx.compose.animation.core.AnimationSpec<Float>, then: (() -> Unit)? = null) {
        sheetJob.value?.cancel()
        sheetJob.value = scope.launch {
            animate(
                initialValue = sheetFraction,
                targetValue = target,
                animationSpec = spec,
            ) { value, _ ->
                sheetFraction = value
                onBackdropFraction(1f - value)
            }
            sheetFraction = target
            onBackdropFraction(1f - target)
            if (target >= 1f) then?.invoke()
        }
    }

    val closeSheet: (() -> Unit) -> Unit = { after ->
        animateSheet(
            target = 1f,
            spec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
            then = after,
        )
    }
    val dismiss: () -> Unit = { closeSheet(onKeepGoing) }

    LaunchedEffect(Unit) {
        animateSheet(
            target = 0f,
            spec = spring(dampingRatio = 0.88f, stiffness = 420f),
        )
    }

    val setCount = active.completedSets.size + if (active.currentReps > 0) 1 else 0
    val body = if (active.totalReps > 0) {
        val noun = if (active.totalReps == 1) "push-up" else "push-ups"
        val setNoun = if (setCount == 1) "set" else "sets"
        "you have ${active.totalReps} $noun in $setCount $setNoun logged. hold finish to save and see your summary, or keep going."
    } else {
        "nothing has been counted yet. hold finish to head home, or keep going."
    }
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = (1f - sheetFraction).coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = 0.58f))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClickLabel = "keep going",
                    onClick = dismiss,
                ),
        )
        PredictiveBackHandler(enabled = true) { backEvents ->
            sheetJob.value?.cancel()
            val start = sheetFraction
            try {
                backEvents.collect { event ->
                    val progress = event.progress.coerceIn(0f, 1f)
                    val preview = (start + (1f - start) * progress).coerceIn(0f, 1f)
                    sheetFraction = preview
                    onBackdropFraction(1f - preview)
                }
            } catch (cancelled: CancellationException) {
                animateSheet(
                    target = 0f,
                    spec = spring(dampingRatio = 0.9f, stiffness = 420f),
                )
                throw cancelled
            }
            closeSheet(onKeepGoing)
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = sheetFraction * size.height
                }
                .pointerInput(Unit) {
                    val velocityTracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            sheetJob.value?.cancel()
                            velocityTracker.resetTracking()
                            velocityTracker.addPosition(0L, offset)
                        },
                        onVerticalDrag = { change, dragAmount ->
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val heightPx = size.height.toFloat().coerceAtLeast(1f)
                            sheetFraction = (sheetFraction + dragAmount / heightPx).coerceIn(0f, 1f)
                            onBackdropFraction(1f - sheetFraction)
                        },
                        onDragEnd = {
                            val heightPx = size.height.toFloat().coerceAtLeast(1f)
                            val velocityFraction = runCatching {
                                velocityTracker.calculateVelocity().y / heightPx
                            }.getOrDefault(0f)
                            if (sheetFraction > 0.24f || velocityFraction > 1.1f) {
                                closeSheet(onKeepGoing)
                            } else {
                                animateSheet(
                                    target = 0f,
                                    spec = spring(dampingRatio = 0.9f, stiffness = 420f),
                                )
                            }
                        },
                        onDragCancel = {
                            animateSheet(
                                target = 0f,
                                spec = spring(dampingRatio = 0.9f, stiffness = 420f),
                            )
                        },
                    )
                }
                .testTag("finishSessionDrawer")
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(WorkoutDock)
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(top = 10.dp, bottom = 24.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 12.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .background(WorkoutMuted.copy(alpha = 0.55f), RoundedCornerShape(percent = 50)),
            )
            Text(
                text = if (active.totalReps > 0) "finish this session?" else "leave without a workout?",
                color = WorkoutText,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    lineHeight = 29.sp,
                    letterSpacing = (-0.7).sp,
                ),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = body,
                color = WorkoutMuted,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                ),
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PillButton(
                    text = "keep going",
                    onClick = dismiss,
                    style = PillStyle.Glass,
                    height = 54.dp,
                    modifier = Modifier.weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                )
                HoldPillButton(
                    text = "finish",
                    onComplete = { closeSheet(onConfirmFinish) },
                    holdMillis = HOLD_TO_FINISH_MS,
                    height = 54.dp,
                    modifier = Modifier.weight(1f),
                    hapticsEnabled = hapticsEnabled,
                )
            }
        }
    }
}
