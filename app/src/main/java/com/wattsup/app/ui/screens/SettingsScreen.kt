package com.wattsup.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as SystemSettings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.wattsup.app.BuildConfig
import com.wattsup.app.domain.ConnectionState
import com.wattsup.app.domain.DashboardData
import com.wattsup.app.domain.GlobalUiState
import com.wattsup.app.domain.GoogleDriveAction
import com.wattsup.app.domain.GoogleDriveState
import com.wattsup.app.domain.Sensitivity
import com.wattsup.app.domain.Settings
import com.wattsup.app.domain.TelemetryUiState
import com.wattsup.app.domain.ThemeMode
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.ui.components.FaceDistanceArt
import com.wattsup.app.ui.components.GhostTextButton
import com.wattsup.app.ui.components.GlobeGlyph
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.PillStyle
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.components.SegmentedControl
import com.wattsup.app.ui.components.SettingRow
import com.wattsup.app.ui.components.WattsCard
import com.wattsup.app.ui.components.WattsBottomSheet
import com.wattsup.app.ui.components.rememberSheetDismiss
import com.wattsup.app.ui.components.rememberSheetDismissThen
import com.wattsup.app.ui.components.WattsSwitch
import com.wattsup.app.ui.components.WattsWordmark
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.ui.theme.FieldBlack
import com.wattsup.app.ui.theme.WorkoutBg
import com.wattsup.app.ui.theme.WorkoutDanger
import com.wattsup.app.ui.theme.WorkoutDock
import com.wattsup.app.ui.theme.WorkoutFaint
import com.wattsup.app.ui.theme.WorkoutGlass
import com.wattsup.app.ui.theme.WorkoutGlassBorder
import com.wattsup.app.ui.theme.WorkoutMuted
import com.wattsup.app.ui.theme.WorkoutText
import com.wattsup.app.ui.theme.WorkoutVolt
import com.wattsup.app.util.AppHaptics
import com.wattsup.app.util.formatClockTime
import com.wattsup.app.util.formatCount
import com.wattsup.app.util.formatLongDateTime
import java.time.LocalDate
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private sealed interface SettingsDialog {
    data object Guide : SettingsDialog
    data object Privacy : SettingsDialog
    data object Licences : SettingsDialog
    data object Server : SettingsDialog
    data object ClearHistory : SettingsDialog
    data object ReminderTime : SettingsDialog
    data object Telemetry : SettingsDialog
}

/**
 * Settings: a paper panel with inverse bottom corners over a black credits field. Covers look &
 * feel, counting sensitivity + haptics + guide, daily local reminder with runtime notification
 * permission, opt-in global sharing + server connection, local data clearing, cloud backup, and
 * about/privacy/licence dialogs. Everything persists immediately through the ViewModel.
 */
