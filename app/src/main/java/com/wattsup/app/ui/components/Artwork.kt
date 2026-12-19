package com.wattsup.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wattsup.app.ui.theme.WattsTheme
import kotlin.math.sqrt

/**
 * Brand motif: concentric rounded signal rings offset toward the top-right of the bounds. Fully
 * original vector drawing; used faintly behind Home, within the global card, on onboarding and
 * behind Summary.
 */
@Composable
fun SignalRings(
    modifier: Modifier = Modifier,
    color: Color,
    strokeWidth: Dp = 1.6.dp,
    ringCount: Int = 6,
    baseAlpha: Float = 1f,
    rotationDegrees: Float = -18f,
    centerXFraction: Float = 0.60f,
    centerYFraction: Float = 0.42f,
) {
    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val center = Offset(size.width * centerXFraction, size.height * centerYFraction)
        val maxRx = maxOf(size.width, size.height) * 0.54f
        val maxRy = maxRx * 0.86f
        val stroke = strokeWidth.toPx()
        val count = ringCount.coerceAtLeast(2)
        rotate(degrees = rotationDegrees, pivot = center) {
            for (index in 0 until count) {
                val t = index.toFloat() / (count - 1).toFloat()
                val factor = 1f - t * 0.82f
                val rx = maxRx * factor
                val ry = maxRy * factor
                val alpha = baseAlpha * (0.07f + t * 0.31f)
                drawOval(
                    color = color.copy(alpha = alpha.coerceIn(0f, 1f)),
                    topLeft = Offset(center.x - rx, center.y - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
    }
}

/**
 * Original step-by-step counting illustration: a phone lying on the floor (right, volt lens), a
 * head shape at the top position and at the down position, a dotted movement path, signal arcs
 * from the lens and a small down arrow. No faces, photos or bitmaps.
 */
@Composable
fun FaceDistanceArt(modifier: Modifier = Modifier) {
    val colors = WattsTheme.colors
    val stroke = colors.ink
    val volt = colors.volt
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Floor line
        drawLine(
            color = colors.inkFaint.copy(alpha = 0.55f),
            start = Offset(w * 0.07f, h * 0.85f),
            end = Offset(w * 0.93f, h * 0.85f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Phone lying flat on the floor, lens facing the user (left).
        val phoneTop = h * 0.665f
        val phoneHeight = h * 0.145f
        val phoneLeft = w * 0.585f
        val phoneWidth = w * 0.325f
        drawRoundRect(
            color = stroke,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneWidth, phoneHeight),
            cornerRadius = CornerRadius(phoneHeight * 0.34f, phoneHeight * 0.34f),
        )
        drawRoundRect(
            color = colors.surface.copy(alpha = 0.20f),
            topLeft = Offset(phoneLeft + phoneHeight * 0.26f, phoneTop + phoneHeight * 0.14f),
            size = Size(phoneWidth - phoneHeight * 0.52f, phoneHeight * 0.72f),
            cornerRadius = CornerRadius(phoneHeight * 0.22f, phoneHeight * 0.22f),
        )
        val lens = Offset(phoneLeft + phoneHeight * 0.16f, phoneTop + phoneHeight * 0.5f)
        drawCircle(color = volt, radius = phoneHeight * 0.135f, center = lens)
        drawCircle(color = stroke, radius = phoneHeight * 0.055f, center = lens)

        // Signal arcs fanning from the lens toward the user.
        for (index in 0 until 3) {
            val radius = w * (0.105f + index * 0.082f)
            drawArc(
                color = volt.copy(alpha = 0.95f - index * 0.26f),
                startAngle = 168f,
                sweepAngle = 94f,
                useCenter = false,
                topLeft = Offset(lens.x - radius, lens.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        val headRadius = minOf(w, h) * 0.075f
        val farCenter = Offset(w * 0.265f, h * 0.29f)
        val nearCenter = Offset(w * 0.405f, h * 0.59f)

        // Dotted movement path between top and down positions.
        val motionPath = Path().apply {
            moveTo(farCenter.x - headRadius * 1.25f, farCenter.y + headRadius * 1.35f)
            cubicTo(
                w * 0.145f,
                h * 0.55f,
                w * 0.21f,
                h * 0.665f,
                nearCenter.x - headRadius * 1.15f,
                nearCenter.y + headRadius * 0.95f,
            )
        }
        drawPath(
            path = motionPath,
            color = colors.inkFaint,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 6.dp.toPx()), 0f),
            ),
        )

        // Top position head (ink) and down position head (volt with halo).
        drawCircle(color = stroke, radius = headRadius, center = farCenter)
        drawCircle(color = volt.copy(alpha = 0.22f), radius = headRadius * 1.55f, center = nearCenter)
        drawCircle(color = volt, radius = headRadius, center = nearCenter)
        drawCircle(color = stroke, radius = headRadius, center = nearCenter, style = Stroke(width = 2.5.dp.toPx()))

        // Tiny down arrow next to the near head to reinforce "closer = down".
        val arrowX = nearCenter.x + headRadius * 1.85f
        val arrowTop = nearCenter.y - headRadius * 0.55f
        val arrowTip = nearCenter.y + headRadius * 0.62f
        val arrowStroke = 2.4.dp.toPx()
        drawLine(stroke, Offset(arrowX, arrowTop), Offset(arrowX, arrowTip), strokeWidth = arrowStroke, cap = StrokeCap.Round)
        drawLine(
            stroke,
            Offset(arrowX - headRadius * 0.48f, arrowTip - headRadius * 0.46f),
            Offset(arrowX, arrowTip),
            strokeWidth = arrowStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            stroke,
            Offset(arrowX + headRadius * 0.48f, arrowTip - headRadius * 0.46f),
            Offset(arrowX, arrowTip),
            strokeWidth = arrowStroke,
            cap = StrokeCap.Round,
        )
    }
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

/** Placeholder camera preview for previews and screenshot tests: a soft monochrome studio glow. */
@Composable
fun FakeCameraPreview(modifier: Modifier = Modifier) {
    val colors = WattsTheme.colors
    Canvas(modifier = modifier) {
        drawRect(color = Color(0xFF1B1E19))
        drawCircle(
            color = Color(0xFF3B4036),
            radius = size.minDimension * 0.58f,
            center = Offset(size.width * 0.5f, size.height * 0.38f),
        )
        drawCircle(
            color = Color(0xFF555B4D),
            radius = size.minDimension * 0.34f,
            center = Offset(size.width * 0.5f, size.height * 0.35f),
        )
        drawCircle(
            color = Color(0xFF6A705F).copy(alpha = 0.75f),
            radius = size.minDimension * 0.17f,
            center = Offset(size.width * 0.5f, size.height * 0.33f),
        )
        // Faint corner glow so the fake preview echoes the brand without text.
        drawCircle(
            color = colors.volt.copy(alpha = 0.06f),
            radius = size.minDimension * 0.5f,
            center = Offset(size.width * 0.05f, size.height * 0.95f),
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
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.35f), Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}
