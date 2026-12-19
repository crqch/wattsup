package com.wattsup.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wattsup.app.util.formatCount
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Mechanical odometer-style number. Each digit sits in a fixed-width clipped window; when the
 * value changes, only digits whose glyph changes roll vertically (up for increases, down for
 * decreases) while the moving digits are blurred proportionally to their velocity. Commas and
 * suffix letters from [formatter] stay static beside the rolling digits.
 *
 * Every digit rolls one step, so a +1 rep increment rolls only the trailing digit(s) that changed,
 * including a 9 -> 0 carry, while a first-composition count-up rolls all digits from zero. Blur is
 * hardware accelerated on Android 12+ and silently skipped on older releases.
 *
 * Semantics are replaced by one clean content description (the full formatted target value, or
 * [contentDescription]) so screen readers never spell out individual digit windows.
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
    var previous by remember { mutableIntStateOf(0) }
    var target by remember { mutableIntStateOf(0) }
    var initialized by remember { mutableStateOf(false) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(value) {
        val startValue = if (!initialized) {
            0
        } else {
            (previous + (target - previous) * progress.value).roundToInt()
        }
        initialized = true
        previous = startValue
        target = value
        if (value == startValue) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        )
    }

    val p = progress.value
    val rolling = initialized && previous != target && p < 1f
    val up = target >= previous
    val newText = formatter(target)

    // For every character in the target string, its digit place counted from the right (0 = ones).
    // Commas, decimal points and suffix letters get -1 and are rendered statically.
    val digitPlaces = remember(newText) {
        var place = 0
        IntArray(newText.length).also { places ->
            for (index in newText.lastIndex downTo 0) {
                if (newText[index].isDigit()) {
                    places[index] = place
                    place += 1
                } else {
                    places[index] = -1
                }
            }
        }
    }
    val oldFormatted = remember(previous) { formatter(previous) }

    val measurer = rememberTextMeasurer()
    val cellStyle = remember(style) {
        style.copy(
            lineHeight = style.fontSize,
            lineHeightStyle = LineHeightStyle(
                LineHeightStyle.Alignment.Center,
                LineHeightStyle.Trim.None,
            ),
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            textAlign = TextAlign.Center,
        )
    }
    val metrics = remember(cellStyle) {
        val widths = ('0'..'9').map { digit -> measurer.measure(digit.toString(), cellStyle).size.width }
        val height = measurer.measure("0", cellStyle).size.height
        Pair(widths.maxOrNull() ?: 0, height)
    }
    val digitWidthPx = metrics.first
    val digitHeightPx = metrics.second
    val density = LocalDensity.current
    val digitWidth = with(density) { digitWidthPx.toDp() }
    val digitHeight = with(density) { digitHeightPx.toDp() }
    val maxBlur: Dp = (style.fontSize.value * 0.038f).coerceIn(0.6f, 5f).dp
    val blur = maxBlur * sin(p * PI).toFloat()

    Row(
        modifier = modifier.clearAndSetSemantics {
            this.contentDescription = contentDescription ?: formatter(value)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        newText.forEachIndexed { index, char ->
            if (char.isDigit()) {
                val place = digitPlaces.getOrElse(index) { -1 }
                val oldChar = digitAt(oldFormatted, place) ?: '0'
                RollingDigit(
                    oldDigit = oldChar,
                    newDigit = char,
                    rolling = rolling,
                    up = up,
                    progress = p,
                    digitWidth = digitWidth,
                    digitHeight = digitHeight,
                    heightPx = digitHeightPx.toFloat(),
                    style = cellStyle,
                    color = color,
                    blur = if (rolling && oldChar != char) blur else 0.dp,
                )
            } else {
                Text(
                    text = char.toString(),
                    style = cellStyle,
                    color = color,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun RollingDigit(
    oldDigit: Char,
    newDigit: Char,
    rolling: Boolean,
    up: Boolean,
    progress: Float,
    digitWidth: Dp,
    digitHeight: Dp,
    heightPx: Float,
    style: TextStyle,
    color: Color,
    blur: Dp,
) {
    Box(
        modifier = Modifier
            .width(digitWidth)
            .height(digitHeight)
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        if (!rolling || oldDigit == newDigit) {
            Text(
                text = newDigit.toString(),
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
            )
        } else {
            val offsetY = if (up) -progress * heightPx else (progress - 1f) * heightPx
            val topDigit = if (up) oldDigit else newDigit
            val bottomDigit = if (up) newDigit else oldDigit
            Column(
                modifier = Modifier
                    .offset { IntOffset(0, offsetY.roundToInt()) }
                    .then(if (blur > 0.05.dp) Modifier.blur(blur, BlurredEdgeTreatment.Unbounded) else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .width(digitWidth)
                        .height(digitHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = topDigit.toString(),
                        style = style,
                        color = color,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(digitWidth)
                        .height(digitHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = bottomDigit.toString(),
                        style = style,
                        color = color,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

private fun digitAt(text: String, placeFromRight: Int): Char? {
    if (placeFromRight < 0) return null
    var remaining = placeFromRight
    for (index in text.lastIndex downTo 0) {
        val char = text[index]
        if (char.isDigit()) {
            if (remaining == 0) return char
            remaining -= 1
        }
    }
    return null
}
