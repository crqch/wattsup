package com.wattsup.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings as SystemSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.LinearEasing
import androidx.activity.compose.BackHandler
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.TrackingPhase
import com.wattsup.app.domain.TrackingState
import com.wattsup.app.ui.components.CircleIconButton
import com.wattsup.app.ui.components.FakeCameraPreview
import com.wattsup.app.ui.components.GhostTextButton
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.PillStyle
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.components.RollingNumber
import com.wattsup.app.ui.components.SignalRings
import com.wattsup.app.ui.components.WorkoutCameraPreview
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.ui.theme.WorkoutBg
import com.wattsup.app.ui.theme.WorkoutDanger
import com.wattsup.app.ui.theme.WorkoutDock
import com.wattsup.app.ui.theme.WorkoutFaint
import com.wattsup.app.ui.theme.WorkoutGlass
import com.wattsup.app.ui.theme.WorkoutGlassBorder
import com.wattsup.app.ui.theme.WorkoutMuted
import com.wattsup.app.ui.theme.WorkoutText
import com.wattsup.app.ui.theme.WorkoutVolt
import com.wattsup.app.util.formatCountdown
import com.wattsup.app.util.formatTimer
import java.util.Locale
import kotlin.math.ceil
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Hold duration for finishing a set or confirming the end of a session. */
const val HOLD_TO_FINISH_MS = 3_000L

/**
 * Device-facing workout host: owns camera runtime permission, camera on/off, screen-keep-on and
 * the foreground camera preview. All failure paths (denied permission, no front camera, binding
 * error) degrade to manual counting, so the session never blocks on the camera.
 */
@Composable
fun WorkoutRoute(
    active: ActiveWorkout,
    tracking: TrackingState,
    onFaceSample: (faceFound: Boolean, faceScale: Float, timestampMs: Long) -> Unit,
    onCameraActiveChanged: (Boolean) -> Unit,
    onTogglePause: () -> Unit,
    onAddRep: () -> Unit,
    onFinishSet: () -> Unit,
    onAddRest: () -> Unit,
    onSkipRest: () -> Unit,
    onFinishWorkout: () -> Unit,
    onSkipPrepare: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var cameraOn by rememberSaveable { mutableStateOf(hasPermission) }
    var cameraUnavailable by rememberSaveable { mutableStateOf(false) }
    var autoRequested by rememberSaveable { mutableStateOf(false) }
    var deniedOnce by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        cameraOn = granted
        if (granted) {
            cameraUnavailable = false
        } else {
            deniedOnce = true
        }
    }

    // Ask once when the screen opens without permission; the UI remains usable if denied.
    LaunchedEffect(Unit) {
        if (!hasPermission && !autoRequested) {
            autoRequested = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val requestCamera: () -> Unit = {
        val activity = context.findActivity()
        val permanentlyDenied = deniedOnce && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        if (permanentlyDenied) {
            openAppSettings(context)
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val cameraActive = hasPermission && cameraOn && !cameraUnavailable

    LaunchedEffect(cameraActive) {
        onCameraActiveChanged(cameraActive)
    }

    // Keep the display awake only while the workout screen is on screen.
    val view = LocalView.current
    DisposableEffect(Unit) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }

    val preview: (@Composable () -> Unit)? = if (cameraActive) {
        {
            WorkoutCameraPreview(
                modifier = Modifier.fillMaxSize(),
                isAnalyzing = !active.paused && !active.resting && !active.preparing,
                onSample = onFaceSample,
                onCameraError = {
                    cameraUnavailable = true
                    cameraOn = false
                },
            )
        }
    } else {
        null
    }

    val nudgeText = if (cameraUnavailable) {
        "camera unavailable · counting manually"
    } else {
        "camera off · counting manually"
    }
    val nudgeActionLabel: String? = when {
        cameraUnavailable -> null
        !hasPermission -> "allow camera"
        else -> "turn on"
    }
    val onNudgeAction: () -> Unit = {
        if (!hasPermission) requestCamera() else {
            cameraUnavailable = false
            cameraOn = true
        }
    }

    WorkoutScreen(
        active = active,
        tracking = tracking,
        cameraActive = cameraActive,
        showCameraNudge = !cameraActive && !active.resting,
        nudgeText = nudgeText,
        nudgeActionLabel = nudgeActionLabel,
        onNudgeAction = onNudgeAction,
        onToggleCamera = {
            if (!hasPermission) {
                requestCamera()
            } else {
                cameraUnavailable = false
                cameraOn = !cameraOn
            }
        },
        onTogglePause = onTogglePause,
        onAddRep = onAddRep,
        onFinishSet = onFinishSet,
        onAddRest = onAddRest,
        onSkipRest = onSkipRest,
        onFinishWorkout = onFinishWorkout,
        onSkipPrepare = onSkipPrepare,
        preview = preview,
        modifier = modifier,
    )
}

/**
 * Stateless full-screen workout UI. Sits on a fixed near-black palette so the camera preview,
 * oversized live count and volt depth meter stay legible in both app themes.
 */
@Composable
fun WorkoutScreen(
    active: ActiveWorkout,
    tracking: TrackingState,
    cameraActive: Boolean,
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
) {
    val haptics = LocalHapticFeedback.current
    var showFinishDialog by rememberSaveable { mutableStateOf(false) }
    // Navigating back while a session is active opens a confirmation modal instead of ending the
    // workout. Finishing from the modal is a 3 second hold, never a single tap.
    BackHandler(enabled = true) { showFinishDialog = true }
    val requestFinish: () -> Unit = { showFinishDialog = true }

    LaunchedEffect(active.repPulse) {
        if (active.repPulse > 0) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WorkoutBg),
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
            SignalRings(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(430.dp)
                    .align(Alignment.TopEnd),
                color = WorkoutVolt,
                baseAlpha = 0.42f,
                strokeWidth = 1.6.dp,
                ringCount = 6,
                centerXFraction = 0.82f,
                centerYFraction = 0.40f,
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
                    PrepareCenterStage(active = active)
                } else {
                    WorkoutCenterStage(
                        active = active,
                        tracking = tracking,
                        cameraActive = cameraActive,
                    )
                }
            }

            when {
                active.preparing -> PrepareDock(
                    onSkipPrepare = onSkipPrepare,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )

                active.resting -> RestSheet(
                    active = active,
                    onAddRest = onAddRest,
                    onSkipRest = onSkipRest,
                    onFinishWorkout = requestFinish,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )

                else -> WorkoutDock(
                    active = active,
                    onTogglePause = onTogglePause,
                    onAddRep = onAddRep,
                    onFinishSet = onFinishSet,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }

    if (showFinishDialog) {
        FinishSessionDialog(
            active = active,
            onKeepGoing = { showFinishDialog = false },
            onConfirmFinish = {
                showFinishDialog = false
                onFinishWorkout()
            },
        )
    }
}

@Composable
private fun WorkoutTopBar(
    active: ActiveWorkout,
    tracking: TrackingState,
    cameraActive: Boolean,
    onToggleCamera: () -> Unit,
    onRequestFinish: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = "end workout",
            onClick = onRequestFinish,
            containerColor = WorkoutGlass,
            contentColor = WorkoutText,
            borderColor = WorkoutGlassBorder,
            size = 46.dp,
            iconSize = 22.dp,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = String.format(Locale.US, "SET %02d", active.setNumber),
                color = WorkoutText,
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    letterSpacing = 1.7.sp,
                ),
                maxLines = 1,
            )
            Spacer(Modifier.height(5.dp))
            TrackingChip(
                active = active,
                tracking = tracking,
                cameraActive = cameraActive,
            )
        }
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

