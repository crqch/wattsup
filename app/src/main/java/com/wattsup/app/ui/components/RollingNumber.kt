package com.wattsup.app.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.wattsup.app.util.formatCount
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Whole-number rolling counter.
 *
 * On first appearance the number counts up from zero; on every subsequent change it rolls
 * through the intermediate integer values between the current point and the new target. A single
 * eased float drives the displayed value, and adjacent integers slide vertically past one another
 * inside a clipped window (up when the value rises, down when it falls), with motion blur
 * proportional to velocity. This makes 0 -> 24 visibly pass through 1, 2, 3 ... 24 rather than
 * animating each digit reel independently.
 *
 * The formatted string (including commas and suffix letters from [formatter]) is measured with
 * tabular digits (`tnum`) and drawn centered in a width that covers the current roll's start and
 * target values, so proportional fonts such as Inter Tight do not jitter horizontally while
 * digits change. The final settled frame is the exact formatted target.
 *
 * Blur uses a hardware anisotropic [BlurEffect] (vertical radius scaled by pixel velocity) on
 * Android 12+; older releases fall back to a small directional trail drawn on the canvas. A
 * recomposition with an unchanged [value] never restarts the roll, and a value change mid-flight
 * continues from the currently displayed point.
 *
 * Semantics are replaced by one node exposing [contentDescription] or the final formatted value,
 * so screen readers never hear intermediate values or individual digit cells.
 */
