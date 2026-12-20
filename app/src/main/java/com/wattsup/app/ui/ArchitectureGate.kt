package com.wattsup.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.MainViewModel
import com.wattsup.app.domain.ApkArchitecture
import com.wattsup.app.domain.ArchitectureReport
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val ARCHITECTURE_PREFS = "wattsup_architecture_gate"
private const val KEY_CHECKED_UPDATE_TIME = "checked_update_time"
private const val KEY_COMPATIBLE = "compatible"

/**
 * Checks the installed APK's packaged ABIs against the device once per install. Compatible
 * builds are cached by package update time so later launches render [WattsApp] on the first frame
 * without a blank paper flash or ZIP scan. Mismatched builds get a clear explanation and a link
 * to the releases page instead of crashing later when native code loads.
 */
@Composable
fun ArchitectureGate(viewModel: MainViewModel) {
    val context = LocalContext.current
    val updateTime = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        }.getOrDefault(0L)
    }
    var report by remember(context, updateTime) {
        val prefs = context.getSharedPreferences(ARCHITECTURE_PREFS, Context.MODE_PRIVATE)
        val cachedCompatible = prefs.getLong(KEY_CHECKED_UPDATE_TIME, -1L) == updateTime &&
            prefs.getBoolean(KEY_COMPATIBLE, false)
        mutableStateOf(
            if (cachedCompatible) {
                ArchitectureReport(
                    deviceAbis = Build.SUPPORTED_ABIS.toList(),
                    apkAbis = emptyList(),
                )
            } else {
                null
            },
        )
    }
    LaunchedEffect(context, updateTime) {
        if (report != null) return@LaunchedEffect
        val inspected = withContext(Dispatchers.IO) {
            ApkArchitecture.inspect(
                sourceDir = context.applicationInfo.sourceDir,
                deviceAbis = Build.SUPPORTED_ABIS.toList(),
            )
        }
        if (inspected.compatible) {
            context.getSharedPreferences(ARCHITECTURE_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_CHECKED_UPDATE_TIME, updateTime)
                .putBoolean(KEY_COMPATIBLE, true)
                .apply()
        }
        report = inspected
    }

    when (val current = report) {
        null -> {
            WattsTheme(darkTheme = isSystemInDarkTheme()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(WattsTheme.colors.paper),
                )
            }
        }

        else -> if (current.compatible) {
            WattsApp(viewModel)
        } else {
            WattsTheme(darkTheme = isSystemInDarkTheme()) {
                WrongArchitectureScreen(
                    report = current,
                    onOpenReleases = { openReleases(context) },
                )
            }
        }
    }
}

/**
 * Blocking, explanatory fallback for an APK whose native libraries do not match the device ABIs.
 * Shows both lists plainly so a user can tell which build they downloaded and which one to grab.
 */
@Composable
fun WrongArchitectureScreen(
    report: ArchitectureReport,
    onOpenReleases: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WattsTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        RadialGlow(
            modifier = Modifier.matchParentSize(),
            color = colors.volt,
            alpha = if (colors.isDark) 0.20f else 0.34f,
            centerXFraction = 0.94f,
            centerYFraction = 0.0f,
            radiusFraction = 0.9f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            MicroLabel(text = "WRONG BUILD")
            Spacer(Modifier.height(12.dp))
            Text(
                text = "this APK doesn't fit your phone.",
                color = colors.ink,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = 38.sp,
                    lineHeight = 40.sp,
                    letterSpacing = (-1.7).sp,
                ),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "android normally blocks installs like this. if it opened anyway, its native code can't run here, so camera counting would be unavailable.",
                color = colors.inkMuted,
                style = WattsType.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
            )
            Spacer(Modifier.height(22.dp))
            AbiCard(
                label = "THIS BUILD",
                value = report.apkAbis.joinToString(" · ").ifEmpty { "no native libraries" },
            )
            Spacer(Modifier.height(10.dp))
            AbiCard(
                label = "YOUR PHONE",
                value = report.deviceAbis.joinToString(" · ").ifEmpty { "unknown" },
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = "download the unified build, or the build that matches your phone's processor, from the releases page.",
                color = colors.inkMuted,
                style = WattsType.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
            )
            Spacer(Modifier.height(20.dp))
            PillButton(
                text = "open releases",
                onClick = onOpenReleases,
                modifier = Modifier.fillMaxWidth(),
                height = 56.dp,
            )
        }
    }
}

@Composable
private fun AbiCard(label: String, value: String) {
    val colors = WattsTheme.colors
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface, shape)
            .border(1.dp, colors.hairline, shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        MicroLabel(text = label)
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            color = colors.ink,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                letterSpacing = 0.2.sp,
            ),
        )
    }
}

private const val RELEASES_URL = "https://github.com/crqch/wattsup/releases"

private fun openReleases(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_URL)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
