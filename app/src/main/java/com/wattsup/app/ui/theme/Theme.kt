package com.wattsup.app.ui.theme

import android.app.Activity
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
    val colors = if (darkTheme) DarkColors else LightColors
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

    // Material slots are populated so framework-level components (Material 3 TimePicker) inherit
    // the WATTS up palette even though most UI is built from custom primitives.
    val materialColors = if (darkTheme) {
        darkColorScheme(
            primary = colors.ink,
            onPrimary = colors.onInk,
            primaryContainer = colors.ink,
            onPrimaryContainer = colors.onInk,
            secondary = colors.inkMuted,
            onSecondary = colors.onInk,
            secondaryContainer = colors.surfaceAlt,
            onSecondaryContainer = colors.ink,
            tertiary = colors.volt,
            onTertiary = colors.inkOnVolt,
            tertiaryContainer = colors.volt,
            onTertiaryContainer = colors.inkOnVolt,
            background = colors.paper,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceAlt,
            onSurfaceVariant = colors.inkMuted,
            outline = colors.inkFaint,
            outlineVariant = colors.hairline,
            error = colors.danger,
            onError = colors.onInk,
        )
    } else {
        lightColorScheme(
            primary = colors.ink,
            onPrimary = colors.onInk,
            primaryContainer = colors.ink,
            onPrimaryContainer = colors.onInk,
            secondary = colors.inkMuted,
            onSecondary = colors.onInk,
            secondaryContainer = colors.surfaceAlt,
            onSecondaryContainer = colors.ink,
            tertiary = colors.volt,
            onTertiary = colors.inkOnVolt,
            tertiaryContainer = colors.volt,
            onTertiaryContainer = colors.inkOnVolt,
            background = colors.paper,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceAlt,
            onSurfaceVariant = colors.inkMuted,
            outline = colors.inkFaint,
            outlineVariant = colors.hairline,
            error = colors.danger,
            onError = Color.White,
        )
    }

    CompositionLocalProvider(
        LocalWattsColors provides colors,
        LocalContentColor provides colors.ink,
    ) {
        MaterialTheme(
            colorScheme = materialColors,
            typography = WattsMaterialTypography,
            content = content,
        )
    }
}
