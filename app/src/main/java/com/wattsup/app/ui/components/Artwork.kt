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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Brand motif: concentric organic signal rings offset toward the top-right of the bounds. Each
 * ring is a deterministic wobbly path drawn with a sweep gradient highlight, soft glow and a
 * partial bright arc over a low radial gradient bloom, so the lines feel like lived-in light
 * bands instead of flat strokes. Fully original vector drawing with no bitmaps or animation.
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
        val alphaScale = baseAlpha.coerceIn(0f, 1f)
        if (alphaScale <= 0f) return@Canvas
        val seed = centerXFraction * 7.3f + centerYFraction * 11.7f + rotationDegrees * 0.013f

        rotate(degrees = rotationDegrees, pivot = center) {
            // Soft radial gradient bloom behind the distorted rings.
            drawOval(
                brush = Brush.radialGradient(
                    0f to Color.Transparent,
                    0.26f to color.copy(alpha = (alphaScale * 0.030f).coerceIn(0f, 1f)),
                    0.48f to color.copy(alpha = (alphaScale * 0.072f).coerceIn(0f, 1f)),
                    0.68f to color.copy(alpha = (alphaScale * 0.040f).coerceIn(0f, 1f)),
                    0.86f to color.copy(alpha = (alphaScale * 0.016f).coerceIn(0f, 1f)),
                    1f to Color.Transparent,
                    center = center,
                    radius = maxRx * 1.04f,
                ),
                topLeft = Offset(center.x - maxRx, center.y - maxRy),
                size = Size(maxRx * 2f, maxRy * 2f),
            )

            for (index in 0 until count) {
                val t = index.toFloat() / (count - 1).toFloat()
                val factor = 1f - t * 0.82f
                val rx = maxRx * factor
                val ry = maxRy * factor
                val phase = seed + index * 1.37f
                val wobble = 0.032f + 0.024f * abs(sin(index * 1.7f + seed))
                val path = Path()
                val samples = 96
                for (i in 0..samples) {
                    val theta = (i.toFloat() / samples) * (2f * PI.toFloat())
                    val wave = 1f + wobble * (
                        0.56f * sin(3f * theta + phase) +
                            0.28f * sin(5f * theta - phase * 1.3f) +
                            0.16f * sin(8f * theta + phase * 0.7f)
                        )
                    val x = center.x + cos(theta) * rx * wave
                    val y = center.y + sin(theta) * ry * wave
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()

                val brightness = ((0.14f + t * 0.36f) * alphaScale).coerceIn(0f, 1f)
                val highlight = (brightness * 1.5f).coerceIn(0f, 1f)
                val mid = (brightness * 0.72f).coerceIn(0f, 1f)
                val fade = (brightness * 0.14f).coerceIn(0f, 1f)
                val ringWidth = stroke * (0.86f + 0.34f * (0.5f + 0.5f * sin(index * 1.9f + phase)))

                // Soft halo behind the band.
                drawPath(
                    path = path,
                    color = color.copy(alpha = (brightness * 0.22f).coerceIn(0f, 1f)),
                    style = Stroke(
                        width = ringWidth * 4.4f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                val ringBrush = Brush.sweepGradient(
                    0f to color.copy(alpha = fade),
                    0.15f to color.copy(alpha = highlight),
                    0.32f to color.copy(alpha = mid),
                    0.50f to color.copy(alpha = highlight * 0.94f),
                    0.66f to color.copy(alpha = mid * 0.86f),
                    0.82f to color.copy(alpha = (brightness * 0.95f).coerceIn(0f, 1f)),
                    1f to color.copy(alpha = fade),
                    center = center,
                )
                rotate(degrees = (index * 31f) % 360f, pivot = center) {
                    drawPath(
                        path = path,
                        brush = ringBrush,
                        style = Stroke(
                            width = ringWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }

                // A partial bright arc and a dotted outer echo add directional variety.
                val startDeg = (index * 53f + 18f + phase * 7f) % 360f
                val sweepDeg = 30f + (index % 3) * 11f
                val arcStart = Math.toRadians(startDeg.toDouble()).toFloat()
                val arcSweep = Math.toRadians(sweepDeg.toDouble()).toFloat()
                val arcPath = Path()
                val arcSteps = 32
                var startPoint = Offset.Zero
                var endPoint = Offset.Zero
                for (i in 0..arcSteps) {
                    val theta = arcStart + (i.toFloat() / arcSteps) * arcSweep
                    val wave = 1f + wobble * (
                        0.56f * sin(3f * theta + phase) +
                            0.28f * sin(5f * theta - phase * 1.3f) +
                            0.16f * sin(8f * theta + phase * 0.7f)
                        )
                    val point = Offset(
                        center.x + cos(theta) * rx * wave,
                        center.y + sin(theta) * ry * wave,
                    )
                    if (i == 0) {
                        startPoint = point
                        arcPath.moveTo(point.x, point.y)
                    } else {
                        endPoint = point
                        arcPath.lineTo(point.x, point.y)
                    }
                }
                drawPath(
                    path = arcPath,
                    color = color.copy(alpha = (highlight * 0.24f).coerceIn(0f, 1f)),
                    style = Stroke(
                        width = ringWidth * 3.2f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
                drawPath(
                    path = arcPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            color.copy(alpha = fade),
                            color.copy(alpha = highlight),
                            color.copy(alpha = (mid * 0.85f).coerceIn(0f, 1f)),
                        ),
                        start = startPoint,
                        end = endPoint,
                    ),
                    style = Stroke(
                        width = ringWidth * 1.42f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                if (index > 0 && index % 2 == 1) {
                    drawPath(
                        path = path,
                        color = color.copy(alpha = (brightness * 0.52f).coerceIn(0f, 1f)),
                        style = Stroke(
                            width = ringWidth * 0.62f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(stroke * 1.1f, stroke * 6.8f),
                                phase = index * stroke * 3.1f,
                            ),
                        ),
                    )
                }
            }
        }
    }
}

/**
 * Original step-by-step counting illustration, redesigned for clarity. A labelled side view shows
 * the phone lying flat on the floor (lens and signal arcs facing left), the head at the top "UP"
 * position (ink) and at the nearer "DOWN" position (volt), a dotted arrow tracing the downward
 * movement, and pill labels naming UP, DOWN and PHONE ON FLOOR. No faces, photos or bitmaps.
 */
@Composable
fun FaceDistanceArt(modifier: Modifier = Modifier) {
    val colors = WattsTheme.colors
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 9.sp,
        lineHeight = 11.sp,
        letterSpacing = 0.7.sp,
    )
    val mutedLabelStyle = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Medium,
        fontSize = 8.5.sp,
        lineHeight = 11.sp,
        letterSpacing = 0.5.sp,
        color = colors.inkMuted,
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val stroke = colors.ink
        val volt = colors.volt
        val floorY = h * 0.80f

        // Floor line.
        drawLine(
            color = colors.inkFaint.copy(alpha = 0.55f),
            start = Offset(w * 0.05f, floorY),
            end = Offset(w * 0.95f, floorY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Phone lying flat on the floor, lens and signal arcs facing the user on the left.
        val phoneHeight = h * 0.105f
        val phoneTop = floorY - phoneHeight
        val phoneLeft = w * 0.66f
        val phoneWidth = w * 0.28f
        drawRoundRect(
            color = stroke,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneWidth, phoneHeight),
            cornerRadius = CornerRadius(phoneHeight * 0.34f, phoneHeight * 0.34f),
        )
        drawRoundRect(
            color = colors.surface.copy(alpha = 0.22f),
            topLeft = Offset(phoneLeft + phoneHeight * 0.42f, phoneTop + phoneHeight * 0.15f),
            size = Size(phoneWidth - phoneHeight * 0.72f, phoneHeight * 0.70f),
            cornerRadius = CornerRadius(phoneHeight * 0.22f, phoneHeight * 0.22f),
        )
        val lens = Offset(phoneLeft + phoneHeight * 0.22f, phoneTop + phoneHeight * 0.5f)
        drawCircle(color = volt, radius = phoneHeight * 0.17f, center = lens)
        drawCircle(color = stroke, radius = phoneHeight * 0.07f, center = lens)

        // Signal arcs fan from the lens toward the face.
        for (index in 0 until 3) {
            val radius = w * (0.075f + index * 0.068f)
            drawArc(
                color = volt.copy(alpha = 0.95f - index * 0.24f),
                startAngle = 178f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(lens.x - radius, lens.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 2.3.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        val headRadius = minOf(w, h) * 0.086f
        val farCenter = Offset(w * 0.25f, h * 0.27f)
        val nearCenter = Offset(w * 0.48f, h * 0.585f)

        // Dotted movement path with an arrowhead pointing from the UP head to the DOWN head.
        val pathStart = Offset(farCenter.x - headRadius * 0.55f, farCenter.y + headRadius + 3.dp.toPx())
        val pathControl1 = Offset(w * 0.11f, h * 0.40f)
        val pathControl2 = Offset(w * 0.31f, h * 0.50f)
        val pathEnd = Offset(nearCenter.x - headRadius - 4.dp.toPx(), nearCenter.y - headRadius - 3.dp.toPx())
        val motionPath = Path().apply {
            moveTo(pathStart.x, pathStart.y)
            cubicTo(
                pathControl1.x, pathControl1.y,
                pathControl2.x, pathControl2.y,
                pathEnd.x, pathEnd.y,
            )
        }
        drawPath(
            path = motionPath,
            color = colors.inkMuted,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.2.dp.toPx(), 5.2.dp.toPx()), 0f),
            ),
        )
        // Arrowhead along the final tangent of the curve.
        val tangent = Offset(pathEnd.x - pathControl2.x, pathEnd.y - pathControl2.y)
        val tangentLength = sqrt(tangent.x * tangent.x + tangent.y * tangent.y).coerceAtLeast(0.001f)
        val dir = Offset(tangent.x / tangentLength, tangent.y / tangentLength)
        val normal = Offset(-dir.y, dir.x)
        val barb = 6.dp.toPx()
        val spread = 0.55f
        val barb1 = Offset(
            pathEnd.x - dir.x * barb * cos(spread) + normal.x * barb * sin(spread),
            pathEnd.y - dir.y * barb * cos(spread) + normal.y * barb * sin(spread),
        )
        val barb2 = Offset(
            pathEnd.x - dir.x * barb * cos(spread) - normal.x * barb * sin(spread),
            pathEnd.y - dir.y * barb * cos(spread) - normal.y * barb * sin(spread),
        )
        drawLine(colors.inkMuted, pathEnd, barb1, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(colors.inkMuted, pathEnd, barb2, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)

        // UP head (ink) with its label above.
        drawCircle(color = stroke, radius = headRadius, center = farCenter)
        drawChip(
            measurer = measurer,
            text = "UP",
            style = labelStyle.copy(color = colors.ink),
            center = Offset(farCenter.x, farCenter.y - headRadius - 16.dp.toPx()),
            background = colors.surface,
            border = colors.hairline,
        )

        // DOWN head (volt with halo and ink outline) with its label to the left.
        drawCircle(color = volt.copy(alpha = 0.22f), radius = headRadius * 1.6f, center = nearCenter)
        drawCircle(color = volt, radius = headRadius, center = nearCenter)
        drawCircle(color = stroke, radius = headRadius, center = nearCenter, style = Stroke(width = 2.5.dp.toPx()))
        val downLayout = measurer.measure("DOWN", labelStyle.copy(color = colors.inkOnVolt))
        val downPillWidth = downLayout.size.width + 16.dp.toPx()
        drawChip(
            measurer = measurer,
            text = "DOWN",
            style = labelStyle.copy(color = colors.inkOnVolt),
            center = Offset(
                nearCenter.x - headRadius - 7.dp.toPx() - downPillWidth / 2f,
                nearCenter.y,
            ),
            background = volt,
            border = null,
        )

        // Label under the floor line, aligned with the phone.
        val phoneLabel = measurer.measure("PHONE ON FLOOR", mutedLabelStyle)
        drawText(
            textLayoutResult = phoneLabel,
            topLeft = Offset(
                x = (phoneLeft + phoneWidth / 2f - phoneLabel.size.width / 2f)
                    .coerceIn(4.dp.toPx(), (w - phoneLabel.size.width - 4.dp.toPx()).coerceAtLeast(4.dp.toPx())),
                y = floorY + 6.dp.toPx(),
            ),
        )
    }
}

private fun DrawScope.drawChip(
    measurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    style: TextStyle,
    center: Offset,
    background: Color,
    border: Color?,
) {
    val layout = measurer.measure(text, style)
    val padH = 8.dp.toPx()
    val padV = 4.dp.toPx()
    val chipWidth = layout.size.width + padH * 2f
    val chipHeight = layout.size.height + padV * 2f
    val topLeft = Offset(center.x - chipWidth / 2f, center.y - chipHeight / 2f)
    val corner = CornerRadius(chipHeight / 2f, chipHeight / 2f)
    drawRoundRect(
        color = background,
        topLeft = topLeft,
        size = Size(chipWidth, chipHeight),
        cornerRadius = corner,
    )
    if (border != null) {
        drawRoundRect(
            color = border,
            topLeft = topLeft,
            size = Size(chipWidth, chipHeight),
            cornerRadius = corner,
            style = Stroke(width = 1.dp.toPx()),
        )
    }
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(topLeft.x + padH, topLeft.y + padV),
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
