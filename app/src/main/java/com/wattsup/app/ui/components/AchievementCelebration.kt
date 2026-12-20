package com.wattsup.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.AchievementCelebration
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.WorkoutDock
import com.wattsup.app.ui.theme.WorkoutMuted
import com.wattsup.app.ui.theme.WorkoutText
import com.wattsup.app.ui.theme.WorkoutVolt
import com.wattsup.app.util.formatCount
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.launch

private val CelebrationInk = Color(0xFF050605)

/**
 * Full-screen celebration card shown once for every newly unlocked achievement. A quiet ink
 * field blooms around a medallion that lands with a soft spring; one hairline ripple carries the
 * landing outward, the milestone number rolls in the app's odometer style and the copy staggers
 * up before settling. The finite sequence holds its final frame — nothing auto-dismisses. The user
 * must tap accept to move on to the next queued achievement (or close the overlay after the last).
 */
@Composable
fun AchievementCelebrationOverlay(
    celebration: AchievementCelebration,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hasNext: Boolean = false,
) {
    val unlock = celebration.unlock
    val major = unlock.major
    val animationKey = celebration.animationKey
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
    val durationMs = if (major) 1_900 else 1_450
    val progress = remember(animationKey) { Animatable(0f) }
    val content = remember(animationKey) { Animatable(0f) }
    val badgePop = remember(animationKey) { Animatable(0.72f) }
    val tilt = remember(animationKey) { Animatable(if (major) -5f else -3f) }
    val punch = remember(animationKey) { Animatable(0.92f) }

    LaunchedEffect(animationKey) {
        progress.snapTo(0f)
        content.snapTo(0f)
        badgePop.snapTo(0.72f)
        tilt.snapTo(if (major) -5f else -3f)
        punch.snapTo(0.92f)
        if (reduceMotion) {
            progress.snapTo(1f)
            content.snapTo(1f)
            badgePop.snapTo(1f)
            tilt.snapTo(0f)
            punch.snapTo(1f)
            return@LaunchedEffect
        }
        launch {
            content.animateTo(1f, tween(durationMillis = 460, easing = FastOutSlowInEasing))
        }
        launch {
            badgePop.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 220f))
        }
        launch {
            tilt.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = 160f))
        }
        launch {
            punch.animateTo(1f, spring(dampingRatio = 0.60f, stiffness = 240f))
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
        )
    }

    val t = progress.value
    val c = content.value
    val kickerReveal = reveal(c, 0f, 0.26f)
    val numberReveal = reveal(c, 0.06f, 0.46f)
    val labelReveal = reveal(c, 0.18f, 0.62f)
    val descriptionReveal = reveal(c, 0.32f, 0.78f)
    val buttonReveal = reveal(c, 0.46f, 0.94f)
    val landing = bell(t, 0.08f, 0.46f)
    val badgeSize = if (major) 164.dp else 138.dp
    val emojiSize = if (major) 82.sp else 62.sp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CelebrationInk),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.36f)
            val bloom = 0.88f + 0.12f * easeOutCubic(reveal(t, 0f, 0.34f)) + 0.07f * landing
            val glowRadius = size.width * 1.05f * bloom
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF080A07), CelebrationInk, Color(0xFF030403)),
                ),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        WorkoutVolt.copy(
                            alpha = ((if (major) 0.14f else 0.10f) * (0.82f + 0.18f * landing))
                                .coerceIn(0f, 1f),
                        ),
                        WorkoutVolt.copy(alpha = 0.035f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = glowRadius,
                ),
                radius = glowRadius,
                center = center,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        WorkoutText.copy(alpha = 0.045f * reveal(t, 0f, 0.3f)),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = size.width * 0.42f,
                ),
                radius = size.width * 0.42f,
                center = center,
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = maxOf(size.width, size.height) * 0.72f,
                ),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KickerRule(reveal = kickerReveal)
                Box(
                    modifier = Modifier.graphicsLayer {
                        alpha = kickerReveal
                        translationY = (1f - kickerReveal) * 8.dp.toPx()
                    },
                ) {
                    MicroLabel(
                        text = if (major) "rare achievement" else "achievement unlocked",
                        color = WorkoutVolt,
                    )
                }
                KickerRule(reveal = kickerReveal)
            }
            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier.size(badgeSize + 80.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(badgeSize + 42.dp)
                        .graphicsLayer {
                            val glowScale = 0.86f + 0.14f * easeOutCubic(c) + 0.08f * landing
                            scaleX = glowScale
                            scaleY = glowScale
                            alpha = (reveal(c, 0f, 0.42f) * (0.76f + 0.24f * landing)).coerceIn(0f, 1f)
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    WorkoutVolt.copy(alpha = if (major) 0.20f else 0.14f),
                                    WorkoutVolt.copy(alpha = 0.055f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = size.minDimension / 2f - 1.dp.toPx()
                    val badgeRadius = (badgeSize - 18.dp).toPx() / 2f
                    val ringColor = WorkoutText
                    drawCircle(
                        color = ringColor.copy(alpha = 0.10f * reveal(c, 0f, 0.35f)),
                        radius = outerRadius,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    drawCircle(
                        color = ringColor.copy(alpha = 0.17f * reveal(c, 0f, 0.35f)),
                        radius = badgeRadius + 15.dp.toPx(),
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    // One quiet hairline ripple carries the landing outward (two for rare unlocks).
                    val waveCount = if (major) 2 else 1
                    repeat(waveCount) { index ->
                        val start = 0.06f + index * 0.10f
                        val span = if (major) 0.56f else 0.46f
                        if (t > start && t < start + span) {
                            val w = ((t - start) / span).coerceIn(0f, 1f)
                            val expand = 1f - (1f - w).pow(2.6f)
                            val radius = badgeRadius + 6.dp.toPx() +
                                expand * (outerRadius - badgeRadius - 6.dp.toPx())
                            val alpha = (1f - w) * if (index == 0) 0.34f else 0.18f
                            drawCircle(
                                color = WorkoutVolt.copy(alpha = alpha.coerceIn(0f, 1f)),
                                radius = radius,
                                center = center,
                                style = Stroke(
                                    width = (1.8f * (1f - w) + 0.7f).dp.toPx(),
                                ),
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(badgeSize - 18.dp)
                        .graphicsLayer {
                            scaleX = badgePop.value
                            scaleY = badgePop.value
                            rotationZ = tilt.value
                            alpha = reveal(c, 0f, 0.24f)
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    WorkoutVolt.copy(alpha = if (major) 0.20f else 0.14f),
                                    WorkoutDock,
                                ),
                            ),
                        )
                        .border(
                            width = if (major) 2.2.dp else 1.6.dp,
                            color = WorkoutVolt.copy(alpha = if (major) 0.86f else 0.66f),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = unlock.emoji,
                        style = TextStyle(
                            fontSize = emojiSize,
                            lineHeight = emojiSize * 1.08f,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            unlock.threshold?.let { threshold ->
                Box(
                    modifier = Modifier.graphicsLayer {
                        alpha = numberReveal
                        translationY = (1f - numberReveal) * 14.dp.toPx()
                        scaleX = punch.value
                        scaleY = punch.value
                    },
                ) {
                    RollingNumber(
                        value = threshold,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = FontWeight.Black,
                            fontSize = if (major) 62.sp else 40.sp,
                            lineHeight = if (major) 64.sp else 42.sp,
                            letterSpacing = (-2.1f).sp,
                        ),
                        color = WorkoutVolt,
                        durationMs = if (major) 920 else 620,
                        formatter = { formatCount(it) },
                        contentDescription = "${formatCount(threshold)} ${unlock.unit.orEmpty()}",
                    )
                }
                Spacer(Modifier.height(5.dp))
            }
            Box(
                modifier = Modifier.graphicsLayer {
                    alpha = labelReveal
                    translationY = (1f - labelReveal) * 14.dp.toPx()
                    val labelScale = if (unlock.threshold == null) {
                        0.86f + 0.14f * punch.value
                    } else {
                        0.95f + 0.05f * labelReveal
                    }
                    scaleX = labelScale
                    scaleY = labelScale
                },
            ) {
                Text(
                    text = unlock.label,
                    color = WorkoutText,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Black,
                        fontSize = if (major) 38.sp else 31.sp,
                        lineHeight = if (major) 41.sp else 34.sp,
                        letterSpacing = (-1.15).sp,
                    ),
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier.graphicsLayer {
                    alpha = descriptionReveal
                    translationY = (1f - descriptionReveal) * 12.dp.toPx()
                },
            ) {
                Text(
                    text = unlock.description,
                    color = WorkoutMuted,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                    ),
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(28.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = buttonReveal
                        translationY = (1f - buttonReveal) * 16.dp.toPx()
                        val buttonScale = 0.94f + 0.06f * buttonReveal
                        scaleX = buttonScale
                        scaleY = buttonScale
                    },
            ) {
                PillButton(
                    text = if (hasNext) "accept & next" else "accept",
                    onClick = onDismiss,
                    style = PillStyle.Volt,
                    height = 54.dp,
                    leadingIcon = Icons.Rounded.Check,
                    leadingIconInBadge = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun KickerRule(reveal: Float) {
    Box(
        modifier = Modifier
            .width(24.dp)
            .height(1.dp)
            .graphicsLayer {
                scaleX = reveal
                alpha = reveal * 0.55f
            }
            .background(WorkoutVolt),
    )
}

private fun reveal(t: Float, start: Float, end: Float): Float =
    ((t - start) / (end - start)).coerceIn(0f, 1f)

private fun bell(t: Float, start: Float, end: Float): Float {
    if (t <= start || t >= end) return 0f
    val x = (t - start) / (end - start)
    return sin(x * Math.PI.toFloat()).coerceIn(0f, 1f)
}

private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3f)
