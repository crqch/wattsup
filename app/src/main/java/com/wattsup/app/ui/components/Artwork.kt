package com.wattsup.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.R
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Counting guide illustration: a side view of the person moving from the raised plank to the
 * lowered push-up toward a phone lying flat on the floor, with the lime camera field fanning from
 * the top-surface lens. Transparent light and dark PNGs match the active theme without a card
 * background, so the artwork sits cleanly on both paper and dark surfaces.
 */
@Composable
fun FaceDistanceArt(modifier: Modifier = Modifier) {
    val artwork = if (WattsTheme.colors.isDark) {
        R.drawable.counting_guide_dark
    } else {
        R.drawable.counting_guide_light
    }
    Image(
        painter = painterResource(artwork),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
        alignment = Alignment.Center,
    )
}

/**
 * Original opt-in illustration: a line-drawn globe with latitude/longitude curves, a volt center
 * dot and an ink lock badge. Paired with copy about sharing only a rep count.
 */
@Composable
fun GlobeLockArt(modifier: Modifier = Modifier) {
    val colors = WattsTheme.colors
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val center = Offset(w * 0.46f, h * 0.47f)
        val radius = minOf(w, h) * 0.30f
        val stroke = 2.5.dp.toPx()
        val line = colors.ink

        drawCircle(color = line, radius = radius, center = center, style = Stroke(width = stroke))
        drawLine(
            color = line,
            start = Offset(center.x - radius, center.y),
            end = Offset(center.x + radius, center.y),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // Longitude ellipse and two latitude bands.
        drawOval(
            color = line,
            topLeft = Offset(center.x - radius * 0.46f, center.y - radius),
            size = Size(radius * 0.92f, radius * 2f),
            style = Stroke(width = stroke),
        )
        for (offset in listOf(-0.48f, 0.48f)) {
            val y = center.y + radius * offset
            val chordHalf = radius * sqrt(1f - offset * offset) * 0.98f
            drawLine(
                color = line.copy(alpha = 0.55f),
                start = Offset(center.x - chordHalf, y),
                end = Offset(center.x + chordHalf, y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        // Volt center dot with a soft halo.
        drawCircle(color = colors.volt.copy(alpha = 0.28f), radius = radius * 0.32f, center = center)
        drawCircle(color = colors.volt, radius = radius * 0.17f, center = center)
        drawCircle(color = line, radius = radius * 0.17f, center = center, style = Stroke(width = 2.dp.toPx()))

        // Outward ticks.
        for ((dx, dy) in listOf(0f to -1f, 0.92f to -0.35f, -0.92f to -0.35f)) {
            val direction = Offset(dx, dy)
            val length = sqrt(direction.x * direction.x + direction.y * direction.y).coerceAtLeast(0.001f)
            val unit = Offset(direction.x / length, direction.y / length)
            val start = Offset(center.x + unit.x * radius * 1.16f, center.y + unit.y * radius * 1.16f)
            val end = Offset(center.x + unit.x * radius * 1.29f, center.y + unit.y * radius * 1.29f)
            drawLine(color = colors.inkFaint, start = start, end = end, strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
        }

        // Lock badge, bottom-right.
        val badgeCenter = Offset(w * 0.77f, h * 0.72f)
        val badgeRadius = minOf(w, h) * 0.13f
        drawCircle(color = colors.surface, radius = badgeRadius * 1.16f, center = badgeCenter)
        drawCircle(color = line, radius = badgeRadius, center = badgeCenter)
        val bodyWidth = badgeRadius * 1.06f
        val bodyHeight = badgeRadius * 0.78f
        drawRoundRect(
            color = colors.volt,
            topLeft = Offset(badgeCenter.x - bodyWidth / 2f, badgeCenter.y - bodyHeight * 0.12f),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(bodyHeight * 0.3f, bodyHeight * 0.3f),
        )
        // Shackle is volt so it stays legible against the ink badge circle.
        drawArc(
            color = colors.volt,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(badgeCenter.x - bodyWidth * 0.28f, badgeCenter.y - bodyHeight * 0.88f),
            size = Size(bodyWidth * 0.56f, bodyHeight * 0.95f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

/** Minimal line-drawn globe glyph used in the global card and the connection row. */
@Composable
fun GlobeGlyph(
    modifier: Modifier = Modifier,
    tint: Color = WattsTheme.colors.ink,
    strokeWidth: Dp = 1.7.dp,
) {
    Canvas(modifier = modifier) {
        val d = minOf(size.width, size.height)
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = d * 0.40f
        val sw = strokeWidth.toPx()
        drawCircle(color = tint, radius = r, center = c, style = Stroke(width = sw))
        drawLine(tint, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = sw, cap = StrokeCap.Round)
        drawOval(
            color = tint,
            topLeft = Offset(c.x - r * 0.46f, c.y - r),
            size = Size(r * 0.92f, r * 2f),
            style = Stroke(width = sw),
        )
    }
}

/** Small glowing volt dot with an expanding halo, used by "live" indicators. */
@Composable
fun LiveDot(modifier: Modifier = Modifier, color: Color, haloColor: Color = color) {
    Canvas(modifier = modifier) {
        val radius = minOf(size.width, size.height) * 0.22f
        drawCircle(color = haloColor.copy(alpha = 0.20f), radius = radius * 2.1f)
        drawCircle(color = color, radius = radius)
    }
}

@Composable
fun CircleGlyph(modifier: Modifier = Modifier, color: Color, filled: Boolean = true) {
    Canvas(modifier = modifier) {
        val radius = minOf(size.width, size.height) * 0.40f
        val center = Offset(size.width / 2f, size.height / 2f)
        if (filled) {
            drawCircle(color = color, radius = radius, center = center)
        } else {
            drawCircle(color = color, radius = radius, center = center, style = Stroke(width = 2.dp.toPx()))
        }
    }
}

/**
 * Original illustration for the manual-counting edition: a volt tap target with concentric ripple
 * rings and a bold "+1" at its centre, plus a caption pill underneath. Uses the same ink-and-volt
 * line style as [FaceDistanceArt] and no raster assets.
 */
@Composable
fun ManualCountArt(modifier: Modifier = Modifier) {
    val colors = WattsTheme.colors
    val measurer = rememberTextMeasurer()
    val numberStyle = TextStyle(
        fontFamily = InterTight,
        fontWeight = FontWeight.Black,
        fontSize = 28.sp,
        lineHeight = 30.sp,
        letterSpacing = (-1.2).sp,
        color = colors.inkOnVolt,
    )
    val labelStyle = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 9.sp,
        lineHeight = 11.sp,
        letterSpacing = 0.7.sp,
        color = colors.ink,
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val center = Offset(w * 0.5f, h * 0.43f)
        val radius = minOf(w, h) * 0.24f

        // Three ripple rings suggest a tap landing on the target.
        for (index in 0 until 3) {
            drawCircle(
                color = if (index == 0) colors.volt else colors.inkFaint,
                radius = radius * (1.32f + index * 0.34f),
                center = center,
                style = Stroke(width = if (index == 0) 2.2.dp.toPx() else 1.4.dp.toPx()),
                alpha = if (index == 0) 0.60f else 0.25f - index * 0.06f,
            )
        }

        // Outer ink button ring, volt face and bold rep marker.
        drawCircle(color = colors.ink, radius = radius, center = center)
        drawCircle(color = colors.volt, radius = radius * 0.84f, center = center)
        val plus = measurer.measure("+1", numberStyle)
        drawText(
            textLayoutResult = plus,
            topLeft = Offset(
                center.x - plus.size.width / 2f,
                center.y - plus.size.height / 2f,
            ),
        )

        // Small ink/volt dots orbiting the target keep the brand motif present.
        for ((dx, dy) in listOf(-1.52f to -0.54f, 1.48f to -0.70f, 1.58f to 0.48f, -1.45f to 0.62f)) {
            drawCircle(
                color = if (dy < 0f) colors.volt else colors.ink,
                radius = 3.dp.toPx(),
                center = Offset(center.x + radius * dx, center.y + radius * dy),
            )
        }

        // Caption pill resting below the target.
        val label = measurer.measure("TAP +1 AFTER EACH REP", labelStyle)
        val padH = 10.dp.toPx()
        val padV = 5.dp.toPx()
        val pillWidth = label.size.width + padH * 2f
        val pillHeight = label.size.height + padV * 2f
        val pillLeft = (w - pillWidth) / 2f
        val pillTop = (h * 0.84f - pillHeight / 2f).coerceAtMost(h - pillHeight - 2.dp.toPx())
        val pillCorner = CornerRadius(pillHeight / 2f, pillHeight / 2f)
        drawRoundRect(
            color = colors.surface,
            topLeft = Offset(pillLeft, pillTop),
            size = Size(pillWidth, pillHeight),
            cornerRadius = pillCorner,
        )
        drawRoundRect(
            color = colors.hairline,
            topLeft = Offset(pillLeft, pillTop),
            size = Size(pillWidth, pillHeight),
            cornerRadius = pillCorner,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawText(
            textLayoutResult = label,
            topLeft = Offset(pillLeft + padH, pillTop + padV),
        )
    }
}

/** Placeholder camera preview for previews and screenshot tests: a soft monochrome studio glow. */
@Composable
fun FakeCameraPreview(modifier: Modifier = Modifier) {
    val colors = WattsTheme.colors
    Canvas(modifier = modifier) {
        drawRect(color = Color(0xFF1B1E19))
        // Camera-like ambient falloff built from soft radial glows only, never hard ring edges.
        val ambienceCenter = Offset(size.width * 0.5f, size.height * 0.36f)
        val ambienceRadius = size.minDimension * 0.68f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF555B4D),
                    0.42f to Color(0xFF3B4036),
                    1.0f to Color(0xFF1B1E19),
                ),
                center = ambienceCenter,
                radius = ambienceRadius,
            ),
            radius = ambienceRadius,
            center = ambienceCenter,
        )
        val warmCenter = Offset(size.width * 0.5f, size.height * 0.33f)
        val warmRadius = size.minDimension * 0.30f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF6A705F).copy(alpha = 0.55f),
                    1.0f to Color.Transparent,
                ),
                center = warmCenter,
                radius = warmRadius,
            ),
            radius = warmRadius,
            center = warmCenter,
        )
        // Faint corner glow so the fake preview echoes the brand without text.
        val glowCenter = Offset(size.width * 0.05f, size.height * 0.95f)
        val glowRadius = size.minDimension * 0.6f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to colors.volt.copy(alpha = 0.08f),
                    1.0f to Color.Transparent,
                ),
                center = glowCenter,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = glowCenter,
        )
    }
}

