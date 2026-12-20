package com.wattsup.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType

/**
 * Quiet branded launch screen shown while settings, workouts, freezes, dashboard, global cache
 * and the initial achievement math load off the main thread, with a minimum dwell so it is
 * actually visible on fast devices. The app opens onto a fully populated Home/Onboarding.
 */
@Composable
fun StartupLoadingScreen(modifier: Modifier = Modifier) {
    val colors = WattsTheme.colors
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
    }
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
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WattsWordmark(fontSize = 46.sp)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "getting your progress ready",
                color = colors.inkMuted,
                style = WattsType.body.copy(fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.2.sp),
            )
            Spacer(Modifier.height(22.dp))
            Box(
                modifier = Modifier
                    .width(112.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(colors.surfaceAlt),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(112.dp)
                        .graphicsLayer {
                            scaleX = progress.value
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .clip(RoundedCornerShape(percent = 50))
                        .background(if (colors.isDark) colors.volt else colors.ink),
                )
            }
        }
    }
}
