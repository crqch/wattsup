package com.wattsup.app.ui.screens

import android.text.format.DateFormat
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.SessionAchievement
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.components.CircleIconButton
import com.wattsup.app.ui.components.GhostTextButton
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.PillStyle
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.components.WattsBottomSheet
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.util.formatLongDateTime
import java.util.Locale

/**
 * Detail view for a saved workout: same hero + stats card as Summary, full date, share action and
 * a delete flow with a confirm drawer that explains already-shared reps stay counted.
 */
@Composable
fun HistoryDetailScreen(
    workout: Workout?,
    isPersonalBest: Boolean,
    onBack: () -> Unit,
    onShare: (Workout) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    achievements: List<SessionAchievement> = emptyList(),
) {
    val colors = WattsTheme.colors
    if (workout == null) {
        // Row was deleted (or the stack is mid-exit): show blank paper. Navigation is handled by
        // deleteWorkout in the ViewModel, never as a side effect of an exiting animated screen.
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.paper),
        )
        return
    }

    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    var showDeleteDrawer by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        RadialGlow(
            modifier = Modifier.matchParentSize(),
            color = colors.volt,
            alpha = if (colors.isDark) 0.15f else 0.26f,
            centerXFraction = 0.92f,
            centerYFraction = 0.0f,
            radiusFraction = 0.8f,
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
            ) {
                CircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "back",
                    onClick = onBack,
                    size = 46.dp,
                    iconSize = 22.dp,
                )
            }

            Spacer(Modifier.height(18.dp))
            HeroCount(
                reps = workout.reps,
                isPersonalBest = isPersonalBest,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = formatLongDateTime(
                    epochMs = workout.completedAt,
                    locale = Locale.getDefault(),
                    is24Hour = is24Hour,
                ),
                color = colors.inkMuted,
                style = WattsType.body.copy(
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(Modifier.height(20.dp))
            WorkoutStatsCard(workout = workout)
            if (achievements.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                MicroLabel(text = "ACHIEVEMENTS EARNED")
                Spacer(Modifier.height(9.dp))
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    achievements.forEach { achievement ->
                        SessionAchievementRow(achievement)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            PillButton(
                text = "share result",
                onClick = { onShare(workout) },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = Icons.Rounded.Share,
            )
            Spacer(Modifier.height(8.dp))
            GhostTextButton(
                text = "delete workout",
                onClick = { showDeleteDrawer = true },
                color = colors.danger,
                fontSize = 15.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDeleteDrawer) {
        WattsBottomSheet(

            onDismissRequest = { showDeleteDrawer = false },
        ) {
            Text(
                text = "delete this workout?",
                color = colors.ink,
                style = WattsType.dialogTitle,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "it disappears from your history, but reps already shared to the global count stay counted.",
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
                    onClick = { showDeleteDrawer = false },
                    modifier = Modifier.weight(1f),
                    style = PillStyle.Surface,
                    height = 52.dp,
                )
                PillButton(
                    text = "delete",
                    onClick = {
                        showDeleteDrawer = false
                        onDelete()
                    },
                    modifier = Modifier.weight(1f),
                    style = PillStyle.Danger,
                    height = 52.dp,
                )
            }
        }
    }
}

@Composable
private fun SessionAchievementRow(achievement: SessionAchievement) {
    val colors = WattsTheme.colors
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surface,
        contentColor = colors.ink,
        border = if (achievement.major) {
            BorderStroke(1.2.dp, colors.volt.copy(alpha = 0.80f))
        } else {
            BorderStroke(1.dp, colors.volt.copy(alpha = 0.34f))
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (achievement.major) {
                            colors.volt.copy(alpha = if (colors.isDark) 0.24f else 0.42f)
                        } else {
                            colors.volt.copy(alpha = if (colors.isDark) 0.14f else 0.30f)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = achievement.emoji,
                    style = TextStyle(fontSize = 22.sp, lineHeight = 25.sp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = achievement.label,
                    color = colors.ink,
                    style = WattsType.settingTitle.copy(
                        fontSize = 16.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = achievement.description,
                    color = colors.inkMuted,
                    style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(colors.volt, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "unlocked",
                    tint = colors.inkOnVolt,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
