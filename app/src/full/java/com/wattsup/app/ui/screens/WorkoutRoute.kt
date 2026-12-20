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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.FaceFrameInfo
import com.wattsup.app.domain.TrackingState
import com.wattsup.app.ui.components.WorkoutCameraPreview

/**
 * Device-facing workout host for the full edition: owns camera runtime permission, camera on/off,
 * screen-keep-on and the foreground camera preview. All failure paths (denied permission, no front
 * camera, binding error, broken native detector) degrade to manual counting, so the session never
 * blocks on the camera.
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
    hapticsEnabled: Boolean = true,
    onFaceFrame: (FaceFrameInfo) -> Unit = {},
    reviewOverlay: Boolean = false,
    reviewRecording: Boolean = false,
    reviewSampleCount: Int = 0,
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
                onFaceFrame = onFaceFrame,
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
        cameraSupported = true,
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
        hapticsEnabled = hapticsEnabled,
        reviewOverlay = reviewOverlay,
        reviewRecording = reviewRecording,
        reviewSampleCount = reviewSampleCount,
        preview = preview,
        modifier = modifier,
    )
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
