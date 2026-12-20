package com.wattsup.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.data.ProfilePhotoStore
import com.wattsup.app.domain.AchievementSession
import com.wattsup.app.domain.MissedDayGap
import com.wattsup.app.domain.ProfileDefaults
import com.wattsup.app.domain.StreakFreeze
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.components.GhostTextButton
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.PillStyle
import com.wattsup.app.ui.components.WattsBottomSheet
import com.wattsup.app.ui.components.WattsDialog
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.util.formatCount
import com.wattsup.app.util.formatDuration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Decodes a stored profile photo filename or just-picked URI without blocking composition. */
@Composable
internal fun rememberProfilePhotoBitmap(photo: String): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(photo, context) {
        mutableStateOf(ProfilePhotoStore.cachedBitmap(photo)?.asImageBitmap())
    }
    LaunchedEffect(photo, context) {
        if (bitmap != null) return@LaunchedEffect
        bitmap = if (photo.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                ProfilePhotoStore.decode(context, photo)?.asImageBitmap()
            }
        }
    }
    return bitmap
}

/** Circular profile picture with a clean initial-letter fallback when none is set. */
@Composable
internal fun ProfilePhotoAvatar(
    photo: String,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = WattsTheme.colors
    val bitmap = rememberProfilePhotoBitmap(photo)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.surfaceAlt, CircleShape)
            .border(1.dp, colors.hairline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
        } else {
            val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString().orEmpty()
            if (initial.isNotEmpty()) {
                Text(
                    text = initial,
                    color = colors.ink,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Black,
                        fontSize = (size.value * 0.42f).sp,
                        lineHeight = (size.value * 0.46f).sp,
                    ),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(size * 0.46f),
                )
            }
        }
    }
}

/**
 * Interactive profile photo: pressing the picture itself opens the native photo picker. A camera
 * badge mirrors that action, and a small X badge removes the photo when one is set.
 */
@Composable
internal fun EditableProfilePhoto(
    photo: String,
    name: String,
    size: Dp,
    onPhotoChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    showRemove: Boolean = true,
) {
    val colors = WattsTheme.colors
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onPhotoChange(uri.toString())
    }
    val pick: () -> Unit = {
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    val pickLabel = if (photo.isBlank()) "choose profile photo" else "change profile photo"
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        ProfilePhotoAvatar(
            photo = photo,
            name = name,
            size = size,
            modifier = Modifier.clickable(
                role = Role.Button,
                onClickLabel = pickLabel,
                onClick = pick,
            ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(if (size >= 80.dp) 30.dp else 26.dp)
                .clip(CircleShape)
                .background(colors.volt)
                .border(2.dp, colors.surface, CircleShape)
                .clickable(role = Role.Button, onClick = pick)
                .semantics { contentDescription = pickLabel },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoCamera,
                contentDescription = null,
                tint = colors.inkOnVolt,
                modifier = Modifier.size(15.dp),
            )
        }
        if (showRemove && photo.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceAlt)
                    .border(1.dp, colors.hairline, CircleShape)
                    .clickable(role = Role.Button) { onPhotoChange("") }
                    .semantics { contentDescription = "remove profile photo" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = colors.ink,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
fun EditProfileDialog(
    initialName: String,
    initialPhoto: String,
    onDismiss: () -> Unit,
    onSave: (name: String, photo: String) -> Unit,
) {
    val colors = WattsTheme.colors
    var name by remember { mutableStateOf(initialName) }
    var photo by remember { mutableStateOf(initialPhoto) }
    WattsBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = "edit profile",
            style = WattsType.dialogTitle,
            color = colors.ink,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditableProfilePhoto(
                photo = photo,
                name = name,
                size = 84.dp,
                onPhotoChange = { photo = it },
            )
            Spacer(Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                MicroLabel(text = "NAME")
                Spacer(Modifier.height(6.dp))
                ProfileNameField(
                    value = name,
                    onValueChange = { name = it.take(ProfileDefaults.MAX_NAME_LENGTH) },
                    placeholder = "your name",
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton(
                text = "cancel",
                onClick = onDismiss,
                style = PillStyle.Surface,
                height = 52.dp,
                modifier = Modifier.weight(1f),
            )
            PillButton(
                text = "save",
                onClick = { onSave(name, photo) },
                height = 52.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun ProfileNameField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = WattsTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceAlt)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                color = colors.ink,
            ),
            cursorBrush = SolidColor(colors.ink),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = colors.inkFaint,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                        ),
                    )
                }
                inner()
            },
        )
    }
}

