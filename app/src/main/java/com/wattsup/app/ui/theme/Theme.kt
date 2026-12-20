package com.wattsup.app.ui.theme

import android.app.Activity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalWattsColors = staticCompositionLocalOf { LightColors }

/** Theme entry point and accessor: `WattsTheme(darkTheme = true) { ... }`, `WattsTheme.colors.ink`. */
object WattsTheme {
    val colors: WattsColors
        @Composable
        @ReadOnlyComposable
        get() = LocalWattsColors.current
}

@Composable
fun WattsTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    // Blend the palette inside one composition instead of crossfading two copies of the app:
    // a crossfade duplicated every screen (including the settings selector, whose outgoing and
    // incoming pills double-exposed). Initial composition starts at the target palette.
    val blend by animateFloatAsState(
        targetValue = if (darkTheme) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "themeBlend",
    )
    val colors = remember(blend) { lerpColors(LightColors, DarkColors, blend) }
    CompositionLocalProvider(
        LocalWattsColors provides colors,
        LocalContentColor provides colors.ink,
    ) {
        MaterialTheme(
            colorScheme = colors.toMaterialScheme(),
            typography = WattsMaterialTypography,
            content = content,
        )
    }
}

private fun lerpColors(from: WattsColors, to: WattsColors, fraction: Float): WattsColors {
    val t = fraction.coerceIn(0f, 1f)
    fun blend(a: Color, b: Color): Color = lerp(a, b, t)
    return WattsColors(
        isDark = t >= 0.5f,
        paper = blend(from.paper, to.paper),
        surface = blend(from.surface, to.surface),
        surfaceAlt = blend(from.surfaceAlt, to.surfaceAlt),
        ink = blend(from.ink, to.ink),
        onInk = blend(from.onInk, to.onInk),
        inkMuted = blend(from.inkMuted, to.inkMuted),
        inkFaint = blend(from.inkFaint, to.inkFaint),
        hairline = blend(from.hairline, to.hairline),
        volt = blend(from.volt, to.volt),
        inkOnVolt = blend(from.inkOnVolt, to.inkOnVolt),
        globalCard = blend(from.globalCard, to.globalCard),
        onGlobalCard = blend(from.onGlobalCard, to.onGlobalCard),
        onGlobalCardMuted = blend(from.onGlobalCardMuted, to.onGlobalCardMuted),
        danger = blend(from.danger, to.danger),
        scrim = blend(from.scrim, to.scrim),
    )
}

/**
 * Material slots are populated so framework-level components (Material 3 TimePicker) inherit the
 * WATTS up palette even though most UI is built from custom primitives.
 */
private fun WattsColors.toMaterialScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = ink,
        onPrimary = onInk,
        primaryContainer = ink,
        onPrimaryContainer = onInk,
        secondary = inkMuted,
        onSecondary = onInk,
        secondaryContainer = surfaceAlt,
        onSecondaryContainer = ink,
        tertiary = volt,
        onTertiary = inkOnVolt,
        tertiaryContainer = volt,
        onTertiaryContainer = inkOnVolt,
        background = paper,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = surfaceAlt,
        onSurfaceVariant = inkMuted,
        outline = inkFaint,
        outlineVariant = hairline,
        error = danger,
        onError = Color.White,
    )
}
