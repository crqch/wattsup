package com.wattsup.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattsup.app.BuildConfig
import com.wattsup.app.MainViewModel
import com.wattsup.app.domain.DashboardCalculator
import com.wattsup.app.domain.ProfileTab
import com.wattsup.app.domain.Screen
import com.wattsup.app.domain.ThemeMode
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.screens.HistoryDetailScreen
import com.wattsup.app.ui.screens.HomeScreen
import com.wattsup.app.ui.screens.OnboardingScreen
import com.wattsup.app.ui.screens.ProfileScreen
import com.wattsup.app.ui.screens.ProfileUiState
import com.wattsup.app.ui.screens.SettingsScreen
import com.wattsup.app.ui.screens.SummaryScreen
import com.wattsup.app.ui.screens.WorkoutRoute
import com.wattsup.app.ui.components.AchievementCelebrationOverlay
import com.wattsup.app.ui.components.LocalRollingNumberScope
import com.wattsup.app.ui.components.LocalSheetBackdrop
import com.wattsup.app.ui.components.SheetBackdropHost
import com.wattsup.app.ui.components.SheetBackdropState
import com.wattsup.app.ui.components.StartupLoadingScreen
import com.wattsup.app.ui.components.screenRollingScope
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.util.shareWorkoutText
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Root composable: applies the persisted theme (or system), animates between screens in the
 * ViewModel-owned navigation stack, wires screen callbacks to the ViewModel and handles system
 * Back. Onboarding animates its own pages, so the outer BackHandler is disabled there.
 */
