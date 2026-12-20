package com.wattsup.app.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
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
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * Refined AGSL celebration field (Android 13+): a restrained volt bloom, thin shockwave rings,
 * soft rotating rays and sparse twinkling dust over deep ink. It plays once on entrance and holds
 * its settled frame until the user accepts the achievement.
 */
private const val CELEBRATION_SHADER = """
uniform float2 uSize;
uniform float uTime;
uniform float uIntensity;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + float2(45.32));
    return fract(p.x * p.y);
}

half4 main(float2 fragCoord) {
    float2 safeSize = max(uSize, float2(1.0, 1.0));
    float2 uv = fragCoord / safeSize;
    float aspect = safeSize.x / safeSize.y;
    float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.38);
    float r = length(p);
    float a = atan(p.y, p.x);
    float t = clamp(uTime, 0.0, 1.0);
    float intro = smoothstep(0.0, 0.34, t);

    float3 volt = float3(0.808, 0.984, 0.251);
    float3 paper = float3(0.957, 0.953, 0.933);
    float3 ink = float3(0.016, 0.020, 0.016);
    float3 col = ink;

    float glow = exp(-r * r * 18.0) * mix(0.10, 0.17, uIntensity) * intro;
    col += volt * glow;
    float haze = exp(-r * r * 4.5) * mix(0.012, 0.026, uIntensity) * intro;
    col += paper * haze;

    float w1 = smoothstep(0.02, 0.60, t);
    float ring1 = smoothstep(0.006, 0.0, abs(r - (0.18 + w1 * 0.62))) * (1.0 - w1);
    col += volt * ring1 * (0.55 + 0.25 * uIntensity);

    float w2 = smoothstep(0.12, 0.76, t);
    float ring2 = smoothstep(0.004, 0.0, abs(r - (0.14 + w2 * 0.48))) * (1.0 - w2);
    col += paper * ring2 * 0.16;

    float rayCount = mix(14.0, 20.0, uIntensity);
    float ray = 0.5 + 0.5 * sin(a * rayCount + t * 1.6 + sin(a * 3.0 + t) * 1.4);
    ray = pow(ray, 8.0);
    float rayMask = smoothstep(0.20, 0.30, r) * (1.0 - smoothstep(0.46, 0.78, r));
    col += volt * ray * rayMask * mix(0.035, 0.085, uIntensity) * intro;

    float dust = 0.0;
    for (int i = 0; i < 14; i++) {
        float fi = float(i);
        float h1 = hash21(float2(fi * 1.73 + 0.4, 3.2));
        float h2 = hash21(float2(fi * 2.41 + 1.1, 7.7));
        float h3 = hash21(float2(fi * 0.91 + 2.3, 1.9));
        float ang = h1 * 6.2831853 + t * (0.10 + h2 * 0.16);
        float rad = mix(0.22, 0.80, h2) + sin(t * 3.0 + h3 * 6.28) * 0.02;
        float2 q = float2(cos(ang), sin(ang)) * rad;
        q.x /= aspect;
        float d = length(p - q);
        float tw = 0.55 + 0.45 * sin(t * 12.0 + h3 * 25.0);
        dust += smoothstep(0.012, 0.0, d) * tw;
    }
    col += mix(paper, volt, 0.35) * dust * (0.32 + 0.30 * uIntensity) * intro;

    float vig = smoothstep(0.45, 1.15, length(float2((uv.x - 0.5) * aspect, uv.y - 0.5)));
    col *= 1.0 - 0.55 * vig;
    return half4(col, 1.0);
}
"""

/** Keeps the API 33 RuntimeShader reference out of classes loaded on older Android releases. */
private interface CelebrationBackgroundShader {
    fun draw(canvas: Canvas, width: Float, height: Float, time: Float, major: Boolean): Boolean
}

private object CelebrationShaderFactory {
    fun create(): CelebrationBackgroundShader? =
        if (Build.VERSION.SDK_INT >= 33) {
            runCatching { CelebrationApi33Shader() }.getOrNull()
        } else {
            null
        }
}

@RequiresApi(33)
private class CelebrationApi33Shader : CelebrationBackgroundShader {
    private val shader = RuntimeShader(CELEBRATION_SHADER)
    private val paint = android.graphics.Paint().apply { isAntiAlias = true }

    override fun draw(canvas: Canvas, width: Float, height: Float, time: Float, major: Boolean): Boolean =
        runCatching {
            shader.setFloatUniform("uSize", width, height)
            shader.setFloatUniform("uTime", time)
            shader.setFloatUniform("uIntensity", if (major) 1f else 0f)
            paint.shader = shader
            canvas.nativeCanvas.drawRect(0f, 0f, width, height, paint)
        }.isSuccess
}

