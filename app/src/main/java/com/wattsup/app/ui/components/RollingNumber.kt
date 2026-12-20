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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.Screen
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
 * While rolling, the clip window behaves like a vertical drum: each sliding number is anchored at
 * the moving seam between values, compressed and narrowed as its center moves toward the top or
 * bottom edge, and faded slightly at the extremes. A soft top/bottom shadow and centre highlight
 * sit over the window, and the whole rolling layer gets a subtle velocity-driven X tilt with
 * perspective camera distance. All of these depth cues are zero when settled, so the final frame
 * is the exact formatted target. This also makes 0 -> 24 read as a physical count-up rather than a
 * flat text swap.
 *
 * The formatted string (including commas and suffix letters from [formatter]) is measured with
 * tabular digits (`tnum`) and drawn centered in a width that covers the current roll's start and
 * target values, so proportional fonts such as Plus Jakarta Sans do not jitter horizontally while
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
    // Re-entering a screen (for example during predictive-back preview) should keep the number
    // at its last settled value instead of replaying the initial count-up from zero.
    val scope = LocalRollingNumberScope.current
    val identity = contentDescription ?: formatter(value)
    val initialValue = remember { cachedRollingValue(scope, identity) }
    // Continuous displayed count, in value units. It is only read in the draw/layer phases so
    // animation frames invalidate drawing without recomposing this composable.
    val animated = remember { Animatable(initialValue) }
    // Start of the current roll, used only to keep layout width stable during the animation.
    var rollStart by remember { mutableFloatStateOf(initialValue) }
    val targetFloat = value.toFloat()

    LaunchedEffect(value) {
        val from = animated.value
        val target = value.toFloat()
        rollStart = from
        if (durationMs <= 0 || abs(target - from) <= 0.001f) {
            animated.snapTo(target)
            rollStart = target
            cacheRollingValue(scope, identity, target)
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
        cacheRollingValue(scope, identity, target)
    }

    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 64)

    // Tabular figures keep each digit the same advance width in proportional fonts (Plus Jakarta Sans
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
    val blurCache = remember { RollingBlurCache() }
    val cameraDistancePx = CAMERA_DISTANCE_DP * density.density

    Box(
        modifier = modifier.clearAndSetSemantics {
            this.contentDescription = contentDescription ?: formatter(value)
        },
    ) {
        // Static layer: unchanged characters stay crisp and never move or blur while neighbours
        // roll. Settled frames draw the exact formatted target here.
        Canvas(
            modifier = Modifier.size(widthDp, heightDp),
        ) {
            val displayed = animated.value
            drawStaticTextFrame(
                displayed = displayed,
                settled = displayed == targetFloat,
                targetLayout = targetLayout,
                measurer = measurer,
                style = tabularStyle,
                color = color,
                formatter = formatter,
            )
        }
        // Rolling layer: only characters that differ between adjacent whole values animate.
        Canvas(
            modifier = Modifier
                .size(widthDp, heightDp)
                .graphicsLayer {
                    val displayed = animated.value
                    val rolling = displayed != targetFloat && fractionalChange(displayed) != null
                    if (rolling) {
                        val velocity = animated.velocity
                        val blur = motionBlurRadiusPx(velocity, boxHeightPx, maxBlurPx)
                        if (useRenderEffect) {
                            renderEffect = blurCache.effectFor(blur)
                        }
                        val depth = rollDepthAmount(blur, maxBlurPx)
                        val direction = rollDirection(velocity, targetFloat - displayed)
                        rotationX = direction * MAX_ROLL_TILT_DEGREES * depth
                        cameraDistance = cameraDistancePx
                        clip = true
                    } else {
                        renderEffect = null
                        rotationX = 0f
                        clip = false
                    }
                },
        ) {
            val displayed = animated.value
            val change = fractionalChange(displayed) ?: return@Canvas
            val lowText = formatter(change.low)
            val highText = formatter(change.high)
            if (lowText == highText) return@Canvas
            val velocity = animated.velocity
            val blurPx = motionBlurRadiusPx(velocity, boxHeightPx, maxBlurPx)
            val depth = rollDepthAmount(blurPx, maxBlurPx)
            val trailDirection = sign(velocity).let { if (it == 0f) 1f else it }
            val diff = rollingTextDiff(lowText, highText)
            if (diff.sameLength) {
                val lowLayout = measurer.measure(lowText, tabularStyle, softWrap = false, maxLines = 1)
                val highLayout = measurer.measure(highText, tabularStyle, softWrap = false, maxLines = 1)
                val layoutLeft = (size.width - lowLayout.size.width) * 0.5f
                val middle = rollingMiddleBounds(lowLayout, diff)
                val regionLeft = (layoutLeft + middle.start).coerceIn(0f, size.width)
                val regionRight = (layoutLeft + middle.endInclusive).coerceIn(regionLeft, size.width)
                if (regionRight <= regionLeft) return@Canvas
                clipRect(left = regionLeft, top = 0f, right = regionRight, bottom = size.height) {
                    if (!useRenderEffect && blurPx >= MIN_BLUR_PX) {
                        val samples = 4
                        for (index in samples downTo 1) {
                            val t = index / samples.toFloat()
                            val alpha = 0.22f * (1f - t * 0.65f)
                            drawSelectiveRollingFrame(
                                displayed = displayed,
                                lowLayout = lowLayout,
                                highLayout = highLayout,
                                pitchPx = boxHeightPx,
                                extraY = trailDirection * t * blurPx,
                                alpha = alpha,
                                color = color,
                            )
                        }
                    }
                    drawSelectiveRollingFrame(
                        displayed = displayed,
                        lowLayout = lowLayout,
                        highLayout = highLayout,
                        pitchPx = boxHeightPx,
                        extraY = 0f,
                        alpha = 1f,
                        color = color,
                    )
                    drawDrumShading(depth)
                }
            } else {
                clipRect(left = 0f, top = 0f, right = size.width, bottom = size.height) {
                    if (!useRenderEffect && blurPx >= MIN_BLUR_PX) {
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
                    drawDrumShading(depth)
                }
            }
        }
    }
}

