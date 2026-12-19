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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.CalendarDay
import com.wattsup.app.domain.DashboardCalculator
import com.wattsup.app.domain.DashboardData
import com.wattsup.app.domain.DayBar
import com.wattsup.app.domain.MonthCalendar
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.components.CircleIconButton
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.components.RollingNumber
import com.wattsup.app.ui.components.SegmentedControl
import com.wattsup.app.ui.components.SignalRings
import com.wattsup.app.ui.components.WattsCard
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.util.formatCompactCount
import com.wattsup.app.util.formatDuration
import com.wattsup.app.util.formatShortDuration
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * History: list and month-calendar views. The list shows the 7-day bar card and day-grouped
 * workout rows; the calendar shows active-day streaks for past months, limited to the tracking
 * window from the date tracking began (the start date is ringed). Both modes use the selected
 * week start (Sunday or Monday). Tapping a row opens [HistoryDetailScreen].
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
    val todayMonth = YearMonth.from(today)
    val trackingMonth = YearMonth.from(effectiveSince)
    val maxOffset = ChronoUnit.MONTHS.between(trackingMonth, todayMonth).toInt().coerceAtLeast(0)

    var showCalendar by rememberSaveable { mutableStateOf(false) }
    var monthOffset by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(effectiveSince, today) {
        if (monthOffset > maxOffset) monthOffset = maxOffset
        if (monthOffset < 0) monthOffset = 0
    }
    val safeOffset = monthOffset.coerceIn(0, maxOffset)
    val shownMonth = todayMonth.minusMonths(safeOffset.toLong())
    val calendar = remember(dashboard.workouts, today, shownMonth, effectiveSince, weekStart) {
        DashboardCalculator.computeMonthCalendar(
            workouts = dashboard.workouts,
            today = today,
            month = shownMonth,
            trackingSince = effectiveSince,
            weekStart = weekStart,
            locale = Locale.getDefault(),
        )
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
            Spacer(Modifier.height(16.dp))
            SegmentedControl(
                options = listOf("list", "calendar"),
                selectedIndex = if (showCalendar) 1 else 0,
                onSelect = { showCalendar = it == 1 },
            )
            Spacer(Modifier.height(16.dp))

            if (showCalendar) {
                MonthCalendarCard(
                    calendar = calendar,
                    canGoOlder = safeOffset < maxOffset,
                    canGoNewer = safeOffset > 0,
                    onOlder = { monthOffset = (safeOffset + 1).coerceAtMost(maxOffset) },
                    onNewer = { monthOffset = (safeOffset - 1).coerceAtLeast(0) },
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
}

@Composable
private fun MonthCalendarCard(
    calendar: MonthCalendar,
    canGoOlder: Boolean,
    canGoNewer: Boolean,
    onOlder: () -> Unit,
    onNewer: () -> Unit,
) {
    val colors = WattsTheme.colors
    val monthTitle = remember(calendar.month) {
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
            .format(calendar.month.atDay(1))
            .lowercase(Locale.getDefault())
    }
    val startedLabel = remember(calendar.trackingSince) {
        "started " + DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
            .format(calendar.trackingSince)
            .lowercase(Locale.getDefault())
    }
    WattsCard(modifier = Modifier.fillMaxWidth(), radius = 30.dp) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                CircleIconButton(
                    icon = Icons.Rounded.ChevronLeft,
                    contentDescription = "previous month",
                    onClick = onOlder,
                    enabled = canGoOlder,
                    containerColor = colors.surfaceAlt,
                    contentColor = colors.ink,
                    borderColor = null,
                    size = 40.dp,
                    iconSize = 20.dp,
                )
                Text(
                    text = monthTitle,
                    color = colors.ink,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        lineHeight = 24.sp,
                        letterSpacing = (-0.5).sp,
                    ),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
                CircleIconButton(
                    icon = Icons.Rounded.ChevronRight,
                    contentDescription = "next month",
                    onClick = onNewer,
                    enabled = canGoNewer,
                    containerColor = colors.surfaceAlt,
                    contentColor = colors.ink,
                    borderColor = null,
                    size = 40.dp,
                    iconSize = 20.dp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                calendar.weekdayLetters.forEach { letter ->
                    Text(
                        text = letter,
                        color = colors.inkMuted,
                        style = TextStyle(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            letterSpacing = 0.6.sp,
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            calendar.weeks.forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.days.forEach { cell ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (cell != null) CalendarDayCell(cell)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.hairline),
            )
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                CalendarStat(
                    label = "reps",
                    value = calendar.totalReps,
                    modifier = Modifier.weight(1f),
                    formatter = { formatCompactCount(it) },
                )
                CalendarStat(
                    label = "active days",
                    value = calendar.activeDays,
                    modifier = Modifier.weight(1f),
                )
                CalendarStat(
                    label = "best streak",
                    value = calendar.bestStreak,
                    modifier = Modifier.weight(1f),
                    formatter = { "$it" },
                    valueSuffix = if (calendar.bestStreak == 1) " day" else " days",
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .border(1.5.dp, colors.ink, CircleShape),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = startedLabel,
                        color = colors.inkMuted,
                        style = WattsType.settingSubtitle.copy(fontSize = 12.sp, lineHeight = 15.sp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(colors.volt, CircleShape)
                            .border(1.5.dp, colors.ink, CircleShape),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "today",
                        color = colors.inkMuted,
                        style = WattsType.settingSubtitle.copy(fontSize = 12.sp, lineHeight = 15.sp),
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .background(colors.ink, CircleShape),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "a filled day has at least one rep",
                    color = colors.inkMuted,
                    style = WattsType.settingSubtitle.copy(fontSize = 12.sp, lineHeight = 15.sp),
                )
            }
        }
    }
}

@Composable
private fun CalendarStat(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    formatter: (Int) -> String = { "$it" },
    valueSuffix: String = "",
) {
    val colors = WattsTheme.colors
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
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
            if (valueSuffix.isNotEmpty()) {
                Text(
                    text = valueSuffix,
                    color = colors.ink,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        lineHeight = 22.sp,
                        letterSpacing = (-0.1).sp,
                    ),
                    modifier = Modifier.padding(bottom = 1.dp),
                )
            }
        }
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
private fun CalendarDayCell(cell: CalendarDay) {
    val colors = WattsTheme.colors
    if (cell.isBeforeTracking) {
        // Before the tracking start date, numbers stay visible only as a faint grid hint. They are
        // never active, ringed, counted in totals or clickable, and earlier months are unreachable.
        Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
            Text(
                text = cell.dayOfMonth.toString(),
                color = colors.inkFaint.copy(alpha = 0.42f),
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.5.sp,
                    lineHeight = 14.sp,
                ),
            )
        }
        return
    }
    Box(
        modifier = Modifier.size(42.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (cell.isStartDate) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .border(2.dp, colors.ink, CircleShape),
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(if (cell.isActive) colors.ink else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = cell.dayOfMonth.toString(),
                color = when {
                    cell.isActive -> colors.onInk
                    cell.isFuture -> colors.inkFaint
                    cell.isStartDate || cell.isToday -> colors.ink
                    else -> colors.inkMuted
                },
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = if (cell.isActive || cell.isToday) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    lineHeight = 15.sp,
                    letterSpacing = (-0.1).sp,
                ),
            )
            if (cell.isToday) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 3.dp)
                        .size(9.dp)
                        .background(colors.volt, CircleShape)
                        .border(1.5.dp, colors.ink, CircleShape),
                )
            }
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
