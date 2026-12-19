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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.components.CircleIconButton
import com.wattsup.app.ui.components.GhostTextButton
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.PillStyle
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.components.SignalRings
import com.wattsup.app.ui.components.WattsDialog
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.util.formatLongDateTime
import java.util.Locale

/**
 * Detail view for a saved workout: same hero + stats card as Summary, full date, share action and
 * a delete flow with a confirm dialog that explains already-shared reps stay counted.
 */
@Composable
fun HistoryDetailScreen(
    workout: Workout?,
    isPersonalBest: Boolean,
    onBack: () -> Unit,
    onShare: (Workout) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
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
    var showDeleteDialog by remember { mutableStateOf(false) }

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
        SignalRings(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 148.dp, y = (-128).dp)
                .size(330.dp),
            color = if (colors.isDark) colors.volt else colors.ink,
            baseAlpha = if (colors.isDark) 0.36f else 0.26f,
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
                MicroLabel(text = "WORKOUT")
                CircleIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "delete workout",
                    onClick = { showDeleteDialog = true },
                    containerColor = colors.surface,
                    contentColor = colors.danger,
                    borderColor = colors.hairline,
                    size = 46.dp,
                    iconSize = 22.dp,
                )
            }

            Spacer(Modifier.height(18.dp))
            HeroCount(
                reps = workout.reps,
                isPersonalBest = isPersonalBest,
                showLoggedBadge = false,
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
                onClick = { showDeleteDialog = true },
                color = colors.danger,
                fontSize = 15.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDeleteDialog) {
        WattsDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = "delete this workout?",
        ) {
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
                    onClick = { showDeleteDialog = false },
                    modifier = Modifier.weight(1f),
                    style = PillStyle.Surface,
                    height = 52.dp,
                )
                PillButton(
                    text = "delete",
                    onClick = {
                        showDeleteDialog = false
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