/** Rolling-number cache scope for the currently composed navigation entry. */
val LocalRollingNumberScope = staticCompositionLocalOf { "app" }

/** Stable cache scope name for a navigation destination. */
fun screenRollingScope(screen: Screen): String = when (screen) {
    Screen.Onboarding -> "onboarding"
    Screen.Home -> "home"
    Screen.Workout -> "workout"
    is Screen.Summary -> "summary:${screen.workoutId}"
    is Screen.History -> "history"
    is Screen.HistoryDetail -> "detail:${screen.workoutId}"
    Screen.Settings -> "settings"
}

// Small bounded session memory of settled RollingNumber values keyed by navigation scope and
// accessible/formatted identity. Re-entering the same live navigation entry (including through a
// predictive-back preview) reads from it so count-up animations do not restart from zero. Entries
// are cleared when their navigation entry is popped or freshly pushed.
private val rollingValueMemory = object : LinkedHashMap<String, Float>(64, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Float>?): Boolean =
        size > 256
}

object RollingNumberSession {
    fun clearScope(scope: String) {
        val prefix = "$scope\u0000"
        synchronized(rollingValueMemory) {
            rollingValueMemory.keys.removeAll { it.startsWith(prefix) }
        }
    }
}

private fun rollingMemoryKey(scope: String, identity: String): String = "$scope\u0000$identity"

private fun cachedRollingValue(scope: String, identity: String): Float =
    synchronized(rollingValueMemory) { rollingValueMemory[rollingMemoryKey(scope, identity)] } ?: 0f

private fun cacheRollingValue(scope: String, identity: String, value: Float) {
    synchronized(rollingValueMemory) {
        rollingValueMemory[rollingMemoryKey(scope, identity)] = value
    }
}

private const val MIN_BLUR_PX = 0.5f
private const val BLUR_QUANTUM_PX = 0.75f
private const val MOTION_BLUR_EXPOSURE_SECONDS = 0.022f

/** Reuses horizontal BlurEffect instances across rolling frames instead of allocating per frame. */
private class RollingBlurCache {
    private var radius = -1f
    private var effect: BlurEffect? = null

    fun effectFor(blurPx: Float): BlurEffect? {
        if (blurPx < MIN_BLUR_PX) {
            radius = -1f
            effect = null
            return null
        }
        val quantized = (kotlin.math.round(blurPx / BLUR_QUANTUM_PX) * BLUR_QUANTUM_PX)
            .coerceAtLeast(MIN_BLUR_PX)
        if (quantized != radius) {
            radius = quantized
            effect = BlurEffect(max(0.1f, quantized * 0.06f), quantized, TileMode.Decal)
        }
        return effect
    }
}
private const val FRACTION_EPSILON = 0.0005f

