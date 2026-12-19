package com.wattsup.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class WattsColors(
    val isDark: Boolean,
    val paper: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val ink: Color,
    val onInk: Color,
    val inkMuted: Color,
    val inkFaint: Color,
    val hairline: Color,
    val volt: Color,
    val inkOnVolt: Color,
    val globalCard: Color,
    val onGlobalCard: Color,
    val onGlobalCardMuted: Color,
    val danger: Color,
    val scrim: Color,
)

val LightColors = WattsColors(
    isDark = false,
    paper = Color(0xFFF4F3EE),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFECEBE4),
    ink = Color(0xFF0C0D0B),
    onInk = Color(0xFFF9F9F5),
    inkMuted = Color(0xFF71746B),
    inkFaint = Color(0xFFAAA9A0),
    hairline = Color(0xFFE2E0D7),
    volt = Color(0xFFC9F23C),
    inkOnVolt = Color(0xFF0C0D0B),
    globalCard = Color(0xFF0C0D0B),
    onGlobalCard = Color(0xFFF9F9F5),
    onGlobalCardMuted = Color(0xFF9DA096),
    danger = Color(0xFFD84632),
    scrim = Color(0xFF0C0D0B),
)

val DarkColors = WattsColors(
    isDark = true,
    // Slightly lifted charcoal paper so the inverse rounded panel reads clearly over black.
    paper = Color(0xFF131611),
    surface = Color(0xFF1C2019),
    surfaceAlt = Color(0xFF252A21),
    ink = Color(0xFFF4F6EE),
    onInk = Color(0xFF0C0D0B),
    inkMuted = Color(0xFFA0A599),
    inkFaint = Color(0xFF6B7065),
    hairline = Color(0xFF30362C),
    volt = Color(0xFFCEFB40),
    inkOnVolt = Color(0xFF0C0D0B),
    globalCard = Color(0xFFCEFB40),
    onGlobalCard = Color(0xFF0C0D0B),
    onGlobalCardMuted = Color(0xFF4F5B1C),
    danger = Color(0xFFF26B58),
    scrim = Color(0xFF000000),
)

// The active-workout surface is always dark, independent of the app theme.
val WorkoutBg = Color(0xFF080907)

// Pure black lower field revealed behind inverse bottom-radius panels on Home and Settings.
val FieldBlack = Color(0xFF000000)
val WorkoutDock = Color(0xFF141612)
val WorkoutText = Color(0xFFF7F8F2)
val WorkoutMuted = Color(0xFF9CA093)
val WorkoutFaint = Color(0xFF5E6259)
val WorkoutVolt = Color(0xFFCEFB40)
val WorkoutDanger = Color(0xFFFF5B49)
val WorkoutGlass = Color(0x1FFFFFFF)
val WorkoutGlassBorder = Color(0x24FFFFFF)
