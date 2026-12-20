package com.wattsup.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType

/**
 * Quiet branded launch screen shown while settings, workouts, freezes and the initial achievement
 * math load off the main thread. The app opens onto a fully populated Home (or Onboarding) so the
 * launch count-up animations never compete with startup work.
 */
@Composable
fun StartupLoadingScreen(modifier: Modifier = Modifier) {
    val colors = WattsTheme.colors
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
            Spacer(Modifier.height(16.dp))
            Text(
                text = "getting your progress ready",
                color = colors.inkMuted,
                style = WattsType.body.copy(fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.2.sp),
            )
        }
    }
}