/**
 * Soft radial atmosphere glow for screen backgrounds. Draws a fading radial gradient circle; use
 * inside a full-screen Box with `Modifier.matchParentSize()`.
 */
@Composable
fun RadialGlow(
    modifier: Modifier = Modifier,
    color: Color,
    alpha: Float = 0.3f,
    centerXFraction: Float = 0.9f,
    centerYFraction: Float = 0.04f,
    radiusFraction: Float = 0.95f,
) {
    Canvas(modifier = modifier) {
        val radius = maxOf(size.width, size.height) * radiusFraction
        val center = Offset(size.width * centerXFraction, size.height * centerYFraction)
        if (radius <= 0f) return@Canvas
        // Dither the gradient at the platform layer: dark low-alpha glows on black only span a
        // handful of 8-bit levels, so un-dithered radial ramps read as visible concentric rings.
        val shader = android.graphics.RadialGradient(
            center.x,
            center.y,
            radius,
            intArrayOf(
                color.copy(alpha = alpha.coerceIn(0f, 1f)).toArgb(),
                color.copy(alpha = (alpha * 0.55f).coerceIn(0f, 1f)).toArgb(),
                color.copy(alpha = (alpha * 0.18f).coerceIn(0f, 1f)).toArgb(),
                android.graphics.Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.35f, 0.7f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        drawIntoCanvas { canvas ->
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                isDither = true
                this.shader = shader
            }
            canvas.nativeCanvas.drawCircle(center.x, center.y, radius, paint)
        }
    }
}