@Composable
fun SettingsScreen(
    settings: Settings,
    global: GlobalUiState,
    dashboard: DashboardData,
    onBack: () -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetSensitivity: (Sensitivity) -> Unit,
    onSetRemindersEnabled: (Boolean) -> Unit,
    onSetReminderMinutes: (Int) -> Unit,
    onSetGlobalOptIn: (Boolean) -> Unit,
    onSetServerUrl: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
    defaultServerUrl: String = DEFAULT_SERVER_URL_HINT,
    onSetWeekStart: (WeekStart) -> Unit = {},
    onSetHapticsEnabled: (Boolean) -> Unit = {},
    onExportData: (Uri) -> Unit = {},
    onImportData: (Uri) -> Unit = {},
    backupMessage: String? = null,
    onDismissBackupMessage: () -> Unit = {},
    googleDriveState: GoogleDriveState = GoogleDriveState(),
    onBackupToGoogleDrive: () -> Unit = {},
    onRestoreFromGoogleDrive: () -> Unit = {},
    onConfirmGoogleDriveRestore: () -> Unit = {},
    onCancelGoogleDriveRestore: () -> Unit = {},
    onSetReviewOverlayEnabled: (Boolean) -> Unit = {},
    onSetTelemetryRecordingEnabled: (Boolean) -> Unit = {},
    telemetryState: TelemetryUiState = TelemetryUiState(),
    telemetryMessage: String? = null,
    onDismissTelemetryMessage: () -> Unit = {},
    onStartReviewWorkout: () -> Unit = {},
    onExportTelemetry: (String, Uri) -> Unit = { _, _ -> },
    onDeleteTelemetrySessions: () -> Unit = {},
) {
    val colors = WattsTheme.colors
    val context = LocalContext.current
    val haptics = remember(context) { AppHaptics(context) }
    val is24Hour = DateFormat.is24HourFormat(context)
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    var notificationsBlocked by remember { mutableStateOf(false) }
    var advancedExpanded by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingTelemetryExport by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) onExportData(uri)
    }
    val telemetryExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val fileName = pendingTelemetryExport
        pendingTelemetryExport = null
        if (uri != null && fileName != null) onExportTelemetry(fileName, uri)
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) pendingImportUri = uri
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            notificationsBlocked = false
            onSetRemindersEnabled(true)
        } else {
            notificationsBlocked = true
        }
    }

    val onToggleReminders: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            notificationsBlocked = false
            onSetRemindersEnabled(false)
        } else {
            val runtimePermissionMissing = Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            when {
                runtimePermissionMissing -> notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                !NotificationManagerCompat.from(context).areNotificationsEnabled() -> notificationsBlocked = true
                else -> {
                    notificationsBlocked = false
                    onSetRemindersEnabled(true)
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FieldBlack),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            // Paper panel with inverse (bottom) corners revealing the black credits field below.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                    .background(colors.paper),
            ) {
                RadialGlow(
                    modifier = Modifier.matchParentSize(),
                    color = colors.volt,
                    alpha = if (colors.isDark) 0.12f else 0.22f,
                    centerXFraction = 0.95f,
                    centerYFraction = 0.0f,
                    radiusFraction = 0.72f,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp),
                ) {
                    Spacer(Modifier.height(22.dp))
                    Text(
                        text = "settings",
                        color = colors.ink,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = FontWeight.Black,
                            fontSize = 46.sp,
                            lineHeight = 48.sp,
                            letterSpacing = (-2.3).sp,
                        ),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "make the count fit your day.",
                        color = colors.inkMuted,
                        style = WattsType.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
                    )
                    Spacer(Modifier.height(22.dp))

                    // ---- look & feel --------------------------------------------------------------------
                    SectionLabel("look & feel")
                    SettingsCard {
                        Column(modifier = Modifier.padding(12.dp)) {
                            SegmentedControl(
                                options = listOf("auto", "light", "dark"),
                                selectedIndex = settings.themeMode.ordinal,
                                onSelect = { onSetTheme(ThemeMode.entries[it]) },
                            )
                            Spacer(Modifier.height(14.dp))
                            Column(modifier = Modifier.padding(horizontal = 6.dp)) {
                                Text("week starts on", color = colors.ink, style = WattsType.settingTitle)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "the first day of your week on home, history and your progress.",
                                    color = colors.inkMuted,
                                    style = WattsType.settingSubtitle,
                                )
                                Spacer(Modifier.height(10.dp))
                                SegmentedControl(
                                    options = WeekStart.entries.map { it.label },
                                    selectedIndex = settings.weekStart.ordinal,
                                    onSelect = { onSetWeekStart(WeekStart.entries[it]) },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))

                    // ---- how it counts -----------------------------------------------------------------
                    SectionLabel("how it counts")
                    SettingsCard {
                        if (BuildConfig.CAMERA_COUNTING) {
                            Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp)) {
                                Text("sensitivity", color = colors.ink, style = WattsType.settingTitle)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "how far you dip before a rep counts.",
                                    color = colors.inkMuted,
                                    style = WattsType.settingSubtitle,
                                )
                                Spacer(Modifier.height(12.dp))
                                SegmentedControl(
                                    options = Sensitivity.entries.map { it.label },
                                    selectedIndex = settings.sensitivity.ordinal,
                                    onSelect = { onSetSensitivity(Sensitivity.entries[it]) },
                                )
                            }
                            SettingsDivider()
                            SettingRow(
                                title = "counting guide",
                                subtitle = "camera setup, privacy and tips",
                                onClick = { dialog = SettingsDialog.Guide },
                                trailing = { Chevron() },
                            )
                        } else {
                            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                                Text("manual counting", color = colors.ink, style = WattsType.settingTitle)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "tap +1 after every rep. no camera, no detector, no extra permission needed.",
                                    color = colors.inkMuted,
                                    style = WattsType.settingSubtitle,
                                )
                            }
                        }
                        SettingsDivider()
                        SettingRow(
                            title = "haptic feedback",
                            subtitle = "vibrations on some actions",
                            trailing = {
                                WattsSwitch(
                                    checked = settings.hapticsEnabled,
                                    onCheckedChange = { enabled ->
                                        if (enabled && !settings.hapticsEnabled) haptics.preview()
                                        onSetHapticsEnabled(enabled)
                                    },
                                    contentDescription = "haptic feedback",
                                )
                            },
                        )
                    }
                    Spacer(Modifier.height(20.dp))

                    // ---- gentle nudges -----------------------------------------------------------------
                    SectionLabel("gentle nudges")
                    SettingsCard {
                        SettingRow(
                            title = "daily nudge",
                            subtitle = "one quiet local notification a day",
                            trailing = {
                                WattsSwitch(
                                    checked = settings.remindersEnabled,
                                    onCheckedChange = onToggleReminders,
                                    contentDescription = "daily nudge",
                                )
                            },
                        )
                        if (settings.remindersEnabled) {
                            SettingsDivider()
                            SettingRow(
                                title = "time",
                                subtitle = formatClockTime(settings.reminderMinutes, is24Hour),
                                onClick = { dialog = SettingsDialog.ReminderTime },
                                trailing = { Chevron() },
                            )
                        }
                        if (notificationsBlocked) {
                            SettingsDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "notifications are blocked for this app. allow them in system settings to use reminders.",
                                    color = colors.inkMuted,
                                    style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                                    modifier = Modifier.weight(1f),
                                )
                                GhostTextButton(
                                    text = "open settings",
                                    onClick = { openNotificationSettings(context) },
                                    color = colors.danger,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))

                    // ---- sharing & server --------------------------------------------------------------
                    SectionLabel("sharing & server")
                    SettingsCard {
                        SettingRow(
                            title = "share my reps",
                            subtitle = if (settings.globalOptIn) {
                                "sharing is on · you've added ${formatCount(settings.sharedReps)} reps to the world count."
                            } else {
                                "off · your reps never leave this phone."
                            },
                            trailing = {
                                WattsSwitch(
                                    checked = settings.globalOptIn,
                                    onCheckedChange = onSetGlobalOptIn,
                                    contentDescription = "share my reps",
                                )
                            },
                        )
                        SettingsDivider()
                        val connectionText = when (global.connection) {
                            ConnectionState.LIVE -> "live · connected"
                            ConnectionState.CONNECTING -> "connecting…"
                            ConnectionState.OFFLINE -> "offline · will retry"
                        }
                        SettingRow(
                            title = "connection",
                            subtitle = "$connectionText · ${serverHost(settings.serverUrl)}",
                            onClick = { dialog = SettingsDialog.Server },
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(colors.surfaceAlt, RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    GlobeGlyph(
                                        modifier = Modifier.size(21.dp),
                                        tint = colors.ink,
                                        strokeWidth = 1.7.dp,
                                    )
                                }
                            },
                            trailing = { Chevron() },
                        )
                        SettingsDivider()
                        Text(
                            text = if (BuildConfig.CAMERA_COUNTING) {
                                "only a finished workout's rep count, a random install ID and finish time are sent. never camera frames or personal details."
                            } else {
                                "only a finished workout's rep count, a random install ID and finish time are sent. never personal details."
                            },
                            color = colors.inkMuted,
                            style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        )
                    }
                    Spacer(Modifier.height(20.dp))

                    // ---- cloud backup ------------------------------------------------------------------
                    SectionLabel("cloud backup")
                    val driveBusy = googleDriveState.busy
                    SettingsCard {
                        SettingRow(
                            title = "back up to google drive",
                            subtitle = if (driveBusy == GoogleDriveAction.BACKUP) {
                                "saving to google drive…"
                            } else {
                                "save a JSON backup to your google drive."
                            },
                            titleColor = if (driveBusy == null) colors.ink else colors.inkMuted,
                            onClick = if (driveBusy == null) onBackupToGoogleDrive else null,
                            trailing = {
                                if (driveBusy == GoogleDriveAction.BACKUP) {
                                    Text(
                                        text = "working…",
                                        color = colors.inkMuted,
                                        style = WattsType.caption.copy(fontFamily = JetBrainsMono, fontSize = 10.sp),
                                    )
                                } else {
                                    Chevron(tint = if (driveBusy == null) colors.inkMuted else colors.inkFaint)
                                }
                            },
                        )
                        SettingsDivider()
                        SettingRow(
                            title = "restore from google drive",
                            subtitle = if (driveBusy == GoogleDriveAction.RESTORE) {
                                "restoring from google drive…"
                            } else {
                                "replace local history with the backup saved in your drive."
                            },
                            titleColor = if (driveBusy == null) colors.ink else colors.inkMuted,
                            onClick = if (driveBusy == null) onRestoreFromGoogleDrive else null,
                            trailing = {
                                if (driveBusy == GoogleDriveAction.RESTORE) {
                                    Text(
                                        text = "working…",
                                        color = colors.inkMuted,
                                        style = WattsType.caption.copy(fontFamily = JetBrainsMono, fontSize = 10.sp),
                                    )
                                } else {
                                    Chevron(tint = if (driveBusy == null) colors.inkMuted else colors.inkFaint)
                                }
                            },
                        )
                        SettingsDivider()
                        Text(
                            text = "optional. uses google sign-in on this device and can only see files watts up creates in drive. nothing is uploaded until you tap back up.",
                            color = colors.inkMuted,
                            style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        )
                    }
                    Spacer(Modifier.height(20.dp))

                    Spacer(Modifier.height(24.dp))
                }
            }

            // Black lower field revealed below the rounded paper panel: dark About card,
            // credits, then a collapsible Advanced section with your data tools at the bottom.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 24.dp, bottom = 28.dp),
            ) {
                SectionLabel("about", color = WorkoutMuted)
                DarkSettingsCard {
                    SettingRow(
                        title = "version",
                        titleColor = WorkoutText,
                        trailing = {
                            Text(
                                text = BuildConfig.APP_VERSION_LABEL,
                                color = WorkoutMuted,
                                style = WattsType.caption.copy(
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    letterSpacing = 0.4.sp,
                                    fontFamily = JetBrainsMono,
                                ),
                            )
                        },
                    )
                    DarkSettingsDivider()
                    SettingRow(
                        title = "open source",
                        subtitle = "GPL-3.0 · view the code on GitHub",
                        titleColor = WorkoutText,
                        subtitleColor = WorkoutMuted,
                        onClick = { openUrl(context, REPOSITORY_URL) },
                        trailing = { Chevron(tint = WorkoutMuted) },
                    )
                    DarkSettingsDivider()
                    SettingRow(
                        title = "privacy",
                        subtitle = "what leaves your phone, in plain words",
                        titleColor = WorkoutText,
                        subtitleColor = WorkoutMuted,
                        onClick = { dialog = SettingsDialog.Privacy },
                        trailing = { Chevron(tint = WorkoutMuted) },
                    )
                    DarkSettingsDivider()
                    SettingRow(
                        title = "licences",
                        subtitle = "open-source software and fonts",
                        titleColor = WorkoutText,
                        subtitleColor = WorkoutMuted,
                        onClick = { dialog = SettingsDialog.Licences },
                        trailing = { Chevron(tint = WorkoutMuted) },
                    )
                }

                Spacer(Modifier.height(26.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    WattsWordmark(
                        fontSize = 21.sp,
                        color = WorkoutText,
                        badgeColor = colors.volt,
                        badgeContentColor = colors.inkOnVolt,
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = "free & open source · made to move.",
                        color = WorkoutMuted,
                        style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                    )
                }

                Spacer(Modifier.height(28.dp))
                val todayIso = LocalDate.now().toString()
                val hasWorkouts = dashboard.workouts.isNotEmpty()
                val startDateIsOlder = settings.trackingSince.isNotBlank() && settings.trackingSince != todayIso
                val hasLocalData = hasWorkouts || settings.sharedReps > 0 || startDateIsOlder
                DarkSettingsCard {
                    val chevronRotation by animateFloatAsState(
                        targetValue = if (advancedExpanded) 180f else 0f,
                        animationSpec = tween(durationMillis = 240),
                        label = "advancedChevron",
                    )
                    SettingRow(
                        title = "advanced",
                        subtitle = if (BuildConfig.DETECTOR_REVIEW && BuildConfig.CAMERA_COUNTING) {
                            "your data, exports and detector review"
                        } else {
                            "your data, exports and local reset"
                        },
                        titleColor = WorkoutText,
                        subtitleColor = WorkoutMuted,
                        onClick = { advancedExpanded = !advancedExpanded },
                        trailing = {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = WorkoutMuted,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(chevronRotation),
                            )
                        },
                    )
                    AnimatedVisibility(
                        visible = advancedExpanded,
                        enter = expandVertically(
                            animationSpec = tween(durationMillis = 260),
                            expandFrom = Alignment.Top,
                        ) + fadeIn(tween(durationMillis = 190)),
                        exit = shrinkVertically(
                            animationSpec = tween(durationMillis = 220),
                            shrinkTowards = Alignment.Top,
                        ) + fadeOut(tween(durationMillis = 150)),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            DarkSettingsDivider()
                            SettingRow(
                                title = "export data",
                                subtitle = "save a JSON backup of your workouts and start date.",
                                titleColor = WorkoutText,
                                subtitleColor = WorkoutMuted,
                                onClick = { exportLauncher.launch("wattsup-backup-$todayIso.json") },
                                trailing = { Chevron(tint = WorkoutMuted) },
                            )
                            DarkSettingsDivider()
                            SettingRow(
                                title = "import data",
                                subtitle = "restore a backup and replace local history.",
                                titleColor = WorkoutText,
                                subtitleColor = WorkoutMuted,
                                onClick = { importLauncher.launch(arrayOf("*/*")) },
                                trailing = { Chevron(tint = WorkoutMuted) },
                            )
                            DarkSettingsDivider()
                            SettingRow(
                                title = "clear local history",
                                subtitle = when {
                                    hasWorkouts -> "delete ${dashboard.workouts.size} saved ${if (dashboard.workouts.size == 1) "workout" else "workouts"}, reset stats and start fresh today."
                                    hasLocalData -> "reset your local shared count and start fresh today."
                                    else -> "no saved workouts on this phone."
                                },
                                titleColor = if (hasLocalData) WorkoutDanger else WorkoutFaint,
                                subtitleColor = WorkoutMuted,
                                onClick = if (hasLocalData) {
                                    { dialog = SettingsDialog.ClearHistory }
                                } else {
                                    null
                                },
                                trailing = {
                                    Chevron(tint = if (hasLocalData) WorkoutDanger else WorkoutFaint)
                                },
                            )
                            if (BuildConfig.DETECTOR_REVIEW && BuildConfig.CAMERA_COUNTING) {
                                DarkSettingsDivider()
                                SettingRow(
                                    title = "review overlay",
                                    subtitle = "show live face scale, baseline and threshold checks during a workout.",
                                    titleColor = WorkoutText,
                                    subtitleColor = WorkoutMuted,
                                    trailing = {
                                        WattsSwitch(
                                            checked = settings.reviewOverlayEnabled,
                                            onCheckedChange = onSetReviewOverlayEnabled,
                                            contentDescription = "review overlay",
                                            onTrackColor = WorkoutVolt,
                                            offTrackColor = WorkoutGlass,
                                            onThumbColor = WorkoutBg,
                                            offThumbColor = WorkoutMuted,
                                            offBorderColor = WorkoutGlassBorder,
                                        )
                                    },
                                )
                                DarkSettingsDivider()
                                SettingRow(
                                    title = "record telemetry",
                                    subtitle = "save per-frame samples and events for each workout. local only, never images.",
                                    titleColor = WorkoutText,
                                    subtitleColor = WorkoutMuted,
                                    trailing = {
                                        WattsSwitch(
                                            checked = settings.telemetryRecordingEnabled,
                                            onCheckedChange = onSetTelemetryRecordingEnabled,
                                            contentDescription = "record telemetry",
                                            onTrackColor = WorkoutVolt,
                                            offTrackColor = WorkoutGlass,
                                            onThumbColor = WorkoutBg,
                                            offThumbColor = WorkoutMuted,
                                            offBorderColor = WorkoutGlassBorder,
                                        )
                                    },
                                )
                                DarkSettingsDivider()
                                SettingRow(
                                    title = "start review workout",
                                    subtitle = if (telemetryState.recording) {
                                        "recording now · finish the workout to save the session."
                                    } else {
                                        "turn both on and start a workout with the review overlay."
                                    },
                                    titleColor = WorkoutText,
                                    subtitleColor = WorkoutMuted,
                                    onClick = onStartReviewWorkout,
                                    trailing = { Chevron(tint = WorkoutMuted) },
                                )
                                DarkSettingsDivider()
                                val latestSession = telemetryState.sessions.firstOrNull()
                                SettingRow(
                                    title = "recorded sessions",
                                    subtitle = if (latestSession == null) {
                                        "no sessions recorded yet."
                                    } else {
                                        "${telemetryState.sessions.size} saved · latest ${
                                            formatLongDateTime(latestSession.savedAtMs, is24Hour = is24Hour)
                                        }"
                                    },
                                    titleColor = WorkoutText,
                                    subtitleColor = WorkoutMuted,
                                    onClick = if (latestSession != null) {
                                        { dialog = SettingsDialog.Telemetry }
                                    } else {
                                        null
                                    },
                                    trailing = {
                                        Chevron(tint = if (latestSession != null) WorkoutMuted else WorkoutFaint)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    when (val activeDialog = dialog) {
        SettingsDialog.Guide -> CountingGuideDialog(onDismiss = { dialog = null })
        SettingsDialog.Privacy -> PrivacyDialog(onDismiss = { dialog = null })
        SettingsDialog.Licences -> LicencesDialog(onDismiss = { dialog = null })
        SettingsDialog.Server -> ServerDialog(
            currentUrl = settings.serverUrl,
            defaultUrl = defaultServerUrl,
            onDismiss = { dialog = null },
            onSave = { url ->
                onSetServerUrl(url)
                dialog = null
            },
        )

        SettingsDialog.ClearHistory -> WattsBottomSheet(
            onDismissRequest = { dialog = null },
            containerColor = WorkoutDock,
            contentColor = WorkoutText,
            handleColor = WorkoutMuted.copy(alpha = 0.55f),
        ) {
            val dismissSheet = rememberSheetDismiss { dialog = null }
            val dismissThen = rememberSheetDismissThen()
            Text(
                text = "clear local history?",
                color = WorkoutText,
                style = WattsType.dialogTitle,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "this deletes every workout on this phone, resets your stats, returns your local shared-reps count to zero and starts your history fresh today. reps already counted globally stay counted.",
                color = WorkoutMuted,
                style = WattsType.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PillButton(
                    text = "keep it",
                    onClick = dismissSheet,
                    modifier = Modifier.weight(1f),
                    style = PillStyle.Glass,
                    height = 54.dp,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 12.dp,
                        vertical = 10.dp,
                    ),
                )
                HoldPillButton(
                    text = "clear",
                    onComplete = {
                        dismissThen {
                            dialog = null
                            onClearHistory()
                        }
                    },
                    holdMillis = HOLD_TO_FINISH_MS,
                    height = 54.dp,
                    modifier = Modifier.weight(1f),
                    hapticsEnabled = settings.hapticsEnabled,
                )
            }
        }

        SettingsDialog.ReminderTime -> ReminderTimeDialog(
            initialMinutes = settings.reminderMinutes,
            onDismiss = { dialog = null },
            onConfirm = { minutes ->
                onSetReminderMinutes(minutes)
                dialog = null
            },
        )

        SettingsDialog.Telemetry -> WattsBottomSheet(
            onDismissRequest = { dialog = null },
            containerColor = WorkoutDock,
            contentColor = WorkoutText,
            handleColor = WorkoutMuted.copy(alpha = 0.55f),
        ) {
            val dismissSheet = rememberSheetDismiss { dialog = null }
            val dismissThen = rememberSheetDismissThen()
            Text(
                text = "recorded sessions",
                color = WorkoutText,
                style = WattsType.dialogTitle,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "numeric face-scale telemetry only. no camera frames or images are saved.",
                color = WorkoutMuted,
                style = WattsType.body.copy(fontSize = 14.sp, lineHeight = 19.sp),
            )
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                telemetryState.sessions.forEach { info ->
                    val displayName = info.fileName
                        .removePrefix("wattsup-telemetry-")
                        .removeSuffix(".json")
                    val kb = ((info.sizeBytes + 1023) / 1024).coerceAtLeast(1)
                    SettingRow(
                        title = displayName,
                        subtitle = "${formatLongDateTime(info.savedAtMs, is24Hour = is24Hour)} · $kb KB",
                        titleColor = WorkoutText,
                        subtitleColor = WorkoutMuted,
                        onClick = {
                            dismissThen {
                                pendingTelemetryExport = info.fileName
                                dialog = null
                                telemetryExportLauncher.launch(info.fileName)
                            }
                        },
                        trailing = { Chevron(tint = WorkoutMuted) },
                    )
                    DarkSettingsDivider()
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PillButton(
                    text = "clear all",
                    onClick = {
                        dismissThen {
                            onDeleteTelemetrySessions()
                            dialog = null
                        }
                    },
                    style = PillStyle.Glass,
                    height = 52.dp,
                    modifier = Modifier.weight(1f),
                )
                PillButton(
                    text = "done",
                    onClick = dismissSheet,
                    height = 52.dp,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        null -> Unit
    }

    pendingImportUri?.let { uri ->
        WattsBottomSheet(onDismissRequest = { pendingImportUri = null }) {
            val dismissSheet = rememberSheetDismiss { pendingImportUri = null }
            val dismissThen = rememberSheetDismissThen()
            Text(
                text = "import backup?",
                style = WattsType.dialogTitle,
                color = colors.ink,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "this replaces your local history (${dashboard.workouts.size} saved) and sets your start date from the backup. imported workouts are not sent to the global count, and any unsent contributions are cleared.",
                color = colors.inkMuted,
                style = WattsType.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PillButton(
                    text = "keep it",
                    onClick = dismissSheet,
                    modifier = Modifier.weight(1f),
                    style = PillStyle.Surface,
                    height = 52.dp,
                )
                PillButton(
                    text = "import",
                    onClick = {
                        dismissThen {
                            val selected = uri
                            pendingImportUri = null
                            onImportData(selected)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    height = 52.dp,
                )
            }
        }
    }

    googleDriveState.restorePreview?.let { preview ->
        val noun = if (preview.workoutCount == 1) "workout" else "workouts"
        val modifiedLine = preview.modifiedAtMs?.let { modifiedAt ->
            " last modified ${formatLongDateTime(modifiedAt, is24Hour = is24Hour)}."
        }.orEmpty()
        WattsBottomSheet(onDismissRequest = onCancelGoogleDriveRestore) {
            val dismissSheet = rememberSheetDismiss(onCancelGoogleDriveRestore)
            val dismissThen = rememberSheetDismissThen()
            Text(
                text = "restore from google drive?",
                style = WattsType.dialogTitle,
                color = colors.ink,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "this replaces your local history (${dashboard.workouts.size} saved) with ${preview.workoutCount} $noun (${formatCount(preview.totalReps)} reps) from google drive.$modifiedLine your history starts ${preview.trackingSince}. imported workouts are not sent to the global count, and any unsent contributions are cleared.",
                color = colors.inkMuted,
                style = WattsType.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PillButton(
                    text = "keep it",
                    onClick = dismissSheet,
                    modifier = Modifier.weight(1f),
                    style = PillStyle.Surface,
                    height = 52.dp,
                )
                PillButton(
                    text = "restore",
                    onClick = { dismissThen { onConfirmGoogleDriveRestore() } },
                    modifier = Modifier.weight(1f),
                    height = 52.dp,
                )
            }
        }
    }

    if (backupMessage != null) {
        WattsBottomSheet(onDismissRequest = onDismissBackupMessage) {
            val dismissSheet = rememberSheetDismiss(onDismissBackupMessage)
            Text(
                text = "backup",
                style = WattsType.dialogTitle,
                color = colors.ink,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = backupMessage,
                color = colors.inkMuted,
                style = WattsType.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
            )
            Spacer(Modifier.height(20.dp))
            PillButton(
                text = "ok",
                onClick = dismissSheet,
                modifier = Modifier.fillMaxWidth(),
                height = 52.dp,
            )
        }
    }

    if (telemetryMessage != null) {
        WattsBottomSheet(onDismissRequest = onDismissTelemetryMessage) {
            val dismissSheet = rememberSheetDismiss(onDismissTelemetryMessage)
            Text(
                text = "telemetry",
                style = WattsType.dialogTitle,
                color = colors.ink,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = telemetryMessage,
                color = colors.inkMuted,
                style = WattsType.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
            )
            Spacer(Modifier.height(20.dp))
            PillButton(
                text = "ok",
                onClick = dismissSheet,
                modifier = Modifier.fillMaxWidth(),
                height = 52.dp,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String, color: Color = WattsTheme.colors.inkMuted) {
    Text(
        text = text,
        color = color,
        style = TextStyle(
            fontFamily = InterTight,
            fontWeight = FontWeight.Bold,
            fontSize = 14.5.sp,
            lineHeight = 18.sp,
            letterSpacing = (-0.1).sp,
        ),
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    WattsCard(modifier = Modifier.fillMaxWidth(), radius = 28.dp) {
        content()
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = WattsTheme.colors.hairline,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
}

@Composable
private fun DarkSettingsCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = WorkoutDock,
        contentColor = WorkoutText,
        border = BorderStroke(1.dp, WorkoutGlassBorder),
    ) {
        Column(content = { content() })
    }
}

@Composable
private fun DarkSettingsDivider() {
    HorizontalDivider(
        color = WorkoutGlassBorder,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
}

@Composable
private fun Chevron(tint: Color = WattsTheme.colors.inkMuted) {
    Icon(
        imageVector = Icons.Rounded.ChevronRight,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(20.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val context = LocalContext.current
    val colors = WattsTheme.colors
    val timeState = rememberTimePickerState(
        initialHour = (initialMinutes / 60).coerceIn(0, 23),
        initialMinute = (initialMinutes % 60).coerceIn(0, 59),
        is24Hour = DateFormat.is24HourFormat(context),
    )
    WattsBottomSheet(onDismissRequest = onDismiss) {
        val dismissSheet = rememberSheetDismiss(onDismiss)
        val dismissThen = rememberSheetDismissThen()
        Text(
            text = "daily nudge",
            color = colors.ink,
            style = WattsType.dialogTitle,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "pick a time that fits your day.",
            color = colors.inkMuted,
            style = WattsType.settingSubtitle,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TimePicker(state = timeState)
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton(
                text = "cancel",
                onClick = dismissSheet,
                modifier = Modifier.weight(1f),
                style = PillStyle.Surface,
                height = 52.dp,
            )
            PillButton(
                text = "set time",
                onClick = {
                    dismissThen {
                        onConfirm(timeState.hour * 60 + timeState.minute)
                    }
                },
                modifier = Modifier.weight(1f),
                height = 52.dp,
            )
        }
    }
}

@Composable
private fun CountingGuideDialog(onDismiss: () -> Unit) {
    val colors = WattsTheme.colors
    WattsBottomSheet(onDismissRequest = onDismiss) {
        val dismissSheet = rememberSheetDismiss(onDismiss)
        Text(
            text = "counting guide",
            style = WattsType.dialogTitle,
            color = colors.ink,
        )
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.surfaceAlt)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                FaceDistanceArt(modifier = Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "set your phone on the floor one to two arms' lengths in front of you, facing up toward your face. start each set in plank position so the tracker can learn your top position.",
                color = colors.inkMuted,
                style = WattsType.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
            )
            Spacer(Modifier.height(12.dp))
            GuideTip("1", "front camera only. the rear camera is never used.")
            GuideTip("2", "even, steady light helps the tracker keep your face in view.")
            GuideTip("3", "dip close to the floor, then rise fully to finish the rep.")
            GuideTip("4", "if a rep is missed, tap +1. it counts exactly the same.")
            Spacer(Modifier.height(12.dp))
            Text(
                text = "frames are analysed live on-device by ML Kit and are never saved or uploaded.",
                color = colors.ink,
                style = WattsType.bodyStrong.copy(fontSize = 14.sp, lineHeight = 19.sp),
            )
            Spacer(Modifier.height(18.dp))
            PillButton(
                text = "got it",
                onClick = dismissSheet,
                modifier = Modifier.fillMaxWidth(),
                height = 52.dp,
            )
        }
    }
}

@Composable
private fun GuideTip(number: String, text: String) {
    val colors = WattsTheme.colors
    Row(
        modifier = Modifier.padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(22.dp)
                .background(colors.volt, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                color = colors.inkOnVolt,
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                ),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            color = colors.ink,
            style = WattsType.settingSubtitle.copy(fontSize = 14.sp, lineHeight = 19.sp),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PrivacyDialog(onDismiss: () -> Unit) {
    val colors = WattsTheme.colors
    WattsBottomSheet(onDismissRequest = onDismiss) {
        val dismissSheet = rememberSheetDismiss(onDismiss)
        Text(
            text = "privacy, plainly.",
            style = WattsType.dialogTitle,
            color = colors.ink,
        )
        Spacer(Modifier.height(18.dp))
        Column(
            modifier = Modifier
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            PrivacyBlock(
                heading = "stays on this phone",
                body = if (BuildConfig.CAMERA_COUNTING) {
                    "camera frames, face measurements, workout history, streak, settings and reminders."
                } else {
                    "workout history, streak, settings and reminders."
                },
            )
            PrivacyBlock(
                heading = "leaves only if you opt in",
                body = "each finished workout's rep count, a random install ID and its finish time are sent to the global counter server you're connected to.",
            )
            PrivacyBlock(
                heading = "google drive backup",
                body = "optional. when you tap back up or restore, google sign-in on this device grants access only to files watts up creates in your drive. watts up doesn't store your account or access tokens.",
            )
            PrivacyBlock(
                heading = "never collected",
                body = "location, contacts, advertising IDs, analytics or crash trackers.",
            )
            PrivacyBlock(
                heading = "you're in control",
                body = "switch off sharing at any time; queued unsent reps are deleted immediately. reps the server already accepted can't be un-counted.",
            )
        }
        Spacer(Modifier.height(16.dp))
        PillButton(
            text = "close",
            onClick = dismissSheet,
            modifier = Modifier.fillMaxWidth(),
            height = 52.dp,
        )
    }
}

@Composable
private fun PrivacyBlock(heading: String, body: String) {
    val colors = WattsTheme.colors
    Column(modifier = Modifier.padding(bottom = 18.dp)) {
        Text(
            text = heading,
            color = colors.ink,
            style = WattsType.settingTitle.copy(fontSize = 15.sp, lineHeight = 20.sp),
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = body,
            color = colors.inkMuted,
            style = WattsType.settingSubtitle.copy(fontSize = 14.sp, lineHeight = 21.sp),
        )
    }
}

@Composable
private fun LicencesDialog(onDismiss: () -> Unit) {
    val colors = WattsTheme.colors
    WattsBottomSheet(onDismissRequest = onDismiss) {
        val dismissSheet = rememberSheetDismiss(onDismiss)
        Text(
            text = "licences",
            style = WattsType.dialogTitle,
            color = colors.ink,
        )
        Spacer(Modifier.height(18.dp))
        Column(
            modifier = Modifier
                .heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            LicenceLine("watts up", "GPL-3.0")
            LicenceLine("Plus Jakarta Sans", "SIL Open Font License 1.1")
            LicenceLine("JetBrains Mono", "SIL Open Font License 1.1")
            LicenceLine(
                if (BuildConfig.CAMERA_COUNTING) {
                    "AndroidX, Jetpack Compose, CameraX, Room, DataStore, Lifecycle"
                } else {
                    "AndroidX, Jetpack Compose, Room, DataStore, Lifecycle"
                },
                "Apache License 2.0",
            )
            LicenceLine("Kotlin, kotlinx.coroutines, kotlinx.serialization", "Apache License 2.0")
            LicenceLine("OkHttp", "Apache License 2.0")
            LicenceLine("Google Play services Auth, Google Drive API", "Google APIs Terms of Service")
            if (BuildConfig.CAMERA_COUNTING) {
                LicenceLine("ML Kit Face Detection", "Google APIs Terms · ML Kit Terms")
            }
            LicenceLine("Bun · TypeScript", "MIT · Apache License 2.0")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "font licence texts are bundled with the project in docs/licenses.",
                color = colors.inkMuted,
                style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
            )
        }
        Spacer(Modifier.height(16.dp))
        PillButton(
            text = "close",
            onClick = dismissSheet,
            modifier = Modifier.fillMaxWidth(),
            height = 52.dp,
        )
    }
}

@Composable
private fun LicenceLine(name: String, licence: String) {
    val colors = WattsTheme.colors
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(
            text = name,
            color = colors.ink,
            style = WattsType.settingTitle.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = licence,
            color = colors.inkMuted,
            style = WattsType.caption.copy(fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 15.sp),
        )
    }
}

@Composable
private fun ServerDialog(
    currentUrl: String,
    defaultUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val colors = WattsTheme.colors
    var draft by remember { mutableStateOf(currentUrl) }
    var error by remember { mutableStateOf<String?>(null) }

    val submit: ((String) -> Unit) -> Unit = { onValid ->
        val normalized = draft.trim().trimEnd('/')
        val parsed = normalized.toHttpUrlOrNull()
        when {
            normalized.isEmpty() -> error = "enter a server URL"
            parsed == null || (parsed.scheme != "http" && parsed.scheme != "https") || parsed.host.isBlank() ->
                error = "use a full http:// or https:// URL"
            else -> onValid(normalized)
        }
    }

    WattsBottomSheet(onDismissRequest = onDismiss) {
        val dismissSheet = rememberSheetDismiss(onDismiss)
        val dismissThen = rememberSheetDismissThen()
        val submitDraft = {
            submit { normalized -> dismissThen { onSave(normalized) } }
        }
        Text(
            text = "global counter server",
            style = WattsType.dialogTitle,
            color = colors.ink,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "point watts up at your own counter. the app streams the live total over Server-Sent Events and posts opt-in contributions here.",
            color = colors.inkMuted,
            style = WattsType.body.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
        )
        Spacer(Modifier.height(14.dp))
        val fieldShape = RoundedCornerShape(18.dp)
        BasicTextField(
            value = draft,
            onValueChange = {
                draft = it
                error = null
            },
            singleLine = true,
            textStyle = WattsType.body.copy(
                fontSize = 15.sp,
                lineHeight = 20.sp,
                color = colors.ink,
            ),
            cursorBrush = SolidColor(colors.ink),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submitDraft() }),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(fieldShape)
                        .background(colors.surfaceAlt, fieldShape)
                        .border(1.dp, if (error != null) colors.danger else colors.hairline, fieldShape)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            text = "https://your-server:8787",
                            color = colors.inkFaint,
                            style = WattsType.body.copy(fontSize = 15.sp, lineHeight = 20.sp),
                        )
                    }
                    innerTextField()
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = error ?: "default: $defaultUrl. you can point it at your own watts up server instead.",
            color = if (error != null) colors.danger else colors.inkMuted,
            style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton(
                text = "cancel",
                onClick = dismissSheet,
                modifier = Modifier.weight(1f),
                style = PillStyle.Surface,
                height = 52.dp,
            )
            PillButton(
                text = "save",
                onClick = { submitDraft() },
                modifier = Modifier.weight(1f),
                height = 52.dp,
            )
        }
    }
}

private const val REPOSITORY_URL = "https://github.com/crqch/wattsup"
private const val DEFAULT_SERVER_URL_HINT = "https://wattsup.crqch.dev"

private fun serverHost(url: String): String {
    val parsed = url.trim().trimEnd('/').toHttpUrlOrNull() ?: return url
    val defaultPort = (parsed.scheme == "http" && parsed.port == 80) || (parsed.scheme == "https" && parsed.port == 443)
    return if (defaultPort) parsed.host else "${parsed.host}:${parsed.port}"
}

private fun openUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