// Vertical-drum depth tuning. Frames are anchored at the seam between adjacent values so the
// two sliding numbers stay seamlessly joined while each is compressed and narrowed toward the
// top or bottom edge of the window.
private const val DEPTH_VERTICAL_SQUASH = 0.42f
private const val DEPTH_HORIZONTAL_SQUASH = 0.14f
private const val DEPTH_EDGE_FADE = 0.42f
private const val MAX_ROLL_TILT_DEGREES = 4.5f
private const val CAMERA_DISTANCE_DP = 36f
private const val SHADOW_EDGE_ALPHA = 0.24f
private const val SHADOW_MID_ALPHA = 0.09f
private const val HIGHLIGHT_CENTRE_ALPHA = 0.075f

internal fun motionBlurRadiusPx(
    velocityUnitsPerSecond: Float,
    pitchPx: Float,
    maxBlurPx: Float,
): Float {
    if (velocityUnitsPerSecond == 0f) return 0f
    val speedPxPerSecond = abs(velocityUnitsPerSecond) * pitchPx
    return (speedPxPerSecond * MOTION_BLUR_EXPOSURE_SECONDS).coerceIn(0f, maxBlurPx)
}

/**
 * Maps normalized motion speed (blur radius relative to its cap) to a 0..1 depth cue intensity.
 * It is zero at rest so shading and tilt ease in with the roll and vanish for the exact settled
 * frame.
 */
internal fun rollDepthAmount(blurPx: Float, maxBlurPx: Float): Float {
    if (blurPx <= 0f || maxBlurPx <= 0f) return 0f
    val fraction = (blurPx / maxBlurPx).coerceIn(0f, 1f)
    return (fraction / (0.35f + 0.65f * fraction)).coerceIn(0f, 1f)
}

internal fun rollDirection(velocity: Float, remainingDelta: Float): Float = when {
    abs(velocity) > 0.001f -> sign(velocity)
    remainingDelta != 0f -> sign(remainingDelta)
    else -> 0f
}

private fun clampPitchOffset(pitchOffset: Float): Float = pitchOffset.coerceIn(-1f, 1f)

/** Vertical foreshortening for a value centered [pitchOffset] line-heights from the window centre. */
internal fun perspectiveScaleY(pitchOffset: Float): Float {
    val p = clampPitchOffset(pitchOffset)
    return 1f - DEPTH_VERTICAL_SQUASH * p * p
}

/** Subtle horizontal narrowing that reinforces the receding edge of the drum. */
internal fun perspectiveScaleX(pitchOffset: Float): Float {
    val p = clampPitchOffset(pitchOffset)
    return 1f - DEPTH_HORIZONTAL_SQUASH * p * p
}

/** Edge fade for a value centered [pitchOffset] line-heights from the window centre. */
internal fun edgeFadeAlpha(pitchOffset: Float): Float {
    val p = clampPitchOffset(pitchOffset)
    return 1f - DEPTH_EDGE_FADE * p * p
}

internal data class RollingTextDiff(
    val sameLength: Boolean,
    val prefix: String,
    val lowMiddle: String,
    val highMiddle: String,
    val suffix: String,
)

/**
 * Splits two formatted strings into unchanged prefix/suffix and the middle that actually changes.
 * Equal-length strings keep overlapping characters locked in place so only changing digits roll;
 * length changes fall back to rolling the whole string.
 */
internal fun rollingTextDiff(from: String, to: String): RollingTextDiff {
    if (from.length != to.length) {
        return RollingTextDiff(
            sameLength = false,
            prefix = "",
            lowMiddle = from,
            highMiddle = to,
            suffix = "",
        )
    }
    var prefixLength = 0
    while (prefixLength < from.length && from[prefixLength] == to[prefixLength]) {
        prefixLength++
    }
    var suffixLength = 0
    while (
        suffixLength < from.length - prefixLength &&
        from[from.length - 1 - suffixLength] == to[to.length - 1 - suffixLength]
    ) {
        suffixLength++
    }
    return RollingTextDiff(
        sameLength = true,
        prefix = from.substring(0, prefixLength),
        lowMiddle = from.substring(prefixLength, from.length - suffixLength),
        highMiddle = to.substring(prefixLength, to.length - suffixLength),
        suffix = if (suffixLength > 0) from.substring(from.length - suffixLength) else "",
    )
}

private data class FractionalChange(
    val low: Int,
    val high: Int,
    val frac: Float,
)

private fun fractionalChange(displayed: Float): FractionalChange? {
    if (!displayed.isFinite()) return null
    val floored = floor(displayed)
    val frac = displayed - floored
    if (frac < FRACTION_EPSILON || frac > 1f - FRACTION_EPSILON) return null
    val low = floored.toInt()
    val high = ceil(displayed).toInt()
    if (high == low) return null
    return FractionalChange(low = low, high = high, frac = frac)
}

private data class ClipRange(val start: Float, val endInclusive: Float)

