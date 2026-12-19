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
import androidx.compose.ui.unit.dp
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
                isAnalyzing = !active.paused && !active.resting,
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
    modifier: Modifier = Modifier,
    preview: (@Composable () -> Unit)? = null,
) {
    val haptics = LocalHapticFeedback.current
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
                onFinishWorkout = onFinishWorkout,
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
                WorkoutCenterStage(
                    active = active,
                    tracking = tracking,
                    cameraActive = cameraActive,
                )
            }

            if (active.resting) {
                RestSheet(
                    active = active,
                    onAddRest = onAddRest,
                    onSkipRest = onSkipRest,
                    onFinishWorkout = onFinishWorkout,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            } else {
                WorkoutDock(
                    active = active,
                    onTogglePause = onTogglePause,
                    onAddRep = onAddRep,
                    onFinishSet = onFinishSet,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun WorkoutTopBar(
    active: ActiveWorkout,
    tracking: TrackingState,
    cameraActive: Boolean,
    onToggleCamera: () -> Unit,
    onFinishWorkout: () -> Unit,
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
            onClick = onFinishWorkout,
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
        Text(
            text = active.currentReps.toString(),
            color = countColor,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Black,
                fontSize = heroSize,
                lineHeight = heroSize * 0.86f,
                letterSpacing = (-0.045f * heroSize.value).sp,
            ),
            maxLines = 1,
            modifier = Modifier.graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "TOTAL ${active.totalReps}",
            color = if (active.totalReps > 0) WorkoutText else WorkoutMuted,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                letterSpacing = 1.8.sp,
            ),
        )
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
            PillButton(
                text = "finish set",
                onClick = onFinishSet,
                enabled = active.canFinishSet,
                style = PillStyle.White,
                height = 56.dp,
                modifier = Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp),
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
