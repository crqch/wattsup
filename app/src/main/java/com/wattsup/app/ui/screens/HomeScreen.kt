package com.wattsup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.AchievementSummary
import com.wattsup.app.domain.DashboardData
import com.wattsup.app.domain.GlobalUiState
import com.wattsup.app.domain.HeatmapDay
import com.wattsup.app.domain.HeatmapCalculator
import com.wattsup.app.domain.PushupHeatmap
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.ui.components.CircleIconButton
import com.wattsup.app.ui.components.HeatmapDayDetailDialog
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.PillStyle
import com.wattsup.app.ui.components.PushupHeatmapGrid
import com.wattsup.app.ui.components.RollingNumber
import com.wattsup.app.ui.components.StatCell
import com.wattsup.app.ui.components.WattsCard
import com.wattsup.app.ui.components.WattsWordmark
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.ui.theme.FieldBlack
import com.wattsup.app.ui.theme.WorkoutGlass
import com.wattsup.app.ui.theme.WorkoutGlassBorder
import com.wattsup.app.ui.theme.WorkoutMuted
import com.wattsup.app.ui.theme.WorkoutText
import com.wattsup.app.util.formatCompactCount
import com.wattsup.app.util.formatCount
import java.time.LocalDate

/**
 * Minimal Home: a paper content panel with bottom-rounded corners over the black lower field,
 * fixed neon start/history actions, today's hero count, the interactive progress heatmap and the
 * global counter outside any card on the black background.
 */
@Composable
fun HomeScreen(
    dashboard: DashboardData,
    global: GlobalUiState,
    onStartWorkout: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenWorkout: (String) -> Unit = {},
    achievements: AchievementSummary? = null,
    heatmap: PushupHeatmap = HeatmapCalculator.compute(
        workouts = dashboard.workouts,
        today = LocalDate.now(),
        weekStart = WeekStart.SUNDAY,
        scrollableHistory = true,
    ),
) {
    val colors = WattsTheme.colors
    var selectedDay by remember { mutableStateOf<HeatmapDay?>(null) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FieldBlack),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                        .background(colors.paper)
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 18.dp)
                            .height(48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        WattsWordmark(fontSize = 30.sp)
                        CircleIconButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = "settings",
                            onClick = onOpenSettings,
                            size = 44.dp,
                            iconSize = 21.dp,
                        )
                    }

                    TodayCard(dashboard, onClick = onOpenHistory)
                    Spacer(Modifier.height(12.dp))
                    HeatmapCard(
                        heatmap = heatmap,
                        onDayClick = { selectedDay = it },
                        onClick = onOpenProgress,
                    )
                    Spacer(Modifier.height(20.dp))
                }

                Spacer(Modifier.height(24.dp))
                GlobalCounterSection(global)
                Spacer(Modifier.height(18.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FieldBlack)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PillButton(
                    text = "start workout",
                    onClick = onStartWorkout,
                    modifier = Modifier.weight(1f),
                    style = PillStyle.Volt,
                )
                CircleIconButton(
                    icon = Icons.Rounded.Person,
                    contentDescription = "your profile",
                    onClick = onOpenProfile,
                    size = 58.dp,
                    iconSize = 23.dp,
                    containerColor = WorkoutGlass,
                    contentColor = WorkoutText,
                    borderColor = WorkoutGlassBorder,
                )
            }
        }
    }

    selectedDay?.let { day ->
        HeatmapDayDetailDialog(
            day = day,
            workouts = dashboard.workouts,
            badges = heatmap.badges,
            achievementsForDay = achievements?.heatmapBadgesOn(day.date).orEmpty(),
            onDismiss = { selectedDay = null },
            onOpenWorkout = { workoutId ->
                selectedDay = null
                onOpenWorkout(workoutId)
            },
        )
    }
}