/**
 * Horizontal bounds of the characters that change, measured from the full text layout so the
 * spacing between static and rolling glyphs stays identical to the settled string.
 */
private fun rollingMiddleBounds(layout: TextLayoutResult, diff: RollingTextDiff): ClipRange {
    val startOffset = diff.prefix.length
    val endOffset = (startOffset + diff.lowMiddle.length).coerceAtMost(diff.prefix.length + diff.lowMiddle.length)
    val startX = layout.getHorizontalPosition(startOffset, usePrimaryDirection = true)
    val endX = layout.getHorizontalPosition(endOffset, usePrimaryDirection = true)
    if (endX > startX) return ClipRange(startX, endX)
    val fallbackStart = layout.getBoundingBox(startOffset).left
    val fallbackEnd = layout.getBoundingBox((endOffset - 1).coerceAtLeast(startOffset)).right
    return ClipRange(fallbackStart, fallbackEnd)
}

private fun DrawScope.drawFullLayout(layout: TextLayoutResult, color: Color) {
    drawText(
        textLayoutResult = layout,
        color = color,
        topLeft = Offset(
            x = (size.width - layout.size.width) * 0.5f,
            y = (size.height - layout.size.height) * 0.5f,
        ),
    )
}

private fun DrawScope.drawStaticTextFrame(
    displayed: Float,
    settled: Boolean,
    targetLayout: TextLayoutResult,
    measurer: TextMeasurer,
    style: TextStyle,
    color: Color,
    formatter: (Int) -> String,
) {
    if (settled) {
        drawFullLayout(targetLayout, color)
        return
    }
    val floored = floor(displayed)
    val frac = displayed - floored
    val low = floored.toInt()
    val high = ceil(displayed).toInt()
    if (frac < FRACTION_EPSILON) {
        drawFullLayout(measurer.measure(formatter(low), style, softWrap = false, maxLines = 1), color)
        return
    }
    if (frac > 1f - FRACTION_EPSILON) {
        val shown = if (high != low) high else low
        drawFullLayout(measurer.measure(formatter(shown), style, softWrap = false, maxLines = 1), color)
        return
    }
    if (high == low) {
        drawFullLayout(measurer.measure(formatter(low), style, softWrap = false, maxLines = 1), color)
        return
    }
    val lowText = formatter(low)
    val highText = formatter(high)
    if (lowText == highText) {
        drawFullLayout(measurer.measure(lowText, style, softWrap = false, maxLines = 1), color)
        return
    }
    val diff = rollingTextDiff(lowText, highText)
    if (!diff.sameLength) {
        // The rolling layer draws the full string while its length/width changes.
        return
    }
    // Draw unchanged prefix and suffix from the full layout so glyph advances, kerning and
    // letter spacing around the rolling characters are preserved exactly.
    val layout = measurer.measure(lowText, style, softWrap = false, maxLines = 1)
    val layoutLeft = (size.width - layout.size.width) * 0.5f
    val middle = rollingMiddleBounds(layout, diff)
    val clipLeft = (layoutLeft + middle.start).coerceIn(0f, size.width)
    val clipRight = (layoutLeft + middle.endInclusive).coerceIn(clipLeft, size.width)
    if (clipLeft > 0f) {
        clipRect(left = 0f, top = 0f, right = clipLeft, bottom = size.height) {
            drawFullLayout(layout, color)
        }
    }
    if (clipRight < size.width) {
        clipRect(left = clipRight, top = 0f, right = size.width, bottom = size.height) {
            drawFullLayout(layout, color)
        }
    }
}

private fun DrawScope.drawSelectiveRollingFrame(
    displayed: Float,
    lowLayout: TextLayoutResult,
    highLayout: TextLayoutResult,
    pitchPx: Float,
    extraY: Float,
    alpha: Float,
    color: Color,
) {
    val change = fractionalChange(displayed) ?: return
    val windowCenterY = size.height * 0.5f
    val pivotX = size.width * 0.5f
    fun drawLayout(
        layout: TextLayoutResult,
        centerY: Float,
        pitchOffset: Float,
        frameAlpha: Float,
    ) {
        val combined = frameAlpha * edgeFadeAlpha(pitchOffset)
        if (combined <= 0.001f) return
        val drawColor = if (combined >= 1f) color else color.copy(alpha = color.alpha * combined)
        val scaleY = perspectiveScaleY(pitchOffset)
        val left = (size.width - layout.size.width) * 0.5f
        val top = centerY - layout.size.height * 0.5f
        if (scaleY == 1f) {
            drawText(layout, drawColor, topLeft = Offset(left, top))
        } else {
            // No horizontal scaling here: keeping X untouched preserves the exact gap between
            // the moving digit and its static neighbours.
            scale(scaleX = 1f, scaleY = scaleY, pivot = Offset(pivotX, centerY)) {
                drawText(layout, drawColor, topLeft = Offset(left, top))
            }
        }
    }
    val seamY = windowCenterY + extraY + (0.5f - change.frac) * pitchPx
    val lowOffset = -change.frac + extraY / pitchPx
    val lowScaleY = perspectiveScaleY(lowOffset)
    drawLayout(
        layout = lowLayout,
        centerY = seamY - 0.5f * pitchPx * lowScaleY,
        pitchOffset = lowOffset,
        frameAlpha = alpha,
    )
    val highOffset = (1f - change.frac) + extraY / pitchPx
    val highScaleY = perspectiveScaleY(highOffset)
    drawLayout(
        layout = highLayout,
        centerY = seamY + 0.5f * pitchPx * highScaleY,
        pitchOffset = highOffset,
        frameAlpha = alpha,
    )
}