private data class ChipVisual(val text: String, val dotColor: Color)

@Composable
private fun TrackingChip(
    active: ActiveWorkout,
    tracking: TrackingState,
    cameraActive: Boolean,
) {
    val visual = when {
        active.preparing -> ChipVisual("get ready", WorkoutVolt)
        active.paused -> ChipVisual("paused", WorkoutFaint)
        active.resting -> ChipVisual("resting", WorkoutFaint)
        !cameraActive -> ChipVisual("camera off", WorkoutFaint)
        !tracking.enabled -> ChipVisual("camera off", WorkoutFaint)
        tracking.phase == TrackingPhase.CALIBRATING && tracking.faceFound ->
            ChipVisual("calibrating · hold your plank", WorkoutVolt)

        tracking.phase == TrackingPhase.CALIBRATING || tracking.phase == TrackingPhase.SEARCHING ->
            ChipVisual("find a spot for your phone", WorkoutMuted)

        tracking.faceFound -> ChipVisual("counting", WorkoutVolt)
        else -> ChipVisual("find a spot for your phone", WorkoutMuted)
    }
    val shape = RoundedCornerShape(percent = 50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(WorkoutGlass, shape)
            .border(1.dp, WorkoutGlassBorder, shape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .background(visual.dotColor.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(visual.dotColor, CircleShape),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = visual.text,
            color = WorkoutText,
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
}

@Composable
private fun CameraNudge(
    text: String,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(WorkoutGlass, shape)
            .border(1.dp, WorkoutGlassBorder, shape)
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(WorkoutMuted, CircleShape),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            color = WorkoutText,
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
        DepthMeter(
            depth = if (meterActive) tracking.depth else 0f,
            active = meterActive,
        )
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
) {
    val shape = RoundedCornerShape(32.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WorkoutDock.copy(alpha = 0.94f), shape)
            .border(1.dp, WorkoutGlassBorder, shape)
            .padding(16.dp),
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
                Text(
                    text = formatTimer(active.elapsedMs),
                    color = WorkoutText,
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.5.sp,
                    ),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(if (active.paused) WorkoutMuted else WorkoutVolt, CircleShape),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = if (active.paused) "PAUSED" else "LIVE",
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
                height = 56.dp,
                modifier = Modifier.weight(1f),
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
    val progress = (active.restRemainingMs / 30_000f).coerceIn(0f, 1f)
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
                Text(
                    text = "set ${active.setNumber - 1} logged.",
                    color = WorkoutText,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        lineHeight = 28.sp,
                        letterSpacing = (-0.7).sp,
                    ),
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
                Text(
                    text = "$loggedSet reps",
                    color = WorkoutText,
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        letterSpacing = 0.4.sp,
                    ),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatCountdown(active.restRemainingMs),
                color = WorkoutText,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = 64.sp,
                    lineHeight = 56.sp,
                    letterSpacing = (-2.6).sp,
                ),
                modifier = Modifier.weight(1f),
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
                Text(
                    text = "rest ${formatTimer(active.restMs)}",
                    color = WorkoutMuted,
                    style = WattsType.caption.copy(fontSize = 10.sp, lineHeight = 12.sp),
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
private fun PrepareCenterStage(active: ActiveWorkout) {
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
            text = "phone on the floor, facing you. counting starts in a moment.",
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
                text = "hold your plank at the top position.",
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
 * Pill button that only completes after a continuous hold of [holdMillis]. A volt fill grows from
 * left to right with the hold progress and the label switches to "keep holding"; releasing early
 * cancels and drains the fill back to zero. Disabled state removes pointer handling and exposes
 * disabled semantics for accessibility and tests.
 */
@Composable
fun HoldPillButton(
    text: String,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    holdMillis: Long = HOLD_TO_FINISH_MS,
    height: Dp = 56.dp,
) {
    val haptics = LocalHapticFeedback.current
    val progress = remember { Animatable(0f) }
    val p = progress.value.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(percent = 50)
    val holdSeconds = (holdMillis / 1000f).let { if (it % 1f == 0f) it.toInt().toString() else String.format(Locale.US, "%.1f", it) }
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.35f)
            .heightIn(min = height)
            .clip(shape)
            .background(WorkoutText, shape)
            .drawBehind {
                if (p > 0f) {
                    drawRect(
                        color = WorkoutVolt,
                        size = Size(size.width * p, size.height),
                    )
                }
            }
            .then(
                if (enabled) {
                    Modifier.pointerInput(holdMillis) {
                        detectTapGestures(
                            onPress = {
                                var finished = false
                                coroutineScope {
                                    val job = launch {
                                        progress.snapTo(0f)
                                        progress.animateTo(
                                            targetValue = 1f,
                                            animationSpec = tween(
                                                durationMillis = holdMillis.toInt(),
                                                easing = LinearEasing,
                                            ),
                                        )
                                        if (progress.value >= 1f) {
                                            finished = true
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onComplete()
                                        }
                                    }
                                    tryAwaitRelease()
                                    job.cancel()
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
            Text(
                text = if (p > 0.02f && enabled) "keep holding" else text,
                color = WorkoutBg,
                style = WattsType.button.copy(fontSize = 16.sp),
                maxLines = 1,
                softWrap = false,
            )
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

@Composable
private fun FinishSessionDialog(
    active: ActiveWorkout,
    onKeepGoing: () -> Unit,
    onConfirmFinish: () -> Unit,
) {
    val setCount = active.completedSets.size + if (active.currentReps > 0) 1 else 0
    val body = if (active.totalReps > 0) {
        val noun = if (active.totalReps == 1) "push-up" else "push-ups"
        val setNoun = if (setCount == 1) "set" else "sets"
        "you have ${active.totalReps} $noun in $setCount $setNoun logged. hold finish to save and see your summary, or keep going."
    } else {
        "nothing has been counted yet. hold finish to head home, or keep going."
    }
    Dialog(
        onDismissRequest = onKeepGoing,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            shape = RoundedCornerShape(32.dp),
            color = WorkoutDock,
            contentColor = WorkoutText,
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, WorkoutGlassBorder, RoundedCornerShape(32.dp))
                    .padding(24.dp),
            ) {
                Text(
                    text = "FINISH SESSION",
                    color = WorkoutVolt,
                    style = WattsType.label.copy(letterSpacing = 1.6.sp),
                )
                Spacer(Modifier.height(10.dp))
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
                        onClick = onKeepGoing,
                        style = PillStyle.Glass,
                        height = 54.dp,
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    )
                    HoldPillButton(
                        text = "finish",
                        onComplete = onConfirmFinish,
                        holdMillis = HOLD_TO_FINISH_MS,
                        height = 54.dp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun openAppSettings(context: Context) {
    val intent = Intent(
        SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