@Composable
fun WattsApp(viewModel: MainViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val navStack by viewModel.navStack.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()
    val global by viewModel.global.collectAsStateWithLifecycle()
    val active by viewModel.activeWorkout.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val tracking by viewModel.trackingState.collectAsStateWithLifecycle()
    val backupMessage by viewModel.backupMessage.collectAsStateWithLifecycle()
    val googleDriveState by viewModel.googleDriveState.collectAsStateWithLifecycle()
    val googleDriveAuthIntent by viewModel.googleDriveAuthIntent.collectAsStateWithLifecycle()
    val telemetryState by viewModel.telemetryState.collectAsStateWithLifecycle()
    val telemetryMessage by viewModel.telemetryMessage.collectAsStateWithLifecycle()
    val reviewOverlay by viewModel.reviewOverlayEnabled.collectAsStateWithLifecycle()
    val reviewSampleCount by viewModel.recordingSampleCount.collectAsStateWithLifecycle()
    val freezes by viewModel.freezes.collectAsStateWithLifecycle()
    val celebrations by viewModel.celebrations.collectAsStateWithLifecycle()
    val achievementUi by viewModel.achievementUi.collectAsStateWithLifecycle()
    val startupReady by viewModel.startupReady.collectAsStateWithLifecycle()
    val profileLaunch by viewModel.profileLaunch.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val profileUiState = remember(profileLaunch) { ProfileUiState(profileLaunch.tab) }
    // Keep the branded loading screen visible long enough to read on fast devices; startup work
    // still runs concurrently and can extend it.
    var minimumLoadingElapsed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(700L)
        minimumLoadingElapsed = true
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        viewModel.onGoogleDriveAuthResult(result.resultCode, result.data)
    }
    LaunchedEffect(googleDriveAuthIntent) {
        val intent = googleDriveAuthIntent ?: return@LaunchedEffect
        val launched = runCatching {
            driveAuthLauncher.launch(IntentSenderRequest.Builder(intent).build())
        }.isSuccess
        if (launched) {
            viewModel.onGoogleDriveAuthIntentLaunched()
        } else {
            viewModel.onGoogleDriveAuthLaunchFailed()
        }
    }
    val today = LocalDate.now()
    val trackingSince = runCatching { LocalDate.parse(settings.trackingSince) }.getOrNull() ?: today

    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val topScreen = navStack.lastOrNull()

    WattsTheme(darkTheme = darkTheme) {
        val colors = WattsTheme.colors
        // Workout is always dark. Home and Settings reveal a black lower field, so their
        // navigation bar icons stay light even in the light theme.
        val darkBottom = topScreen == Screen.Home || topScreen == Screen.Settings
        val lightStatusBars = if (topScreen is Screen.Workout) false else !darkTheme
        val lightNavigationBars = if (topScreen is Screen.Workout || darkBottom) false else !darkTheme
        val sheetBackdrop = remember { SheetBackdropState() }

        val canPredictiveBack = topScreen != Screen.Workout && navStack.size > 1
        val backProgress = remember { Animatable(0f) }
        val backPreviewActive by remember { derivedStateOf { backProgress.value > 0.001f } }
        var pendingPredictiveNavigation by remember { mutableStateOf(false) }

        LaunchedEffect(navStack) {
            if (pendingPredictiveNavigation) {
                // The stack has already swapped while the outgoing screen is fully faded and
                // offset, so resetting the gesture transform causes no visual jump.
                backProgress.snapTo(0f)
                pendingPredictiveNavigation = false
            }
        }

        val renderScreen: @Composable (List<Screen>) -> Unit = { stack ->
            val screen = stack.last()
            CompositionLocalProvider(LocalRollingNumberScope provides screenRollingScope(screen)) {
                when (screen) {
                        Screen.Onboarding -> OnboardingScreen(
                            onComplete = { optIn, name, avatar ->
                                viewModel.completeOnboarding(optIn, name, avatar)
                            },
                        )

                        Screen.Home -> HomeScreen(
                            dashboard = dashboard,
                            global = global,
                            onStartWorkout = viewModel::startWorkout,
                            onOpenProfile = { viewModel.openHistory(ProfileTab.ACHIEVEMENTS) },
                            onOpenHistory = { viewModel.openHistory(ProfileTab.HISTORY) },
                            onOpenProgress = { viewModel.openHistory(ProfileTab.PROGRESS) },
                            onOpenSettings = viewModel::openSettings,
                            onOpenWorkout = viewModel::openWorkoutDetail,
                            achievements = achievementUi.summary,
                            heatmap = achievementUi.heatmap,
                        )

                        Screen.Workout -> {
                            val session = active
                            if (session != null) {
                                WorkoutRoute(
                                    active = session,
                                    tracking = tracking,
                                    onFaceSample = viewModel::onFaceSample,
                                    onCameraActiveChanged = viewModel::setCameraEnabled,
                                    onTogglePause = viewModel::togglePause,
                                    onAddRep = viewModel::addManualRep,
                                    onFinishSet = viewModel::finishSet,
                                    onAddRest = viewModel::addRestTime,
                                    onSkipRest = viewModel::skipRest,
                                    onFinishWorkout = viewModel::finishWorkout,
                                    onSkipPrepare = viewModel::skipPrepare,
                                    hapticsEnabled = settings.hapticsEnabled,
                                    onFaceFrame = viewModel::onFaceFrame,
                                    reviewOverlay = reviewOverlay,
                                    reviewRecording = telemetryState.recording,
                                    reviewSampleCount = reviewSampleCount,
                                )
                            } else {
                                // The session just ended; this exiting screen fades out while
                                // Summary becomes the new target. Never trigger navigation here:
                                // side effects in an exiting AnimatedContent branch would clobber it.
                                Box(Modifier.fillMaxSize().background(colors.paper))
                            }
                        }

                        is Screen.Summary -> {
                            val currentSummary = summary
                            if (currentSummary != null) {
                                SummaryScreen(
                                    summary = currentSummary,
                                    onShare = { workout -> shareWorkout(context, workout) },
                                    onDone = viewModel::goHome,
                                )
                            } else {
                                Box(Modifier.fillMaxSize().background(colors.paper))
                            }
                        }

                        is Screen.History -> ProfileScreen(
                            dashboard = dashboard,
                            onBack = viewModel::onBack,
                            onStartWorkout = viewModel::startWorkout,
                            onOpenWorkout = viewModel::openWorkoutDetail,
                            initialTab = screen.initialTab,
                            uiState = profileUiState,
                            profileName = settings.profileName,
                            profilePhoto = settings.profilePhoto,
                            freezes = freezes,
                            onUpdateProfile = viewModel::updateProfile,
                            onAddFreeze = viewModel::addStreakFreeze,
                            onRemoveFreeze = viewModel::removeStreakFreeze,
                            trackingSince = trackingSince,
                            weekStart = settings.weekStart,
                            today = today,
                            sharedWorkoutDates = settings.sharedWorkoutDates,
                            precomputedAchievements = achievementUi.summary,
                            precomputedHeatmap = achievementUi.heatmap,
                        )

                        is Screen.HistoryDetail -> {
                            val workout = dashboard.workouts.firstOrNull { it.id == screen.workoutId }
                            val sessionAchievements = remember(achievementUi.summary, screen.workoutId) {
                                achievementUi.summary.achievementsForSession(screen.workoutId)
                            }
                            HistoryDetailScreen(
                                workout = workout,
                                isPersonalBest = workout?.let {
                                    DashboardCalculator.isPersonalBest(it, dashboard.workouts)
                                } ?: false,
                                onShare = { shareWorkout(context, it) },
                                onDelete = { viewModel.deleteWorkout(screen.workoutId) },
                                achievements = sessionAchievements,
                            )
                        }

                        Screen.Settings -> SettingsScreen(
                            settings = settings,
                            global = global,
                            dashboard = dashboard,
                            onBack = viewModel::onBack,
                            onSetTheme = viewModel::setThemeMode,
                            onSetSensitivity = viewModel::setSensitivity,
                            onSetRemindersEnabled = viewModel::setRemindersEnabled,
                            onSetReminderMinutes = viewModel::setReminderMinutes,
                            onSetGlobalOptIn = viewModel::setGlobalOptIn,
                            onSetServerUrl = viewModel::setServerUrl,
                            onClearHistory = viewModel::clearHistory,
                            defaultServerUrl = BuildConfig.SERVER_URL,
                            onSetWeekStart = viewModel::setWeekStart,
                            onExportData = viewModel::exportData,
                            onImportData = viewModel::importData,
                            backupMessage = backupMessage,
                            onDismissBackupMessage = viewModel::clearBackupMessage,
                            googleDriveState = googleDriveState,
                            onBackupToGoogleDrive = viewModel::backupToGoogleDrive,
                            onRestoreFromGoogleDrive = viewModel::restoreFromGoogleDrive,
                            onConfirmGoogleDriveRestore = viewModel::confirmGoogleDriveRestore,
                            onCancelGoogleDriveRestore = viewModel::cancelGoogleDriveRestore,
                            onSetHapticsEnabled = viewModel::setHapticsEnabled,
                            onSetReviewOverlayEnabled = viewModel::setReviewOverlayEnabled,
                            onSetTelemetryRecordingEnabled = viewModel::setTelemetryRecordingEnabled,
                            telemetryState = telemetryState,
                            telemetryMessage = telemetryMessage,
                            onDismissTelemetryMessage = viewModel::clearTelemetryMessage,
                            onStartReviewWorkout = viewModel::startReviewWorkout,
                            onExportTelemetry = viewModel::exportTelemetry,
                            onDeleteTelemetrySessions = viewModel::deleteTelemetrySessions,
                        )
                    }
            }
        }

        PredictiveBackHandler(enabled = canPredictiveBack) { backEvent ->
            try {
                backEvent.collect { event ->
                    backProgress.snapTo(event.progress.coerceIn(0f, 1f))
                }
            } catch (cancelled: CancellationException) {
                withContext(NonCancellable) {
                    backProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    )
                }
                throw cancelled
            }
            // The gesture committed: continue from the current offset to fully dismissed rather
            // than restarting a second back animation from zero.
            backProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
            )
            pendingPredictiveNavigation = true
            viewModel.onBack()
        }

        val loading = !minimumLoadingElapsed || navStack.isEmpty() || !startupReady
        CompositionLocalProvider(LocalSheetBackdrop provides sheetBackdrop) {
            SheetBackdropHost(
                state = sheetBackdrop,
                lightStatusBars = lightStatusBars,
                lightNavigationBars = lightNavigationBars,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = colors.paper,
                    ) {
                        AnimatedContent(
                            targetState = loading,
                            modifier = Modifier.fillMaxSize(),
                            transitionSpec = {
                                fadeIn(tween(240)) togetherWith fadeOut(tween(200))
                            },
                            label = "startupLoading",
                        ) { isLoading ->
                            if (isLoading) {
                                StartupLoadingScreen(modifier = Modifier.fillMaxSize())
                            } else {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    val previousStack = navStack.dropLast(1)
                                    if (backPreviewActive && !pendingPredictiveNavigation && previousStack.isNotEmpty()) {
                                        // Predictive back preview: show the destination screen underneath while
                                        // the current screen follows the back gesture to the right.
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            renderScreen(previousStack)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                val progress = if (pendingPredictiveNavigation) {
                                                    0f
                                                } else {
                                                    backProgress.value.coerceIn(0f, 1f)
                                                }
                                                translationX = progress * 120.dp.toPx()
                                                val scale = 1f - progress * 0.04f
                                                scaleX = scale
                                                scaleY = scale
                                                alpha = (1f - progress).coerceIn(0f, 1f)
                                            },
                                    ) {
                                        AnimatedContent(
                                            targetState = navStack,
                                            modifier = Modifier.fillMaxSize(),
                                            transitionSpec = {
                                                if (pendingPredictiveNavigation) {
                                                    // The predictive gesture already completed the visual
                                                    // transition; swapping content must be instant.
                                                    EnterTransition.None togetherWith ExitTransition.None
                                                } else {
                                                    val forward = targetState.size >= initialState.size
                                                    (
                                                        slideInHorizontally(tween(270)) { width ->
                                                            if (forward) width / 5 else -width / 4
                                                        } + fadeIn(tween(260))
                                                        ) togetherWith (
                                                        slideOutHorizontally(tween(220)) { width ->
                                                            if (forward) -width / 8 else width / 5
                                                        } + fadeOut(tween(160))
                                                        ) using SizeTransform(clip = false)
                                                }
                                            },
                                            label = "appScreens",
                                        ) { stack ->
                                            renderScreen(stack)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    celebrations.firstOrNull()?.let { celebration ->
                        AchievementCelebrationOverlay(
                            celebration = celebration,
                            onDismiss = viewModel::dismissCelebration,
                            hasNext = celebrations.size > 1,
                        )
                    }
                }
            }
        }
    }
}

private fun shareWorkout(context: Context, workout: Workout) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareWorkoutText(workout))
    }
    val chooser = Intent.createChooser(sendIntent, "share your workout").apply {
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}