private fun DrawScope.drawDrumShading(strength: Float) {
    if (strength <= 0.001f) return
    val edgeAlpha = SHADOW_EDGE_ALPHA * strength
    val midAlpha = SHADOW_MID_ALPHA * strength
    val highlightAlpha = HIGHLIGHT_CENTRE_ALPHA * strength
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color.Black.copy(alpha = edgeAlpha),
            0.20f to Color.Black.copy(alpha = midAlpha),
            0.42f to Color.Transparent,
            0.50f to Color.White.copy(alpha = highlightAlpha),
            0.58f to Color.Transparent,
            0.80f to Color.Black.copy(alpha = midAlpha),
            1f to Color.Black.copy(alpha = edgeAlpha),
            startY = 0f,
            endY = size.height,
        ),
    )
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
    val centerX = size.width * 0.5f
    val windowCenterY = size.height * 0.5f
    when {
        frac < FRACTION_EPSILON -> drawRollingValue(
            value = low,
            centerX = centerX,
            centerY = windowCenterY + extraY,
            pitchOffset = extraY / pitchPx,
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
                centerX = centerX,
                centerY = windowCenterY + extraY,
                pitchOffset = extraY / pitchPx,
                alpha = alpha,
                measurer = measurer,
                style = style,
                color = color,
                formatter = formatter,
            )
        }
        else -> {
            val high = ceil(displayed).toInt()
            val seamY = windowCenterY + extraY + (0.5f - frac) * pitchPx
            val lowOffset = -frac + extraY / pitchPx
            val lowScaleY = perspectiveScaleY(lowOffset)
            val lowScaleX = perspectiveScaleX(lowOffset)
            drawRollingValue(
                value = low,
                centerX = centerX,
                centerY = seamY - 0.5f * pitchPx * lowScaleY,
                pitchOffset = lowOffset,
                scaleX = lowScaleX,
                scaleY = lowScaleY,
                alpha = alpha,
                measurer = measurer,
                style = style,
                color = color,
                formatter = formatter,
            )
            if (high != low) {
                val highOffset = (1f - frac) + extraY / pitchPx
                val highScaleY = perspectiveScaleY(highOffset)
                val highScaleX = perspectiveScaleX(highOffset)
                drawRollingValue(
                    value = high,
                    centerX = centerX,
                    centerY = seamY + 0.5f * pitchPx * highScaleY,
                    pitchOffset = highOffset,
                    scaleX = highScaleX,
                    scaleY = highScaleY,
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
    centerX: Float,
    centerY: Float,
    pitchOffset: Float,
    alpha: Float,
    measurer: TextMeasurer,
    style: TextStyle,
    color: Color,
    formatter: (Int) -> String,
    scaleX: Float = 1f,
    scaleY: Float = 1f,
) {
    val layout = measurer.measure(
        formatter(value),
        style,
        softWrap = false,
        maxLines = 1,
    )
    val frameAlpha = alpha * edgeFadeAlpha(pitchOffset)
    if (frameAlpha <= 0.001f) return
    val drawColor = if (frameAlpha >= 1f) color else color.copy(alpha = color.alpha * frameAlpha)
    val left = centerX - layout.size.width * 0.5f
    val top = centerY - layout.size.height * 0.5f
    if (scaleX == 1f && scaleY == 1f) {
        drawText(
            textLayoutResult = layout,
            color = drawColor,
            topLeft = Offset(left, top),
        )
    } else {
        scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset(centerX, centerY)) {
            drawText(
                textLayoutResult = layout,
                color = drawColor,
                topLeft = Offset(left, top),
            )
        }
    }
}
