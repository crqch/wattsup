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
 * AGSL celebration field (Android 13+): rotating rays, expanding shockwave rings, orbiting
 * particles, twinkling sparks and a pulsing volt glow, all driven by the animation timeline.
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
    float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.36);
    float r = length(p);
    float a = atan(p.y, p.x);
    float t = clamp(uTime, 0.0, 1.0);
    float entry = smoothstep(0.0, 0.15, t);
    float fadeOut = 1.0 - smoothstep(0.84, 1.0, t);
    float alpha = entry * fadeOut;

    float3 volt = float3(0.808, 0.984, 0.251);
    float3 paper = float3(0.957, 0.953, 0.933);
    float3 ink = float3(0.016, 0.020, 0.016);
    float3 col = ink;

    float glowR = mix(0.34, 0.64, entry) + 0.045 * sin(t * 9.0 + uIntensity);
    float glow = smoothstep(glowR, 0.0, r) * (0.22 + 0.24 * uIntensity) * entry;
    col += volt * glow;

    float wave = fract(t * mix(1.7, 2.5, uIntensity) + 0.06);
    float ringR = wave * mix(0.50, 0.86, uIntensity);
    float ring = smoothstep(0.014, 0.0, abs(r - ringR)) * (1.0 - wave) * entry;
    col += volt * ring * (0.65 + 0.35 * uIntensity);

    float wave2 = fract(t * 1.7 + 0.55);
    float ring2R = wave2 * 0.68;
    float ring2 = smoothstep(0.010, 0.0, abs(r - ring2R)) * (1.0 - wave2) * entry;
    col += paper * ring2 * 0.22;

    float rayCount = mix(16.0, 24.0, uIntensity);
    float sector = floor((a + 3.14159265) / 6.2831853 * rayCount);
    float jitter = hash21(float2(sector, 3.0));
    float rayWave = 0.5 + 0.5 * sin(a * rayCount + t * 2.4 + jitter * 6.2831);
    float rays = smoothstep(0.70, 1.0, rayWave);
    float rayMask = smoothstep(0.24, 0.36, r) * (1.0 - smoothstep(0.48, 0.90, r));
    col += volt * rays * rayMask * mix(0.10, 0.28, uIntensity) * entry;

    float sparks = 0.0;
    for (int i = 0; i < 10; i++) {
        float fi = float(i);
        float h1 = hash21(float2(fi * 1.37 + 0.7, 2.1));
        float h2 = hash21(float2(fi * 2.17 + 1.3, 5.3));
        float angle = h1 * 6.2831853 + t * (0.35 + h2 * 0.55);
        float dist = mix(0.24, 0.30 + 0.50 * h2, smoothstep(0.0, 0.6, t));
        float2 q = float2(cos(angle), sin(angle)) * dist;
        q.x /= aspect;
        float d = length(p - q);
        sparks += smoothstep(0.017, 0.0, d) * (1.0 - smoothstep(0.55, 1.0, t));
    }
    col += mix(paper, volt, 0.45) * sparks * mix(0.50, 0.95, uIntensity);

    float2 grid = uv * float2(40.0, 64.0) + float2(t * 7.0, -t * 5.0);
    float2 cell = floor(grid);
    float2 f = fract(grid) - 0.5;
    float h = hash21(cell);
    float twinkle = 0.5 + 0.5 * sin(t * 22.0 + h * 28.0);
    float star = step(0.88, h) * smoothstep(0.13, 0.0, length(f)) * twinkle;
    col += paper * star * 0.50 * entry;

    float vig = smoothstep(0.55, 1.15, length(float2((uv.x - 0.5) * aspect, uv.y - 0.5)));
    col *= 1.0 - 0.38 * vig;
    return half4(col * alpha, alpha);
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
 * Full-screen finite celebration overlay shown once for every newly unlocked achievement.
 * Multiple unlocks are queued by the ViewModel and play back-to-back. An AGSL RuntimeShader
 * (Android 13+) drives the rotating rays, shockwaves, particles and glow; older releases use a
 * Canvas fallback with the same timeline. Major milestones run longer and brighter.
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
        launch { pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 230f)) }
        launch { wobble.animateTo(0f, spring(dampingRatio = 0.32f, stiffness = 140f)) }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (major) 3_100 else 2_300,
                easing = LinearEasing,
            ),
        )
        onDismiss()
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
                    alpha = (1f - ((t - 0.84f) / 0.16f).coerceIn(0f, 1f))
                }
                .padding(horizontal = 28.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MicroLabel(
                text = if (major) "rare achievement" else "achievement unlocked",
                color = WorkoutVolt,
            )
            Spacer(Modifier.height(22.dp))
            val badgeSize = if (major) 178.dp else 144.dp
            Box(
                modifier = Modifier.size(badgeSize),
                contentAlignment = Alignment.Center,
            ) {
                // Rotating energy ring + soft halo behind the emoji badge.
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = progress.value * 110f
                        },
                ) {
                    val pad = 3.dp.toPx()
                    val ringSize = androidx.compose.ui.geometry.Size(
                        size.width - pad * 2f,
                        size.height - pad * 2f,
                    )
                    drawArc(
                        color = WorkoutVolt.copy(alpha = if (major) 0.95f else 0.72f),
                        startAngle = 0f,
                        sweepAngle = if (major) 300f else 250f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = ringSize,
                        style = Stroke(width = if (major) 3.dp.toPx() else 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = WorkoutText.copy(alpha = 0.30f),
                        startAngle = 180f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = ringSize,
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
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
                                    WorkoutVolt.copy(alpha = 0.20f),
                                    WorkoutDock,
                                ),
                            ),
                        )
                        .border(
                            width = if (major) 2.5.dp else 2.dp,
                            color = WorkoutVolt.copy(alpha = if (major) 0.95f else 0.72f),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = unlock.emoji,
                        style = TextStyle(
                            fontSize = if (major) 86.sp else 62.sp,
                            lineHeight = if (major) 92.sp else 66.sp,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            unlock.threshold?.let { threshold ->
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
                text = if (hasNext) "next" else "keep going",
                onClick = onDismiss,
                style = PillStyle.Volt,
                height = 54.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Canvas fallback for pre-Android 13 devices and immediate shader failure. */
private fun DrawScope.drawFallbackCelebration(t: Float, major: Boolean, animationKey: String) {
    val entry = (t / 0.15f).coerceIn(0f, 1f)
    val fadeOut = 1f - ((t - 0.84f) / 0.16f).coerceIn(0f, 1f)
    val alpha = entry * fadeOut
    drawRect(color = Color(0xFF040504).copy(alpha = alpha))
    val center = Offset(size.width / 2f, size.height * 0.36f)
    val baseRadius = size.minDimension * if (major) 0.22f else 0.16f
    val glowRadius = baseRadius * (1.1f + entry * (if (major) 1.6f else 1.0f))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                WorkoutVolt.copy(alpha = (if (major) 0.36f else 0.24f) * entry * fadeOut),
                WorkoutVolt.copy(alpha = 0.10f * entry * fadeOut),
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
        val wave = ((t * (if (major) 2.4f else 1.8f)) + index * 0.22f) % 1f
        if (entry > 0f) {
            drawCircle(
                color = WorkoutVolt.copy(alpha = (1f - wave) * 0.38f * fadeOut),
                radius = baseRadius * (0.45f + wave * (if (major) 1.55f else 1.05f)),
                center = center,
                style = Stroke(width = 2.4.dp.toPx()),
            )
        }
    }
    val rayCount = if (major) 24 else 14
    repeat(rayCount) { index ->
        val seed = ((animationKey.hashCode() + index * 7_919) and 0x7fffffff).toFloat() / 0x7fffffff.toFloat()
        val angle = (index.toFloat() / rayCount) * 6.2831853f + t * 0.5f + seed * 0.25f
        val inner = baseRadius * (1.05f + 0.06f * sin(t * 18f + seed * 6f))
        val outer = inner * (1.14f + 0.36f * entry + seed * 0.24f)
        drawLine(
            color = WorkoutVolt.copy(alpha = (if (major) 0.34f else 0.20f) * entry * fadeOut),
            start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
            end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
            strokeWidth = (if (major) 2.4f else 1.7f).dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    val particleCount = if (major) 32 else 16
    val seedBase = animationKey.hashCode()
    repeat(particleCount) { index ->
        val seed = ((seedBase + index * 7_919) and 0x7fffffff).toFloat() / 0x7fffffff.toFloat()
        val angle = (index.toFloat() / particleCount) * 6.2831853f + seed * 0.65f + t * 0.8f
        val distance = baseRadius * (1.05f + t * (1.0f + seed * (if (major) 1.75f else 1.15f)))
        val position = Offset(
            x = center.x + cos(angle) * distance,
            y = center.y + sin(angle) * distance - t * t * (if (major) 44f else 22f),
        )
        val radius = (if (major) 4.6f else 3.2f).dp.toPx() * (0.5f + seed * 0.85f) * (1f - t * 0.45f)
        val particleColor = if (index % 3 == 0) WorkoutText else WorkoutVolt
        drawCircle(
            color = particleColor.copy(alpha = (1f - t * 0.85f) * 0.88f * entry),
            radius = radius.coerceAtLeast(0.8f),
            center = position,
        )
    }
}