/**
 * Full-screen celebration card shown once for every newly unlocked achievement. The finite shader
 * entrance plays and then holds; nothing auto-dismisses. The user must tap accept to move on to
 * the next queued achievement (or close the overlay after the last one).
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
    val progress = remember(animationKey) { Animatable(0f) }
    val pop = remember(animationKey) { Animatable(0.55f) }
    val wobble = remember(animationKey) { Animatable(-10f) }
    val backgroundShader = remember { CelebrationShaderFactory.create() }

    LaunchedEffect(animationKey) {
        progress.snapTo(0f)
        pop.snapTo(0.55f)
        wobble.snapTo(if (major) -14f else -10f)
        launch { pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 220f)) }
        launch { wobble.animateTo(0f, spring(dampingRatio = 0.38f, stiffness = 150f)) }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (major) 2_100 else 1_600,
                easing = LinearEasing,
            ),
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = progress.value.coerceIn(0f, 1f)
            var drew = false
            if (backgroundShader != null) {
                drawIntoCanvas { canvas ->
                    drew = backgroundShader.draw(canvas, size.width, size.height, t, major)
                }
            }
            if (!drew) drawFallbackCelebration(t, major, animationKey)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val t = progress.value
                    alpha = ((t - 0.04f) / 0.26f).coerceIn(0f, 1f)
                }
                .padding(horizontal = 28.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MicroLabel(
                text = if (major) "rare achievement" else "achievement unlocked",
                color = WorkoutVolt,
            )
            Spacer(Modifier.height(24.dp))
            val badgeSize = if (major) 164.dp else 138.dp
            Box(
                modifier = Modifier.size(badgeSize),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = progress.value * 90f
                        },
                ) {
                    val pad = 3.dp.toPx()
                    val ringSize = androidx.compose.ui.geometry.Size(
                        size.width - pad * 2f,
                        size.height - pad * 2f,
                    )
                    drawArc(
                        color = WorkoutVolt.copy(alpha = if (major) 0.92f else 0.70f),
                        startAngle = 0f,
                        sweepAngle = if (major) 280f else 235f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = ringSize,
                        style = Stroke(width = if (major) 2.6.dp.toPx() else 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = WorkoutText.copy(alpha = 0.26f),
                        startAngle = 180f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = ringSize,
                        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(badgeSize - 18.dp)
                        .graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                            rotationZ = wobble.value
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    WorkoutVolt.copy(alpha = 0.18f),
                                    WorkoutDock,
                                ),
                            ),
                        )
                        .border(
                            width = if (major) 2.2.dp else 1.6.dp,
                            color = WorkoutVolt.copy(alpha = if (major) 0.92f else 0.68f),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = unlock.emoji,
                        style = TextStyle(
                            fontSize = if (major) 78.sp else 58.sp,
                            lineHeight = if (major) 84.sp else 62.sp,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            unlock.threshold?.let { threshold ->
                RollingNumber(
                    value = threshold,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Black,
                        fontSize = if (major) 60.sp else 38.sp,
                        lineHeight = if (major) 62.sp else 40.sp,
                        letterSpacing = (-2f).sp,
                    ),
                    color = WorkoutVolt,
                    durationMs = if (major) 1_400 else 720,
                    formatter = { formatCount(it) },
                    contentDescription = "${formatCount(threshold)} ${unlock.unit.orEmpty()}",
                )
                Spacer(Modifier.height(6.dp))
            }
            Text(
                text = unlock.label,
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
            Spacer(Modifier.height(30.dp))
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

/** Canvas fallback for pre-Android 13 devices and immediate shader failure. */
private fun DrawScope.drawFallbackCelebration(t: Float, major: Boolean, animationKey: String) {
    val intro = (t / 0.34f).coerceIn(0f, 1f)
    drawRect(color = Color(0xFF040504))
    val center = Offset(size.width / 2f, size.height * 0.38f)
    val baseRadius = size.minDimension * if (major) 0.19f else 0.15f
    val glowRadius = baseRadius * (0.9f + intro * (if (major) 0.8f else 0.55f))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                WorkoutVolt.copy(alpha = (if (major) 0.18f else 0.12f) * intro),
                WorkoutVolt.copy(alpha = 0.035f * intro),
                Color.Transparent,
            ),
            center = center,
            radius = glowRadius,
        ),
        radius = glowRadius,
        center = center,
    )
    val ringCount = if (major) 3 else 2
    repeat(ringCount) { index ->
        val wave = ((t * (if (major) 1.6f else 1.2f)) + index * 0.22f) % 1f
        drawCircle(
            color = WorkoutVolt.copy(alpha = (1f - wave) * 0.26f * intro),
            radius = baseRadius * (0.45f + wave * (if (major) 1.45f else 1.0f)),
            center = center,
            style = Stroke(width = 2.dp.toPx()),
        )
    }
    val rayCount = if (major) 20 else 14
    repeat(rayCount) { index ->
        val seed = ((animationKey.hashCode() + index * 7_919) and 0x7fffffff).toFloat() / 0x7fffffff.toFloat()
        val angle = (index.toFloat() / rayCount) * 6.2831853f + t * 0.4f + seed * 0.25f
        val inner = baseRadius * 1.12f
        val outer = inner * (1.10f + 0.28f * intro + seed * 0.18f)
        drawLine(
            color = WorkoutVolt.copy(alpha = (if (major) 0.11f else 0.06f) * intro),
            start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
            end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
            strokeWidth = (if (major) 2f else 1.5f).dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    val particleCount = if (major) 24 else 14
    val seedBase = animationKey.hashCode()
    repeat(particleCount) { index ->
        val seed = ((seedBase + index * 7_919) and 0x7fffffff).toFloat() / 0x7fffffff.toFloat()
        val angle = (index.toFloat() / particleCount) * 6.2831853f + seed * 0.65f + t * 0.35f
        val distance = baseRadius * (1.05f + t * (0.8f + seed * (if (major) 1.55f else 1.05f)))
        val position = Offset(
            x = center.x + cos(angle) * distance,
            y = center.y + sin(angle) * distance - t * t * (if (major) 30f else 16f),
        )
        val radius = (if (major) 3.4f else 2.4f).dp.toPx() * (0.45f + seed * 0.7f)
        val particleColor = if (index % 3 == 0) WorkoutText else WorkoutVolt
        drawCircle(
            color = particleColor.copy(alpha = 0.55f * intro),
            radius = radius.coerceAtLeast(0.7f),
            center = position,
        )
    }
}
