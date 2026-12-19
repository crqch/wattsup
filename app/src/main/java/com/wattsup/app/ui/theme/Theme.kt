package com.wattsup.app.ui.theme

import android.app.Activity
import androidx.compose.animation.Crossfade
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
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

    // The whole app crossfades between palettes when the theme setting changes. Each layer gets
    // its own colors and content locals, so both the outgoing and incoming screens stay legible
    // mid-transition; initial composition renders a single layer with no animation.
    Crossfade(
        targetState = darkTheme,
        animationSpec = tween(durationMillis = 300),
        label = "themeCrossfade",
    ) { dark ->
        val colors = if (dark) DarkColors else LightColors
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
