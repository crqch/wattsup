package com.wattsup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.DashboardData
import com.wattsup.app.domain.DayBar
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.components.CircleIconButton
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.components.SignalRings
import com.wattsup.app.ui.components.WattsCard
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.util.formatCompactCount
import com.wattsup.app.util.formatCount
import com.wattsup.app.util.formatDuration
import com.wattsup.app.util.formatShortDuration

/**
 * History: empty state with a direct "start a set" action, or the 7-day bar card followed by
 * day-grouped workout rows. Tapping a row opens [HistoryDetailScreen].
 */
@Composable
fun HistoryScreen(
    dashboard: DashboardData,
    onBack: () -> Unit,
    onStartWorkout: () -> Unit,
    onOpenWorkout: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WattsTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        RadialGlow(
            modifier = Modifier.matchParentSize(),
            color = colors.volt,
            alpha = if (colors.isDark) 0.13f else 0.24f,
            centerXFraction = 0.94f,
            centerYFraction = 0.0f,
            radiusFraction = 0.78f,
        )
        SignalRings(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 160.dp, y = (-140).dp)
                .size(330.dp),
            color = if (colors.isDark) colors.volt else colors.ink,
            baseAlpha = if (colors.isDark) 0.34f else 0.24f,
            strokeWidth = 1.6.dp,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                CircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "back",
                    onClick = onBack,
                    size = 46.dp,
                    iconSize = 22.dp,
                )
                if (dashboard.workouts.isNotEmpty()) {
                    MicroLabel(text = "${dashboard.workouts.size} SAVED")
                }
            }
            Spacer(Modifier.height(16.dp))
            MicroLabel(text = "EVERY SET COUNTS")
            Spacer(Modifier.height(6.dp))
            Text(
                text = "your history",
                color = colors.ink,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = 44.sp,
                    lineHeight = 46.sp,
                    letterSpacing = (-2.2).sp,
                ),
            )
            Spacer(Modifier.height(18.dp))

            if (dashboard.workouts.isEmpty()) {
                HistoryEmpty(onStartWorkout = onStartWorkout)
            } else {
                Last7DaysCard(dashboard)
                dashboard.groups.forEach { group ->
                    Spacer(Modifier.height(20.dp))
                    MicroLabel(text = group.label)
                    Spacer(Modifier.height(9.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        group.workouts.forEach { workout ->
                            HistoryWorkoutCard(
                                workout = workout,
                                onClick = { onOpenWorkout(workout.id) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun HistoryEmpty(onStartWorkout: () -> Unit) {
    val colors = WattsTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            contentAlignment = Alignment.Center,
        ) {
            SignalRings(
                modifier = Modifier.fillMaxSize(),
                color = if (colors.isDark) colors.volt else colors.ink,
                baseAlpha = if (colors.isDark) 0.55f else 0.38f,
                strokeWidth = 1.8.dp,
                centerXFraction = 0.5f,
                centerYFraction = 0.5f,
                rotationDegrees = -12f,
            )
            Text(
                text = "0",
                color = colors.ink,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = 112.sp,
                    lineHeight = 112.sp,
                    letterSpacing = (-5).sp,
                ),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "no workouts yet.",
            color = colors.ink,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                lineHeight = 31.sp,
                letterSpacing = (-0.9).sp,
            ),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "your first set is one tap away.",
            color = colors.inkMuted,
            style = WattsType.body.copy(fontSize = 16.sp, lineHeight = 22.sp),
        )
        Spacer(Modifier.height(22.dp))
        PillButton(
            text = "start a set",
            onClick = onStartWorkout,
            modifier = Modifier.width(224.dp),
            leadingIcon = Icons.Rounded.PlayArrow,
            leadingIconInBadge = true,
        )
    }
}

@Composable
private fun Last7DaysCard(dashboard: DashboardData) {
    val colors = WattsTheme.colors
    val days = dashboard.last7Days
    val total = days.sumOf { it.reps }
    val maxReps = (days.maxOfOrNull { it.reps } ?: 0).coerceAtLeast(1)
    WattsCard(modifier = Modifier.fillMaxWidth(), radius = 30.dp) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "last 7 days",
                    color = colors.ink,
                    style = WattsType.cardTitle.copy(fontSize = 21.sp, lineHeight = 24.sp),
                )
                Text(
                    text = "${formatCompactCount(total).uppercase()} REPS",
                    color = colors.inkMuted,
                    style = WattsType.label.copy(fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 1.0.sp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                days.forEach { day ->
                    DayBarColumn(
                        day = day,
                        maxReps = maxReps,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayBarColumn(day: DayBar, maxReps: Int, modifier: Modifier = Modifier) {
    val colors = WattsTheme.colors
    val barHeight = if (day.reps > 0) {
        (84f * day.reps.toFloat() / maxReps.toFloat()).coerceAtLeast(10f).dp
    } else {
        6.dp
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .height(88.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (day.reps > 0) {
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(if (day.isToday) colors.volt else colors.ink),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(colors.inkFaint.copy(alpha = 0.40f), CircleShape),
                )
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = day.letter,
            color = if (day.isToday) colors.ink else colors.inkMuted,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 14.sp,
            ),
        )
    }
}

@Composable
private fun HistoryWorkoutCard(
    workout: Workout,
    onClick: () -> Unit,
) {
    val colors = WattsTheme.colors
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 18.dp, end = 14.dp, top = 15.dp, bottom = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = workout.reps.toString(),
            color = colors.ink,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Black,
                fontSize = 31.sp,
                lineHeight = 32.sp,
                letterSpacing = (-1.1).sp,
            ),
        )
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "push-ups",
                color = colors.ink,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    letterSpacing = (-0.2).sp,
                ),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${workout.sets.size} ${if (workout.sets.size == 1) "set" else "sets"} · ${formatDuration(workout.durationMs)}",
                color = colors.inkMuted,
                style = WattsType.settingSubtitle.copy(fontSize = 13.sp, lineHeight = 17.sp),
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(colors.ink)
                .padding(horizontal = 11.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = formatShortDuration(workout.durationMs),
                color = colors.onInk,
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.5.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.3.sp,
                ),
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(19.dp),
        )
    }
}