@Composable
private fun TodayCard(dashboard: DashboardData, onClick: () -> Unit) {
    val colors = WattsTheme.colors
    val countText = formatCount(dashboard.todayReps)
    val heroSize = when {
        countText.length <= 3 -> 80.sp
        countText.length == 4 -> 72.sp
        countText.length == 5 -> 62.sp
        countText.length == 6 -> 54.sp
        countText.length == 7 -> 46.sp
        else -> 40.sp
    }
    WattsCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .semantics { contentDescription = "today's push-ups" }
            .clickable(role = Role.Button, onClickLabel = "open history", onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RollingNumber(
                value = dashboard.todayReps,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = heroSize,
                    lineHeight = heroSize * 0.86f,
                    letterSpacing = (-0.04f * heroSize.value).sp,
                ),
                color = colors.ink,
                contentDescription = "${dashboard.todayReps} push-ups today",
                durationMs = 680,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.padding(top = 3.dp)) {
                Text(
                    text = "push-ups",
                    color = colors.ink,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 24.sp,
                        letterSpacing = (-0.5).sp,
                    ),
                )
                Text(
                    text = "today",
                    color = colors.ink,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 25.sp,
                        letterSpacing = (-0.5).sp,
                    ),
                )
            }
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier.size(24.dp),
            )
        }
        Box(
            modifier = Modifier
                .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surfaceAlt)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                StatCell(
                    label = "this week",
                    value = dashboard.weekReps,
                    modifier = Modifier.weight(1f),
                )
                StatCell(
                    label = "this month",
                    value = dashboard.monthReps,
                    modifier = Modifier.weight(1f),
                )
                StatCell(
                    label = "all time",
                    value = dashboard.allTimeReps,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HeatmapCard(
    heatmap: PushupHeatmap,
    onDayClick: (HeatmapDay) -> Unit,
    onClick: () -> Unit,
) {
    val colors = WattsTheme.colors
    val activeLabel = if (heatmap.activeDays == 1) "1 active day" else "${heatmap.activeDays} active days"
    WattsCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .semantics { contentDescription = "open progress" }
                    .clickable(role = Role.Button, onClickLabel = "open progress", onClick = onClick)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "your progress",
                        color = colors.ink,
                        style = WattsType.cardTitle,
                    )
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.inkMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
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
            Spacer(Modifier.height(16.dp))
            PushupHeatmapGrid(
                heatmap = heatmap,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp),
                onDayClick = onDayClick,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "$activeLabel · ${formatCompactCount(heatmap.totalReps)} reps",
                color = colors.inkMuted,
                style = WattsType.caption.copy(fontSize = 10.sp, lineHeight = 12.sp),
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
    }
}

@Composable
private fun GlobalCounterSection(global: GlobalUiState) {
    val snapshot = global.snapshot
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "global push-ups",
                color = WorkoutText,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                    letterSpacing = (-0.35).sp,
                ),
            )
            if (snapshot != null) {
                Text(
                    text = "TODAY +${formatCount(snapshot.today)}",
                    color = WorkoutMuted,
                    style = WattsType.caption.copy(fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 0.8.sp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (snapshot == null) {
            Text(
                text = "···",
                color = WorkoutText,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = 56.sp,
                    lineHeight = 52.sp,
                    letterSpacing = (-2.3).sp,
                ),
            )
        } else {
            val totalText = formatCount(snapshot.total)
            val heroSize = when {
                totalText.length <= 4 -> 58.sp
                totalText.length == 5 -> 56.sp
                totalText.length == 6 -> 54.sp
                totalText.length == 7 -> 52.sp
                totalText.length == 8 -> 50.sp
                totalText.length == 9 -> 46.sp
                totalText.length == 10 -> 42.sp
                totalText.length == 11 -> 38.sp
                else -> 32.sp
            }
            RollingNumber(
                value = snapshot.total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = heroSize,
                    lineHeight = heroSize * 0.9f,
                    letterSpacing = (-0.035f * heroSize.value).sp,
                ),
                color = WorkoutText,
                durationMs = 680,
            )
        }
    }
}
