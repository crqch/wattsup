package com.wattsup.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.AchievementCelebration
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.WorkoutBg
import com.wattsup.app.ui.theme.WorkoutDock
import com.wattsup.app.ui.theme.WorkoutMuted
import com.wattsup.app.ui.theme.WorkoutText
import com.wattsup.app.ui.theme.WorkoutVolt
import com.wattsup.app.util.formatCount
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * Full-screen finite celebration overlay shown when a new achievement unlocks. Major milestones
 * (for example 10,000 lifetime reps or a 500-day streak) get a longer burst, rays and a rolling
 * milestone number; ordinary unlocks use the shorter compact burst.
 */
@Composable
fun AchievementCelebrationOverlay(
    celebration: AchievementCelebration,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = celebration.primary
    val major = primary.major
    val animationKey = celebration.animationKey
    val burst = remember(animationKey) { Animatable(0f) }
    val pop = remember(animationKey) { Animatable(0.55f) }
    LaunchedEffect(animationKey) {
        burst.snapTo(0f)
        pop.snapTo(0.55f)
        launch {
            pop.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 260f),
            )
        }
        burst.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (major) 2_600 else 1_400,
                easing = FastOutSlowInEasing,
            ),
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xF0080907)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = burst.value.coerceIn(0f, 1f)
            val center = Offset(size.width / 2f, size.height * 0.36f)
            val baseRadius = size.minDimension * if (major) 0.22f else 0.16f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        WorkoutVolt.copy(alpha = (if (major) 0.34f else 0.22f) * (1f - t * 0.55f)),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = baseRadius * (1.2f + t * (if (major) 1.7f else 1.1f)),
                ),
                radius = baseRadius * (1.2f + t * (if (major) 1.7f else 1.1f)),
                center = center,
            )
            repeat(if (major) 3 else 2) { index ->
                val ring = (t * 1.25f - index * 0.17f).coerceIn(0f, 1f)
                if (ring > 0f) {
                    drawCircle(
                        color = WorkoutVolt.copy(alpha = (1f - ring) * 0.32f),
                        radius = baseRadius * (0.55f + ring * (if (major) 1.6f else 1.2f)),
                        center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
            if (major) {
                val rayCount = 18
                repeat(rayCount) { index ->
                    val angle = (index.toFloat() / rayCount) * 6.2831853f + 0.18f
                    val inner = baseRadius * 1.08f
                    val outer = inner * (1.18f + 0.46f * t + (index % 3) * 0.05f)
                    drawLine(
                        color = WorkoutVolt.copy(alpha = (1f - t) * 0.42f),
                        start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
                        end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
            }
            val particleCount = if (major) 34 else 15
            val seedBase = animationKey.hashCode()
            repeat(particleCount) { index ->
                val seed = ((seedBase + index * 7_919) and 0x7fffffff).toFloat() / 0x7fffffff.toFloat()
                val angle = (index.toFloat() / particleCount) * 6.2831853f + seed * 0.65f
                val distance = baseRadius * (1.1f + t * (1.1f + seed * (if (major) 1.65f else 1.05f)))
                val position = Offset(
                    x = center.x + cos(angle) * distance,
                    y = center.y + sin(angle) * distance - t * t * (if (major) 44f else 22f),
                )
                val radius = (if (major) 4.6f else 3.2f).dp.toPx() * (0.55f + seed * 0.85f) * (1f - t * 0.45f)
                val particleColor = if (index % 3 == 0) WorkoutText else WorkoutVolt
                drawCircle(
                    color = particleColor.copy(alpha = (1f - t) * 0.86f),
                    radius = radius.coerceAtLeast(0.8f),
                    center = position,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            MicroLabel(
                text = if (major) "rare achievement" else "achievement unlocked",
                color = WorkoutVolt,
            )
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .size(if (major) 164.dp else 132.dp)
                    .graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    }
                    .clip(CircleShape)
                    .background(WorkoutDock, CircleShape)
                    .border(
                        width = if (major) 2.5.dp else 2.dp,
                        color = WorkoutVolt.copy(alpha = if (major) 0.95f else 0.72f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = primary.emoji,
                    style = TextStyle(
                        fontSize = if (major) 88.sp else 64.sp,
                        lineHeight = if (major) 94.sp else 68.sp,
                    ),
                )
            }
            Spacer(Modifier.height(20.dp))
            primary.threshold?.let { threshold ->
                RollingNumber(
                    value = threshold,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Black,
                        fontSize = if (major) 62.sp else 38.sp,
                        lineHeight = if (major) 64.sp else 40.sp,
                        letterSpacing = (-2f).sp,
                    ),
                    color = WorkoutVolt,
                    durationMs = if (major) 1_500 else 760,
                    formatter = { formatCount(it) },
                    contentDescription = "${formatCount(threshold)} ${primary.unit.orEmpty()}",
                )
                Spacer(Modifier.height(6.dp))
            }
            Text(
                text = primary.label,
                color = WorkoutText,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = if (major) 36.sp else 30.sp,
                    lineHeight = if (major) 39.sp else 33.sp,
                    letterSpacing = (-1.1).sp,
                ),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = primary.description,
                color = WorkoutMuted,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                ),
                textAlign = TextAlign.Center,
            )
            if (celebration.additional.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                        .background(WorkoutDock)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MicroLabel(text = "ALSO UNLOCKED", color = WorkoutMuted)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = celebration.additional.joinToString("   ·   ") { "${it.emoji} ${it.label}" },
                        color = WorkoutText,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                        ),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
            PillButton(
                text = "keep going",
                onClick = onDismiss,
                style = PillStyle.Volt,
                height = 54.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
