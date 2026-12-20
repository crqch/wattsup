package com.wattsup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.MissedDayGap
import com.wattsup.app.domain.ProfileDefaults
import com.wattsup.app.domain.StreakFreeze
import com.wattsup.app.ui.components.GhostTextButton
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.PillStyle
import com.wattsup.app.ui.components.WattsBottomSheet
import com.wattsup.app.ui.components.WattsDialog
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun EditProfileDialog(
    initialName: String,
    initialAvatar: String,
    onDismiss: () -> Unit,
    onSave: (name: String, avatar: String) -> Unit,
) {
    val colors = WattsTheme.colors
    var name by remember { mutableStateOf(initialName) }
    var avatar by remember { mutableStateOf(initialAvatar) }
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
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .background(colors.surfaceAlt, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = avatar.ifBlank { "✨" },
                    style = TextStyle(fontSize = 32.sp, lineHeight = 36.sp),
                )
            }
            Spacer(Modifier.width(14.dp))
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
        Spacer(Modifier.height(18.dp))
        MicroLabel(text = "AVATAR")
        Spacer(Modifier.height(9.dp))
        AvatarPicker(selected = avatar, onSelect = { avatar = it })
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
                onClick = { onSave(name, avatar) },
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
internal fun AvatarPicker(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WattsTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        ProfileDefaults.avatars.chunked(4).forEach { rowAvatars ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                rowAvatars.forEach { option ->
                    val isSelected = selected == option
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(if (isSelected) colors.volt else colors.surfaceAlt, RoundedCornerShape(17.dp))
                            .border(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) colors.ink else colors.hairline,
                                RoundedCornerShape(17.dp),
                            )
                            .clickable(role = Role.RadioButton) { onSelect(option) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = option,
                            style = TextStyle(fontSize = 24.sp, lineHeight = 27.sp),
                        )
                    }
                }
            }
        }
    }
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
            text = "streak freeze",
            style = WattsType.dialogTitle,
            color = colors.ink,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "missed a day? freeze it to keep your streak alive. the reason is just for you.",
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
            MicroLabel(text = "MISSED DAYS")
            Spacer(Modifier.height(8.dp))
            if (gaps.isEmpty()) {
                Text(
                    text = "no missed days to freeze. your streak is intact.",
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
                    val dayLabel = if (gap.days == 1) "1 day" else "${gap.days} days"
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
                            text = "freeze",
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
                        text = "+${gaps.size - 12} older gaps. restore history or freeze the most recent one.",
                        color = colors.inkMuted,
                        style = WattsType.settingSubtitle.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            MicroLabel(text = "FREEZE LOG")
            Spacer(Modifier.height(8.dp))
            if (freezes.isEmpty()) {
                Text(
                    text = "no freezes yet.",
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
        title = "freeze these days?",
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
                text = "freeze",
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
