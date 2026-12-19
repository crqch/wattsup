package com.wattsup.app.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.Workout
import com.wattsup.app.domain.WorkoutSummary
import com.wattsup.app.ui.components.CircleIconButton
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.PillStyle
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.components.SignalRings
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.util.formatCompactDateTime
import java.util.Locale

/**
 * Post-workout celebration: total reps as hero, personal-best tag when applicable, shared stats
 * card with set chips, and share/done actions. Saving and (opt-in) queueing happen in the
 * ViewModel before this screen opens, so leaving here never loses a workout.
 */
@Composable
fun SummaryScreen(
    summary: WorkoutSummary,
    onShare: (Workout) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WattsTheme.colors
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val workout = summary.workout

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        RadialGlow(
            modifier = Modifier.matchParentSize(),
            color = colors.volt,
            alpha = if (colors.isDark) 0.20f else 0.34f,
            centerXFraction = 0.92f,
            centerYFraction = 0.02f,
            radiusFraction = 0.85f,
        )
        SignalRings(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 132.dp, y = (-104).dp)
                .size(340.dp),
            color = if (colors.isDark) colors.volt else colors.ink,
            baseAlpha = if (colors.isDark) 0.45f else 0.34f,
            strokeWidth = 1.7.dp,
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
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(top = 6.dp, end = 12.dp)) {
                    MicroLabel(text = "WORKOUT COMPLETE")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = formatCompactDateTime(
                            epochMs = workout.completedAt,
                            locale = Locale.getDefault(),
                            is24Hour = is24Hour,
                        ),
                        color = colors.inkMuted,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            letterSpacing = 0.2.sp,
                        ),
                    )
                }
                CircleIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "back home",
                    onClick = onDone,
                    size = 46.dp,
                    iconSize = 22.dp,
                )
            }

            Spacer(Modifier.height(12.dp))
            HeroCount(
                reps = workout.reps,
                isPersonalBest = summary.isPersonalBest,
                showLoggedBadge = true,
            )
            Spacer(Modifier.height(20.dp))
            WorkoutStatsCard(workout = workout)
            Spacer(Modifier.height(20.dp))
            PillButton(
                text = "share result",
                onClick = { onShare(workout) },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = Icons.Rounded.Share,
            )
            Spacer(Modifier.height(6.dp))
            PillButton(
                text = "done",
                onClick = onDone,
                modifier = Modifier.fillMaxWidth(),
                style = PillStyle.Ghost,
                height = 48.dp,
            )
            Spacer(Modifier.height(14.dp))
        }
    }
}
