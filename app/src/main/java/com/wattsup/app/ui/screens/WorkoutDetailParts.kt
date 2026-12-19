package com.wattsup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.RollingNumber
import com.wattsup.app.ui.components.WattsCard
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.util.formatAvgRep
import com.wattsup.app.util.formatDuration

/** Small monospaced pill used for "personal best" and "set logged" badges. */
@Composable
fun TagPill(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(container)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            color = content,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                letterSpacing = 1.0.sp,
            ),
            maxLines = 1,
        )
    }
}

/**
 * Shared hero block for Summary and History detail: oversized animated total, "push-ups" label
 * and an optional personal-best / set-logged tag.
 */
@Composable
fun HeroCount(
    reps: Int,
    isPersonalBest: Boolean,
    modifier: Modifier = Modifier,
    showLoggedBadge: Boolean = true,
) {
    val colors = WattsTheme.colors
    val length = reps.toString().length
    val heroSize = when {
        length <= 2 -> 124.sp
        length == 3 -> 108.sp
        length == 4 -> 86.sp
        length == 5 -> 70.sp
        else -> 58.sp
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
    ) {
        RollingNumber(
            value = reps,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Black,
                fontSize = heroSize,
                lineHeight = heroSize * 0.82f,
                letterSpacing = (-0.05f * heroSize.value).sp,
            ),
            color = colors.ink,
            modifier = Modifier.weight(1f, fill = false),
            durationMs = 680,
            formatter = { it.toString() },
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.padding(bottom = if (isPersonalBest || showLoggedBadge) 8.dp else 28.dp)) {
            Text(
                text = "push-ups",
                color = colors.ink,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp,
                    lineHeight = 26.sp,
                    letterSpacing = (-0.55).sp,
                ),
                maxLines = 1,
            )
            if (isPersonalBest || showLoggedBadge) {
                Spacer(Modifier.height(9.dp))
                if (isPersonalBest) {
                    TagPill(
                        text = "PERSONAL BEST",
                        container = colors.volt,
                        content = colors.inkOnVolt,
                        leadingIcon = Icons.Rounded.Bolt,
                    )
                } else {
                    TagPill(
                        text = "SET LOGGED",
                        container = colors.surfaceAlt,
                        content = colors.ink,
                    )
                }
            }
        }
    }
}

/**
 * Shared 2×2 stats card + set breakdown used on Summary and History detail:
 * active time, seconds per rep, set count, best set, and one chip per set (best set is volt).
 */
@Composable
fun WorkoutStatsCard(
    workout: Workout,
    modifier: Modifier = Modifier,
) {
    val colors = WattsTheme.colors
    val durationSeconds = (workout.durationMs.coerceAtLeast(0L) / 1000L).toInt()
    val avgRepMs = workout.avgRepMs.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
    WattsCard(modifier = modifier.fillMaxWidth(), radius = 30.dp) {
        Row(modifier = Modifier.fillMaxWidth()) {
            StatBlock(
                label = "ACTIVE TIME",
                value = durationSeconds,
                formatter = { formatDuration(it * 1000L) },
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 16.dp),
            )
            StatBlock(
                label = "AVG / REP",
                value = avgRepMs,
                formatter = { formatAvgRep(it.toLong()) },
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 20.dp, top = 18.dp, bottom = 16.dp),
            )
        }
        HorizontalDivider(color = colors.hairline, modifier = Modifier.padding(horizontal = 20.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            StatBlock(
                label = "SETS",
                value = workout.sets.size,
                formatter = { it.toString() },
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 16.dp),
            )
            StatBlock(
                label = "BEST SET",
                value = workout.bestSet,
                formatter = { it.toString() },
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
            )
        }
        HorizontalDivider(color = colors.hairline, modifier = Modifier.padding(horizontal = 20.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 0.dp, top = 16.dp, bottom = 20.dp),
        ) {
            MicroLabel(text = "SETS", color = colors.inkMuted)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(end = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val best = workout.bestSet
                var bestMarked = false
                workout.sets.forEach { setReps ->
                    val isBestChip = !bestMarked && setReps == best
                    if (isBestChip) bestMarked = true
                    SetChip(reps = setReps, highlight = isBestChip)
                }
            }
        }
    }
}

@Composable
private fun StatBlock(
    label: String,
    value: Int,
    formatter: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val colors = WattsTheme.colors
    Column(modifier = modifier) {
        Text(
            text = label,
            color = colors.inkMuted,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                letterSpacing = 1.1.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(7.dp))
        RollingNumber(
            value = value,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                lineHeight = 28.sp,
                letterSpacing = (-0.8).sp,
            ),
            color = colors.ink,
            durationMs = 560,
            formatter = formatter,
        )
    }
}

@Composable
private fun SetChip(reps: Int, highlight: Boolean) {
    val colors = WattsTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 42.dp)
            .height(38.dp)
            .clip(shape)
            .background(if (highlight) colors.volt else colors.surfaceAlt, shape)
            .then(if (highlight) Modifier.border(1.dp, colors.ink.copy(alpha = 0.12f), shape) else Modifier)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        RollingNumber(
            value = reps,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                lineHeight = 20.sp,
                letterSpacing = (-0.3).sp,
            ),
            color = if (highlight) colors.inkOnVolt else colors.ink,
            durationMs = 420,
            formatter = { it.toString() },
        )
    }
}
