package com.wattsup.app.ui.screens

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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.ConnectionState
import com.wattsup.app.domain.DashboardData
import com.wattsup.app.domain.DayMark
import com.wattsup.app.domain.GlobalUiState
import com.wattsup.app.ui.components.AnimatedCount
import com.wattsup.app.ui.components.CircleIconButton
import com.wattsup.app.ui.components.GlobeGlyph
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.components.SignalRings
import com.wattsup.app.ui.components.StatCell
import com.wattsup.app.ui.components.WattsCard
import com.wattsup.app.ui.components.WattsWordmark
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.util.formatCompactCount
import com.wattsup.app.util.formatCount
import com.wattsup.app.util.formatRelativeUpdate

/**
 * Home: wordmark + settings, today's hero card with week/month/all-time strip, this-week streak
 * strip, the live/inverted global counter card, and the floating start/history action row.
 */
@Composable
fun HomeScreen(
    dashboard: DashboardData,
    global: GlobalUiState,
    onStartWorkout: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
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
            alpha = if (colors.isDark) 0.11f else 0.22f,
            centerXFraction = 0.86f,
            centerYFraction = 0.02f,
            radiusFraction = 0.72f,
        )
        SignalRings(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 150.dp, y = (-130).dp)
                .size(360.dp),
            color = if (colors.isDark) colors.volt else colors.ink,
            baseAlpha = if (colors.isDark) 0.38f else 0.30f,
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

            TodayCard(dashboard)
            Spacer(Modifier.height(12.dp))
            ThisWeekCard(dashboard)
            Spacer(Modifier.height(12.dp))
            GlobalCounterCard(global)
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    PillButton(
                        text = "start workout",
                        onClick = onStartWorkout,
                        modifier = Modifier.width(226.dp),
                        leadingIcon = Icons.Rounded.PlayArrow,
                        leadingIconInBadge = true,
                    )
                    Spacer(Modifier.width(12.dp))
                    CircleIconButton(
                        icon = Icons.Rounded.History,
                        contentDescription = "your history",
                        onClick = onOpenHistory,
                        size = 58.dp,
                        iconSize = 23.dp,
                        containerColor = colors.surface,
                        borderColor = colors.hairline,
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayCard(dashboard: DashboardData) {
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
    WattsCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedCount(
                value = dashboard.todayReps,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = heroSize,
                    lineHeight = heroSize * 0.86f,
                    letterSpacing = (-0.04f * heroSize.value).sp,
                ),
                color = colors.ink,
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = "${dashboard.todayReps} push-ups today"
                },
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.padding(top = 3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(colors.volt, CircleShape)
                            .border(1.dp, colors.ink.copy(alpha = 0.25f), CircleShape),
                    )
                    Spacer(Modifier.width(6.dp))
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
                }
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
                    value = formatCompactCount(dashboard.weekReps),
                    modifier = Modifier.weight(1f),
                )
                StatCell(
                    label = "this month",
                    value = formatCompactCount(dashboard.monthReps),
                    modifier = Modifier.weight(1f),
                )
                StatCell(
                    label = "all time",
                    value = formatCompactCount(dashboard.allTimeReps),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ThisWeekCard(dashboard: DashboardData) {
    val colors = WattsTheme.colors
    WattsCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "this week",
                    color = colors.ink,
                    style = WattsType.cardTitle,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "${dashboard.streak} day streak"
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Whatshot,
                        contentDescription = null,
                        tint = if (colors.isDark) colors.volt else colors.ink,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = dashboard.streak.toString(),
                        color = colors.ink,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            lineHeight = 22.sp,
                            letterSpacing = (-0.3).sp,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                dashboard.weekDays.forEach { mark ->
                    DayMarkCell(mark = mark, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DayMarkCell(mark: DayMark, modifier: Modifier = Modifier) {
    val colors = WattsTheme.colors
    val description = buildString {
        append(mark.letter)
        append(", ")
        if (mark.isToday) append("today, ")
        append(if (mark.isDone) "${mark.reps} push-ups" else "no push-ups yet")
    }
    Box(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        when {
            mark.isDone -> {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(54.dp)
                        .background(colors.ink, RoundedCornerShape(percent = 50)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(colors.volt, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.inkOnVolt,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = mark.letter,
                            color = colors.onInk,
                            style = TextStyle(
                                fontFamily = InterTight,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                lineHeight = 15.sp,
                            ),
                        )
                    }
                }
            }

            mark.isToday -> {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(54.dp)
                        .border(1.5.dp, colors.hairline, RoundedCornerShape(percent = 50)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(colors.inkFaint, CircleShape),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = mark.letter,
                            color = colors.ink,
                            style = TextStyle(
                                fontFamily = InterTight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                lineHeight = 15.sp,
                            ),
                        )
                    }
                }
            }

            else -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(colors.inkFaint.copy(alpha = 0.18f), CircleShape),
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = mark.letter,
                        color = colors.inkFaint,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            lineHeight = 15.sp,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun GlobalCounterCard(global: GlobalUiState) {
    val colors = WattsTheme.colors
    val onCard = colors.onGlobalCard
    val muted = colors.onGlobalCardMuted
    val snapshot = global.snapshot
    val live = global.connection == ConnectionState.LIVE
    val dotColor = when {
        !live -> muted
        colors.isDark -> colors.onGlobalCard
        else -> colors.volt
    }
    val statusText = when (global.connection) {
        ConnectionState.LIVE -> "LIVE"
        ConnectionState.CONNECTING -> "CONNECTING…"
        ConnectionState.OFFLINE -> "OFFLINE"
    }
    val rightText = when {
        snapshot == null -> "WAITING FOR SERVER"
        global.connection == ConnectionState.OFFLINE -> "LAST SEEN ${formatRelativeUpdate(global.lastUpdatedAt, System.currentTimeMillis())}"
        else -> "TODAY +${formatCount(snapshot.today)}"
    }
    val ringsColor = if (colors.isDark) colors.ink else colors.volt

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(colors.globalCard),
    ) {
        SignalRings(
            modifier = Modifier.matchParentSize(),
            color = ringsColor,
            baseAlpha = if (colors.isDark) 0.60f else 1f,
            strokeWidth = 1.6.dp,
            ringCount = 6,
            centerXFraction = 0.90f,
            centerYFraction = 0.22f,
        )
        Column(modifier = Modifier.padding(24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "global push-ups",
                    color = onCard,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 25.sp,
                        letterSpacing = (-0.55).sp,
                    ),
                    modifier = Modifier.padding(top = 8.dp),
                )
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .border(1.4.dp, onCard.copy(alpha = 0.32f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    GlobeGlyph(
                        modifier = Modifier.size(25.dp),
                        tint = onCard,
                        strokeWidth = 1.7.dp,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            if (snapshot == null) {
                Text(
                    text = "···",
                    color = onCard,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Black,
                        fontSize = 62.sp,
                        lineHeight = 56.sp,
                        letterSpacing = (-2.5).sp,
                    ),
                )
            } else {
                val totalText = formatCount(snapshot.total)
                val heroSize = when {
                    totalText.length <= 4 -> 62.sp
                    totalText.length == 5 -> 60.sp
                    totalText.length == 6 -> 58.sp
                    totalText.length == 7 -> 56.sp
                    totalText.length == 8 -> 54.sp
                    totalText.length == 9 -> 52.sp
                    totalText.length == 10 -> 48.sp
                    totalText.length == 11 -> 44.sp
                    else -> 38.sp
                }
                AnimatedCount(
                    value = snapshot.total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Black,
                        fontSize = heroSize,
                        lineHeight = heroSize * 0.88f,
                        letterSpacing = (-0.04f * heroSize.value).sp,
                    ),
                    color = onCard,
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
                        modifier = Modifier.size(17.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(17.dp)
                                .background(dotColor.copy(alpha = 0.20f), CircleShape),
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(dotColor, CircleShape),
                        )
                    }
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = statusText,
                        color = onCard,
                        style = WattsType.label.copy(
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            letterSpacing = 1.1.sp,
                        ),
                    )
                }
                Text(
                    text = rightText,
                    color = muted,
                    style = WattsType.caption.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        letterSpacing = 0.8.sp,
                    ),
                )
            }
        }
    }
}
