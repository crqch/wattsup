package com.wattsup.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.WattsTheme

/**
 * Branded launch screen: a single line `watts` wordmark whose up-arrow badge fills bottom-up with
 * neon while settings, workouts, freezes, dashboard, global cache and achievement math load.
 */
@Composable
fun StartupLoadingScreen(modifier: Modifier = Modifier) {
    val colors = WattsTheme.colors
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }
    val wordSize = 46.sp
    val badgeSize = (wordSize.value * 0.78f).dp
    val corner = (wordSize.value * 0.25f).dp
    val shape = RoundedCornerShape(corner)
    var badgeHeightPx by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        RadialGlow(
            modifier = Modifier.matchParentSize(),
            color = colors.volt,
            alpha = if (colors.isDark) 0.16f else 0.26f,
            centerXFraction = 0.5f,
            centerYFraction = 0.46f,
            radiusFraction = 0.72f,
        )
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "watts",
                color = colors.ink,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = wordSize,
                    lineHeight = wordSize * 1.02f,
                    letterSpacing = (-0.055f * wordSize.value).sp,
                ),
                maxLines = 1,
            )
            Spacer(Modifier.width((wordSize.value * 0.10f).dp))
            Box(
                modifier = Modifier
                    .size(badgeSize)
                    .clip(shape)
                    .background(colors.ink.copy(alpha = 0.09f))
                    .border(1.dp, colors.ink.copy(alpha = 0.16f), shape)
                    .onSizeChanged { badgeHeightPx = it.height.toFloat() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "up",
                    tint = colors.ink.copy(alpha = 0.45f),
                    modifier = Modifier.size(badgeSize * 0.76f),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            scaleY = progress.value.coerceIn(0f, 1f)
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .background(colors.volt),
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null,
                    tint = colors.inkOnVolt,
                    modifier = Modifier
                        .size(badgeSize * 0.76f)
                        .drawWithContent {
                            val fill = progress.value.coerceIn(0f, 1f)
                            val fillTopInBadge = badgeHeightPx * (1f - fill)
                            val iconTopInBadge = (badgeHeightPx - size.height) * 0.5f
                            val clipTop = (fillTopInBadge - iconTopInBadge).coerceIn(0f, size.height)
                            clipRect(left = 0f, top = clipTop, right = size.width, bottom = size.height) {
                                this@drawWithContent.drawContent()
                            }
                        },
                )
            }
        }
    }
}
