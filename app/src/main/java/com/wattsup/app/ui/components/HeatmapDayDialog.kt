package com.wattsup.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.HeatmapBadge
import com.wattsup.app.domain.HeatmapCalculator
import com.wattsup.app.domain.HeatmapDay
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.util.formatCount
import com.wattsup.app.util.formatDuration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Reusable detail dialog for a selected heatmap day. Shows the date, total reps, achievement
 * badges pinned to that date (rotated emoji + label), and the workouts logged that day. Callers
 * may pass all workouts and badges or pre-filtered lists; both are filtered by [HeatmapDay.date]
 * here.
 */
@Composable
fun HeatmapDayDetailDialog(
    day: HeatmapDay,
    workouts: List<Workout>,
    badges: List<HeatmapBadge>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    is24Hour: Boolean = false,
    achievementsForDay: List<HeatmapBadge> = emptyList(),
    onOpenWorkout: (String) -> Unit = {},
) {
    val colors = WattsTheme.colors
    val locale = Locale.getDefault()
    val logs = if (day.isFuture || day.isBeforeTracking) {
        emptyList()
    } else {
        HeatmapCalculator.workoutsForDay(workouts, day.date)
    }
    val dayBadges = (achievementsForDay + HeatmapCalculator.badgesForDay(badges, day.date))
        .distinctBy { it.label to it.emoji }
    val dateTitle = DateTimeFormatter.ofPattern("MMM d, yyyy", locale)
        .format(day.date)
        .lowercase(locale)
    val subtitle = buildString {
        append(DateTimeFormatter.ofPattern("EEEE", locale).format(day.date).lowercase(locale))
        when {
            day.isFuture -> append(" · upcoming")
            day.isToday -> append(" · today")
            day.isFirstDay -> append(" · started tracking")
        }
    }
    val repsDescription = if (day.reps == 1) {
        "1 push-up"
    } else {
        "${formatCount(day.reps)} push-ups"
    }

    WattsBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        // Opens at the half-height anchor and can be pulled up to a full-screen drawer.
        partiallyExpanded = true,
        fillAvailableHeight = true,
    ) {
        val dismissSheet = rememberSheetDismiss(onDismiss)
        val dismissThen = rememberSheetDismissThen()
        Text(
            text = dateTitle,
            style = WattsType.dialogTitle,
            color = colors.ink,
        )
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = subtitle,
                color = colors.inkMuted,
                style = WattsType.settingSubtitle.copy(fontSize = 13.sp, lineHeight = 17.sp),
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                RollingNumber(
                    value = day.reps,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Black,
                        fontSize = 38.sp,
                        lineHeight = 40.sp,
                        letterSpacing = (-1.2).sp,
                    ),
                    color = colors.ink,
                    durationMs = 480,
                    formatter = { formatCount(it) },
                    contentDescription = repsDescription,
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = if (day.reps == 1) "push-up" else "push-ups",
                    color = colors.inkMuted,
                    style = WattsType.bodyStrong.copy(fontSize = 15.sp, lineHeight = 20.sp),
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }

            if (dayBadges.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                MicroLabel(text = "ACHIEVEMENTS EARNED")
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    dayBadges.forEach { badge ->
                        HeatmapAchievementRow(badge = badge)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            if (logs.isEmpty()) {
                HeatmapDayEmptyState(day = day, hasReps = day.reps > 0)
            } else {
                MicroLabel(text = "workout logs")
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    logs.forEach { workout ->
                        HeatmapWorkoutLogCard(
                            workout = workout,
                            is24Hour = is24Hour,
                            locale = locale,
                            onClick = {
                                dismissThen { onOpenWorkout(workout.id) }
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        PillButton(
            text = "done",
            onClick = dismissSheet,
            modifier = Modifier.fillMaxWidth(),
            height = 52.dp,
        )
    }
}

@Composable
private fun HeatmapAchievementRow(badge: HeatmapBadge) {
    val colors = WattsTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.volt.copy(alpha = if (colors.isDark) 0.16f else 0.30f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = badge.emoji,
                style = TextStyle(fontSize = 20.sp, lineHeight = 22.sp),
                modifier = Modifier.rotate(badge.rotationDegrees),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = badge.label.ifBlank { "achievement" },
                color = colors.ink,
                style = WattsType.settingTitle.copy(fontSize = 15.sp, lineHeight = 19.sp),
            )
            if (badge.description.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = badge.description,
                    color = colors.inkMuted,
                    style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                )
            }
        }
    }
}

@Composable
private fun HeatmapDayEmptyState(day: HeatmapDay, hasReps: Boolean) {
    val colors = WattsTheme.colors
    val message = when {
        day.isFuture -> "this day hasn't happened yet."
        day.isBeforeTracking -> "this day is before tracking started."
        hasReps -> "no workout details logged for this day."
        else -> "no push-ups logged this day."
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceAlt)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Text(
            text = message,
            color = colors.inkMuted,
            style = WattsType.settingSubtitle.copy(fontSize = 14.sp, lineHeight = 19.sp),
        )
    }
}

@Composable
private fun HeatmapWorkoutLogCard(
    workout: Workout,
    is24Hour: Boolean,
    locale: Locale,
    onClick: () -> Unit,
) {
    val colors = WattsTheme.colors
    val setCount = workout.sets.size
    val meta = buildString {
        if (setCount > 0) {
            append(setCount)
            append(if (setCount == 1) " set" else " sets")
            append(" · ")
        }
        append("active ")
        append(formatDuration(workout.durationMs))
    }
    val time = formatHeatmapLogTime(workout.startedAt, is24Hour, locale)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("heatmapWorkoutLog-${workout.id}")
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceAlt)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RollingNumber(
                value = workout.reps,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = 24.sp,
                    lineHeight = 26.sp,
                    letterSpacing = (-0.7).sp,
                ),
                color = colors.ink,
                durationMs = 420,
                formatter = { formatCount(it) },
                contentDescription = "${formatCount(workout.reps)} ${if (workout.reps == 1) "rep" else "reps"}",
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = if (workout.reps == 1) "rep" else "reps",
                color = colors.inkMuted,
                style = WattsType.settingSubtitle.copy(fontSize = 13.sp, lineHeight = 16.sp),
                modifier = Modifier.weight(1f),
            )
            if (time.isNotEmpty()) {
                Text(
                    text = time,
                    color = colors.inkMuted,
                    style = WattsType.caption.copy(fontSize = 10.sp, lineHeight = 12.sp),
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = meta,
            color = colors.inkMuted,
            style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
        )
        if (workout.sets.isNotEmpty()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = "sets  " + workout.sets.joinToString(" · "),
                color = colors.ink,
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    letterSpacing = 0.2.sp,
                ),
            )
        }
    }
}

private fun formatHeatmapLogTime(epochMs: Long, is24Hour: Boolean, locale: Locale): String {
    if (epochMs <= 0L) return ""
    val zoned = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
    return DateTimeFormatter.ofPattern(pattern, locale).format(zoned).lowercase(locale)
}
