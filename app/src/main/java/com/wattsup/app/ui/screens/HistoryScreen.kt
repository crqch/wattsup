package com.wattsup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.DashboardData
import com.wattsup.app.domain.DayBar
import com.wattsup.app.domain.HeatmapCalculator
import com.wattsup.app.domain.HeatmapDay
import com.wattsup.app.domain.PushupHeatmap
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.components.CircleIconButton
import com.wattsup.app.ui.components.HeatmapDayDetailDialog
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.PushupHeatmapGrid
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.components.RollingNumber
import com.wattsup.app.ui.components.SegmentedControl
import com.wattsup.app.ui.components.WattsCard
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.util.formatCompactCount
import com.wattsup.app.util.formatDuration
import com.wattsup.app.util.formatShortDuration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * History: list and heatmap views. The list shows the 7-day bar card and day-grouped workout
 * rows; the heatmap shows the last 15 weeks of push-up activity limited to the tracking window,
 * with a rotated hatching-chick milestone on day one. Both modes use the selected week start
 * (Sunday or Monday). Tapping a row opens [HistoryDetailScreen].
 */
@Composable
fun HistoryScreen(
    dashboard: DashboardData,
    onBack: () -> Unit,
    onStartWorkout: () -> Unit,
    onOpenWorkout: (String) -> Unit,
    modifier: Modifier = Modifier,
    trackingSince: LocalDate = LocalDate.now(),
    weekStart: WeekStart = WeekStart.SUNDAY,
    today: LocalDate = LocalDate.now(),
) {
    val colors = WattsTheme.colors
    val effectiveSince = if (trackingSince.isAfter(today)) today else trackingSince
    var showHeatmap by rememberSaveable { mutableStateOf(false) }
    var selectedDay by remember { mutableStateOf<HeatmapDay?>(null) }
    val heatmap = remember(dashboard.workouts, today, weekStart, effectiveSince) {
        HeatmapCalculator.compute(
            workouts = dashboard.workouts,
            today = today,
            weeks = HeatmapCalculator.DEFAULT_WEEKS,
            weekStart = weekStart,
            trackingSince = effectiveSince,
        )
    }
    val startedLabel = remember(effectiveSince) {
        "started " + DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
            .format(effectiveSince)
            .lowercase(Locale.getDefault())
    }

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
            Spacer(Modifier.height(16.dp))
            SegmentedControl(
                options = listOf("list", "heatmap"),
                selectedIndex = if (showHeatmap) 1 else 0,
                onSelect = { showHeatmap = it == 1 },
            )
            Spacer(Modifier.height(16.dp))

            if (showHeatmap) {
                HistoryHeatmapCard(
                    heatmap = heatmap,
                    startedLabel = startedLabel,
                    onDayClick = { selectedDay = it },
                )
            } else if (dashboard.workouts.isEmpty()) {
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

    selectedDay?.let { day ->
        HeatmapDayDetailDialog(
            day = day,
            workouts = dashboard.workouts,
            badges = heatmap.badges,
            onDismiss = { selectedDay = null },
        )
    }
}

@Composable
private fun HistoryHeatmapCard(
    heatmap: PushupHeatmap,
    startedLabel: String,
    onDayClick: (HeatmapDay) -> Unit,
) {
    val colors = WattsTheme.colors
    WattsCard(modifier = Modifier.fillMaxWidth(), radius = 30.dp) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "push-up heatmap",
                    color = colors.ink,
                    style = WattsType.cardTitle.copy(fontSize = 21.sp, lineHeight = 24.sp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "${heatmap.currentStreak} day streak"
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Whatshot,
                        contentDescription = null,
                        tint = if (colors.isDark) colors.volt else colors.ink,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    RollingNumber(
                        value = heatmap.currentStreak,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            lineHeight = 21.sp,
                            letterSpacing = (-0.3).sp,
                        ),
                        color = colors.ink,
                        durationMs = 480,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            PushupHeatmapGrid(
                heatmap = heatmap,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                onDayClick = onDayClick,
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                HeatmapStat(
                    label = "reps",
                    value = heatmap.totalReps,
                    modifier = Modifier.weight(1f),
                    formatter = { formatCompactCount(it) },
                )
                HeatmapStat(
                    label = "active days",
                    value = heatmap.activeDays,
                    modifier = Modifier.weight(1f),
                )
                HeatmapStat(
                    label = "best day",
                    value = heatmap.bestDayReps,
                    modifier = Modifier.weight(1f),
                    formatter = { formatCompactCount(it) },
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "🐣",
                        style = TextStyle(fontSize = 13.sp, lineHeight = 15.sp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = startedLabel,
                        color = colors.inkMuted,
                        style = WattsType.settingSubtitle.copy(fontSize = 12.sp, lineHeight = 15.sp),
                    )
                }
                Text(
                    text = "last ${heatmap.weeks.size} weeks",
                    color = colors.inkMuted,
                    style = WattsType.settingSubtitle.copy(fontSize = 12.sp, lineHeight = 15.sp),
                )
            }
        }
    }
}

@Composable
private fun HeatmapStat(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    formatter: (Int) -> String = { "$it" },
) {
    val colors = WattsTheme.colors
    Column(modifier = modifier) {
        RollingNumber(
            value = value,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Bold,
                fontSize = 23.sp,
                lineHeight = 25.sp,
                letterSpacing = (-0.6).sp,
            ),
            color = colors.ink,
            durationMs = 520,
            formatter = formatter,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = colors.inkMuted,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
            ),
        )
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
            style = com.wattsup.app.ui.components.PillStyle.Volt,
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RollingNumber(
                        value = total,
                        style = WattsType.label.copy(
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            letterSpacing = 1.0.sp,
                        ),
                        color = colors.inkMuted,
                        durationMs = 520,
                        formatter = { formatCompactCount(it).uppercase() },
                    )
                    Text(
                        text = " REPS",
                        color = colors.inkMuted,
                        style = WattsType.label.copy(
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            letterSpacing = 1.0.sp,
                        ),
                    )
                }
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
        RollingNumber(
            value = workout.reps,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Black,
                fontSize = 31.sp,
                lineHeight = 32.sp,
                letterSpacing = (-1.1).sp,
            ),
            color = colors.ink,
            durationMs = 520,
            formatter = { it.toString() },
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
            RollingNumber(
                value = (workout.durationMs / 1000L).toInt().coerceAtLeast(0),
                color = colors.onInk,
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.5.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.3.sp,
                ),
                durationMs = 420,
                formatter = { formatShortDuration(it * 1000L) },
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
