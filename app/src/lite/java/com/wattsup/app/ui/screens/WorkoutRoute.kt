package com.wattsup.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import com.wattsup.app.domain.ActiveWorkout
import com.wattsup.app.domain.FaceFrameInfo
import com.wattsup.app.domain.TrackingState

/**
 * Device-facing workout host for the lite edition. There is no camera, no camera permission and
 * no detector in this build; every rep is logged with the manual +1 control. The signature matches
 * the full edition so shared navigation can host either flavor unchanged.
 */
@Composable
fun WorkoutRoute(
    active: ActiveWorkout,
    tracking: TrackingState,
    @Suppress("UNUSED_PARAMETER") onFaceSample: (faceFound: Boolean, faceScale: Float, timestampMs: Long) -> Unit,
    onCameraActiveChanged: (Boolean) -> Unit,
    onTogglePause: () -> Unit,
    onAddRep: () -> Unit,
    onFinishSet: () -> Unit,
    onAddRest: () -> Unit,
    onSkipRest: () -> Unit,
    onFinishWorkout: () -> Unit,
    onSkipPrepare: () -> Unit = {},
    hapticsEnabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") onFaceFrame: (FaceFrameInfo) -> Unit = {},
    reviewOverlay: Boolean = false,
    @Suppress("UNUSED_PARAMETER") reviewRecording: Boolean = false,
    @Suppress("UNUSED_PARAMETER") reviewSampleCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(Unit) {
        onCameraActiveChanged(false)
    }

    // Keep the display awake only while the workout screen is on screen.
    val view = LocalView.current
    DisposableEffect(Unit) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }

    WorkoutScreen(
        active = active,
        tracking = tracking,
        cameraActive = false,
        cameraSupported = false,
        showCameraNudge = false,
        nudgeText = "",
        nudgeActionLabel = null,
        onNudgeAction = {},
        onToggleCamera = {},
        onTogglePause = onTogglePause,
        onAddRep = onAddRep,
        onFinishSet = onFinishSet,
        onAddRest = onAddRest,
        onSkipRest = onSkipRest,
        onFinishWorkout = onFinishWorkout,
        onSkipPrepare = onSkipPrepare,
        hapticsEnabled = hapticsEnabled,
        reviewOverlay = reviewOverlay,
        preview = null,
        modifier = modifier,
    )
}