@Composable
fun RollingNumber(
    value: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    durationMs: Int = 560,
    formatter: (Int) -> String = { formatCount(it) },
    contentDescription: String? = null,
) {
    // Continuous displayed count, in value units. It is only read in the draw/layer phases so
    // animation frames invalidate drawing without recomposing this composable.
    val animated = remember { Animatable(0f) }
    // Start of the current roll, used only to keep layout width stable during the animation.
    var rollStart by remember { mutableFloatStateOf(0f) }
    val targetFloat = value.toFloat()

    LaunchedEffect(value) {
        val from = animated.value
        val target = value.toFloat()
        rollStart = from
        if (durationMs <= 0 || abs(target - from) <= 0.001f) {
            animated.snapTo(target)
            rollStart = target
            return@LaunchedEffect
        }
        animated.animateTo(
            targetValue = target,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        )
        // Guarantee an exact, deterministic final frame even for large Int values converted to
        // Float during the animation.
        animated.snapTo(target)
        rollStart = target
    }

    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 64)

    // Tabular figures keep each digit the same advance width in proportional fonts (Inter Tight
    // ships the tnum feature). Unknown OpenType tags are ignored by fonts that lack it.
    val tabularStyle = remember(style) {
        val existing = style.fontFeatureSettings
        val features = when {
            existing.isNullOrBlank() -> "tnum"
            existing.contains("tnum") -> existing
            else -> "$existing, tnum"
        }
        style.copy(fontFeatureSettings = features)
    }

    val targetText = formatter(value)
    val rollStartInt = rollStart.roundToInt()
    val startText = formatter(rollStartInt)
    val targetLayout = measurer.measure(targetText, tabularStyle, softWrap = false, maxLines = 1)
    val startLayout = if (startText == targetText) {
        targetLayout
    } else {
        measurer.measure(startText, tabularStyle, softWrap = false, maxLines = 1)
    }

    // Stable width for this roll: include both ends plus common formatter width peaks near
    // powers of ten (e.g. compact "999.9K" is wider than both "0" and "1.2M").
    var stableWidthPx = max(targetLayout.size.width, startLayout.size.width).toFloat()
    val lo = min(rollStartInt, value).toLong()
    val hi = max(rollStartInt, value).toLong()
    var decade = 1L
    while (decade <= hi && decade <= 1_000_000_000L) {
        val below = decade - 1
        if (below in lo..hi) {
            val w = measurer.measure(
                formatter(below.toInt()),
                tabularStyle,
                softWrap = false,
                maxLines = 1,
            ).size.width
            if (w > stableWidthPx) stableWidthPx = w.toFloat()
        }
        if (decade in lo..hi) {
            val w = measurer.measure(
                formatter(decade.toInt()),
                tabularStyle,
                softWrap = false,
                maxLines = 1,
            ).size.width
            if (w > stableWidthPx) stableWidthPx = w.toFloat()
        }
        decade *= 10
    }
    val stableWidth = stableWidthPx.coerceAtLeast(1f)
    val boxHeightPx = max(targetLayout.size.height, startLayout.size.height)
        .toFloat()
        .coerceAtLeast(1f)
    val widthDp = with(density) { stableWidth.toDp() }
    val heightDp = with(density) { boxHeightPx.toDp() }

    val fontSizePx = with(density) {
        val size = if (style.fontSize == TextUnit.Unspecified) 14.sp else style.fontSize
        size.toPx()
    }
    // Cap the smear so fast multi-value rolls read as a vertical streak instead of disappearing.
    val maxBlurPx = min(boxHeightPx * 0.20f, fontSizePx * 0.14f).coerceAtLeast(1f)
    val useRenderEffect = remember { Build.VERSION.SDK_INT >= 31 }

    Box(
        modifier = modifier.clearAndSetSemantics {
            this.contentDescription = contentDescription ?: formatter(value)
        },
    ) {
        Canvas(
            modifier = Modifier
                .size(widthDp, heightDp)
                .then(
                    if (useRenderEffect) {
                        Modifier.graphicsLayer {
                            val displayed = animated.value
                            val rolling = displayed != targetFloat
                            val blur = if (rolling) {
                                motionBlurRadiusPx(animated.velocity, boxHeightPx, maxBlurPx)
                            } else {
                                0f
                            }
                            renderEffect = if (blur >= MIN_BLUR_PX) {
                                BlurEffect(
                                    max(0.1f, blur * 0.06f),
                                    blur,
                                    TileMode.Decal,
                                )
                            } else {
                                null
                            }
                            clip = rolling
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            val displayed = animated.value
            val settled = displayed == targetFloat
            if (settled) {
                // Exact target text: no fractional slide, no blur, fully deterministic frame.
                val left = (size.width - targetLayout.size.width) * 0.5f
                val top = (size.height - targetLayout.size.height) * 0.5f
                drawText(
                    textLayoutResult = targetLayout,
                    color = color,
                    topLeft = Offset(left, top),
                )
                return@Canvas
            }

            val velocity = animated.velocity
            val blurPx = motionBlurRadiusPx(velocity, boxHeightPx, maxBlurPx)
            val trailDirection = sign(velocity).let { if (it == 0f) 1f else it }

            clipRect(left = 0f, top = 0f, right = size.width, bottom = size.height) {
                if (!useRenderEffect && blurPx >= MIN_BLUR_PX) {
                    // API < 31 fallback: a short directional ghost trail approximates the blur.
                    val samples = 4
                    for (index in samples downTo 1) {
                        val t = index / samples.toFloat()
                        val alpha = 0.22f * (1f - t * 0.65f)
                        drawRollingFrame(
                            displayed = displayed,
                            pitchPx = boxHeightPx,
                            extraY = trailDirection * t * blurPx,
                            alpha = alpha,
                            measurer = measurer,
                            style = tabularStyle,
                            color = color,
                            formatter = formatter,
                        )
                    }
                }
                drawRollingFrame(
                    displayed = displayed,
                    pitchPx = boxHeightPx,
                    extraY = 0f,
                    alpha = 1f,
                    measurer = measurer,
                    style = tabularStyle,
                    color = color,
                    formatter = formatter,
                )
            }
        }
    }
}

private const val MIN_BLUR_PX = 0.5f
private const val MOTION_BLUR_EXPOSURE_SECONDS = 0.022f
private const val FRACTION_EPSILON = 0.0005f

private fun motionBlurRadiusPx(
    velocityUnitsPerSecond: Float,
    pitchPx: Float,
    maxBlurPx: Float,
): Float {
    if (velocityUnitsPerSecond == 0f) return 0f
    val speedPxPerSecond = abs(velocityUnitsPerSecond) * pitchPx
    return (speedPxPerSecond * MOTION_BLUR_EXPOSURE_SECONDS).coerceIn(0f, maxBlurPx)
}

private fun DrawScope.drawRollingFrame(
    displayed: Float,
    pitchPx: Float,
    extraY: Float,
    alpha: Float,
    measurer: TextMeasurer,
    style: TextStyle,
    color: Color,
    formatter: (Int) -> String,
) {
    val floored = floor(displayed)
    val low = floored.toInt()
    val frac = displayed - floored
    when {
        frac < FRACTION_EPSILON -> drawRollingValue(
            value = low,
            yOffset = extraY,
            alpha = alpha,
            measurer = measurer,
            style = style,
            color = color,
            formatter = formatter,
        )
        frac > 1f - FRACTION_EPSILON -> {
            val high = ceil(displayed).toInt()
            drawRollingValue(
                value = if (high != low) high else low,
                yOffset = extraY,
                alpha = alpha,
                measurer = measurer,
                style = style,
                color = color,
                formatter = formatter,
            )
        }
        else -> {
            val high = ceil(displayed).toInt()
            drawRollingValue(
                value = low,
                yOffset = extraY - frac * pitchPx,
                alpha = alpha,
                measurer = measurer,
                style = style,
                color = color,
                formatter = formatter,
            )
            if (high != low) {
                drawRollingValue(
                    value = high,
                    yOffset = extraY + (1f - frac) * pitchPx,
                    alpha = alpha,
                    measurer = measurer,
                    style = style,
                    color = color,
                    formatter = formatter,
                )
            }
        }
    }
}

private fun DrawScope.drawRollingValue(
    value: Int,
    yOffset: Float,
    alpha: Float,
    measurer: TextMeasurer,
    style: TextStyle,
    color: Color,
    formatter: (Int) -> String,
) {
    val layout = measurer.measure(
        formatter(value),
        style,
        softWrap = false,
        maxLines = 1,
    )
    val left = (size.width - layout.size.width) * 0.5f
    val top = (size.height - layout.size.height) * 0.5f + yOffset
    val drawColor = if (alpha >= 1f) color else color.copy(alpha = color.alpha * alpha)
    drawText(
        textLayoutResult = layout,
        color = drawColor,
        topLeft = Offset(left, top),
    )
}