@Composable
fun AchievementSessionsSheet(
    title: String,
    emoji: String,
    description: String,
    sessions: List<AchievementSession>,
    workouts: Map<String, Workout>,
    onOpenWorkout: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = WattsTheme.colors
    val rows = sessions.mapNotNull { session -> workouts[session.workoutId]?.let { session to it } }
    WattsBottomSheet(onDismissRequest = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceAlt),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = emoji, style = TextStyle(fontSize = 24.sp, lineHeight = 27.sp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.ink,
                    style = WattsType.dialogTitle.copy(fontSize = 24.sp, lineHeight = 27.sp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    color = colors.inkMuted,
                    style = WattsType.settingSubtitle.copy(fontSize = 13.sp, lineHeight = 18.sp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MicroLabel(
                text = when (rows.size) {
                    0 -> "NO SESSIONS LINKED"
                    1 -> "1 SESSION"
                    else -> "${rows.size} SESSIONS"
                },
            )
            if (rows.isNotEmpty()) {
                Text(
                    text = "${formatCount(rows.sumOf { it.second.reps })} REPS",
                    color = colors.inkMuted,
                    style = WattsType.label.copy(fontSize = 10.sp, lineHeight = 12.sp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (rows.isEmpty()) {
                Text(
                    text = "this unlock is tied to your tracking calendar rather than one workout.",
                    color = colors.inkMuted,
                    style = WattsType.settingSubtitle.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surfaceAlt)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                )
            } else {
                rows.forEach { (session, workout) ->
                    val setCount = workout.sets.size
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceAlt)
                            .clickable(role = Role.Button) {
                                onDismiss()
                                onOpenWorkout(workout.id)
                            }
                            .padding(start = 14.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatSessionDate(session.date),
                                color = colors.ink,
                                style = WattsType.settingTitle.copy(fontSize = 15.sp, lineHeight = 19.sp),
                            )
                            if (session.milestone.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = session.milestone,
                                    color = colors.ink,
                                    style = TextStyle(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${workout.reps} reps · $setCount ${if (setCount == 1) "set" else "sets"} · ${formatDuration(workout.durationMs)}",
                                color = colors.inkMuted,
                                style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        PillButton(
            text = "done",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            height = 52.dp,
        )
    }
}

private fun formatSessionDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
    val pattern = if (date.year == LocalDate.now().year) "MMM d" else "MMM d, yyyy"
    return DateTimeFormatter.ofPattern(pattern, locale).format(date).lowercase(locale)
}

@Composable
fun StreakFreezeSheet(
    freezes: List<StreakFreeze>,
    gaps: List<MissedDayGap>,
    onDismiss: () -> Unit,
    onAddFreeze: (LocalDate, LocalDate, String) -> Unit,
    onRemoveFreeze: (String) -> Unit,
) {
    val colors = WattsTheme.colors
    var pendingGap by remember { mutableStateOf<MissedDayGap?>(null) }
    WattsBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = "restore your streak",
            style = WattsType.dialogTitle,
            color = colors.ink,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "missed a day doesn't have to reset your progress. restore the missed day to keep your streak going — it adds no reps, and the reason stays private in your log.",
            color = colors.inkMuted,
            style = WattsType.body.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
        )
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            MicroLabel(text = "MISSED DAYS TO RESTORE")
            Spacer(Modifier.height(8.dp))
            if (gaps.isEmpty()) {
                Text(
                    text = "no missed days to restore. your streak is intact.",
                    color = colors.inkMuted,
                    style = WattsType.settingSubtitle.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surfaceAlt)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                )
            } else {
                gaps.take(12).forEach { gap ->
                    val dayLabel = if (gap.days == 1) "1 missed day" else "${gap.days} missed days"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceAlt)
                            .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatDateRange(gap.startDate, gap.endDate),
                                color = colors.ink,
                                style = WattsType.settingTitle.copy(fontSize = 15.sp, lineHeight = 19.sp),
                            )
                            Text(
                                text = dayLabel,
                                color = colors.inkMuted,
                                style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        PillButton(
                            text = "restore",
                            onClick = { pendingGap = gap },
                            height = 40.dp,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 15.dp,
                                vertical = 6.dp,
                            ),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (gaps.size > 12) {
                    Text(
                        text = "+${gaps.size - 12} older gaps. restore the most recent one first.",
                        color = colors.inkMuted,
                        style = WattsType.settingSubtitle.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            MicroLabel(text = "RESTORED DAYS · PRIVATE LOG")
            Spacer(Modifier.height(8.dp))
            if (freezes.isEmpty()) {
                Text(
                    text = "nothing restored yet.",
                    color = colors.inkMuted,
                    style = WattsType.settingSubtitle.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surfaceAlt)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                )
            } else {
                freezes.forEach { freeze ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceAlt)
                            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "❄️",
                            style = TextStyle(fontSize = 16.sp, lineHeight = 19.sp),
                            modifier = Modifier.padding(top = 1.dp),
                        )
                        Spacer(Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatDateRange(freeze.startDate, freeze.endDate),
                                color = colors.ink,
                                style = WattsType.settingTitle.copy(fontSize = 14.5.sp, lineHeight = 18.sp),
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = freeze.reason.ifBlank { "no reason added" },
                                color = colors.inkMuted,
                                style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                            )
                        }
                        GhostTextButton(
                            text = "remove",
                            onClick = { onRemoveFreeze(freeze.id) },
                            color = colors.danger,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(14.dp))
        PillButton(
            text = "done",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            height = 52.dp,
        )
    }

    pendingGap?.let { gap ->
        FreezeReasonDialog(
            gap = gap,
            onDismiss = { pendingGap = null },
            onConfirm = { reason ->
                pendingGap = null
                onAddFreeze(gap.startDate, gap.endDate, reason)
            },
        )
    }
}

@Composable
private fun FreezeReasonDialog(
    gap: MissedDayGap,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val colors = WattsTheme.colors
    var reason by remember { mutableStateOf("") }
    WattsDialog(
        onDismissRequest = onDismiss,
        title = "restore these days?",
    ) {
        Text(
            text = "${formatDateRange(gap.startDate, gap.endDate)} · ${if (gap.days == 1) "1 day" else "${gap.days} days"}. this restores your streak continuity. only you will see the reason.",
            color = colors.inkMuted,
            style = WattsType.body.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
        )
        Spacer(Modifier.height(14.dp))
        ProfileNameField(
            value = reason,
            onValueChange = { reason = it.take(StreakFreezeReasonLimit) },
            placeholder = "reason (optional)",
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton(
                text = "cancel",
                onClick = onDismiss,
                style = PillStyle.Surface,
                height = 50.dp,
                modifier = Modifier.weight(1f),
            )
            PillButton(
                text = "restore",
                onClick = { onConfirm(reason) },
                height = 50.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private const val StreakFreezeReasonLimit = 140

internal fun formatDateRange(start: LocalDate, end: LocalDate, locale: Locale = Locale.getDefault()): String {
    val formatter = DateTimeFormatter.ofPattern("MMM d", locale)
    val yearFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", locale)
    return if (start == end) {
        yearFormatter.format(start).lowercase(locale)
    } else {
        "${formatter.format(start).lowercase(locale)} – ${formatter.format(end).lowercase(locale)}, ${end.year}"
    }
}
