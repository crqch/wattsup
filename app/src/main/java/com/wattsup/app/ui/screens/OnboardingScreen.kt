package com.wattsup.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.BuildConfig
import com.wattsup.app.domain.ProfileDefaults
import com.wattsup.app.ui.components.CircleIconButton
import com.wattsup.app.ui.components.FaceDistanceArt
import com.wattsup.app.ui.components.GlobeLockArt
import com.wattsup.app.ui.components.ManualCountArt
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.components.WattsWordmark
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType

private val OnboardingTitleStyle = TextStyle(
    fontFamily = InterTight,
    fontWeight = FontWeight.Black,
    fontSize = 40.sp,
    lineHeight = 41.sp,
    letterSpacing = (-1.8).sp,
)

/**
 * Four-step first-run flow: welcome, how counting works, the explicit opt-in choice for the
 * global counter, and an optional profile name/avatar. The picker starts with no selection so
 * joining is always a deliberate choice.
 */
@Composable
fun OnboardingScreen(
    onComplete: (optIn: Boolean, name: String, avatar: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WattsTheme.colors
    var page by rememberSaveable { mutableIntStateOf(0) }
    // null = nothing selected yet, true = join, false = keep it local.
    var selection by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var profileName by rememberSaveable { mutableStateOf("") }
    var profileAvatar by rememberSaveable { mutableStateOf<String?>(null) }
    var submitting by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = page > 0) { page -= 1 }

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
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (page > 0) {
                    CircleIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "back",
                        onClick = { page -= 1 },
                    )
                } else {
                    Spacer(Modifier.size(46.dp))
                }
                MicroLabel(text = "0${page + 1} / 04")
            }

            AnimatedContent(
                targetState = page,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(280)) { width -> if (forward) width / 3 else -width / 3 } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(220)) { width -> if (forward) -width / 4 else width / 4 } + fadeOut(tween(150))) using
                        SizeTransform(clip = false)
                },
                label = "onboardingPage",
            ) { currentPage ->
                when (currentPage) {
                    0 -> WelcomePage(onNext = { page = 1 })
                    1 -> CountingPage(onNext = { page = 2 })
                    2 -> OptInPage(
                        selection = selection,
                        submitting = submitting,
                        onSelect = { selection = it },
                        onComplete = {
                            if (selection != null && !submitting) page = 3
                        },
                    )
                    else -> ProfileSetupPage(
                        name = profileName,
                        avatar = profileAvatar,
                        submitting = submitting,
                        onNameChange = { profileName = it.take(ProfileDefaults.MAX_NAME_LENGTH) },
                        onAvatarSelect = { profileAvatar = it },
                        onSkip = {
                            if (!submitting) {
                                submitting = true
                                onComplete(selection ?: false, "", "")
                            }
                        },
                        onComplete = {
                            if (!submitting) {
                                submitting = true
                                onComplete(selection ?: false, profileName, profileAvatar.orEmpty())
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomePage(onNext: () -> Unit) {
    val colors = WattsTheme.colors
    val cameraEnabled = BuildConfig.CAMERA_COUNTING
    PageScaffold(
        ctaText = "let's go",
        ctaEnabled = true,
        onCta = onNext,
    ) {
        Spacer(Modifier.height(150.dp))
        Text(
            text = "welcome to",
            color = colors.ink,
            style = OnboardingTitleStyle,
        )
        Spacer(Modifier.height(2.dp))
        WattsWordmark(fontSize = 66.sp)
        Spacer(Modifier.height(26.dp))
        OnboardingBody(
            strong = "push-ups, powered up.",
            rest = if (cameraEnabled) {
                " watts up counts your reps hands-free, keeps your streak alive, and shows you the world pushing with you."
            } else {
                " watts up keeps your reps, streak and history one tap away, and shows you the world pushing with you."
            },
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "no account. no paywall. your workouts stay on your phone.",
            color = colors.inkMuted,
            style = WattsType.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PageScaffold(
    ctaText: String,
    ctaEnabled: Boolean,
    onCta: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            content = { content() },
        )
        Spacer(Modifier.height(12.dp))
        PillButton(
            text = ctaText,
            onClick = onCta,
            enabled = ctaEnabled,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun CountingPage(onNext: () -> Unit) {
    val colors = WattsTheme.colors
    val cameraEnabled = BuildConfig.CAMERA_COUNTING
    PageScaffold(
        ctaText = "got it",
        ctaEnabled = true,
        onCta = onNext,
    ) {
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(222.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(colors.surface),
        ) {
            if (cameraEnabled) {
                FaceDistanceArt(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                )
            } else {
                ManualCountArt(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                )
            }
        }
        Spacer(Modifier.height(26.dp))
        MicroLabel(text = "HOW IT COUNTS")
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (cameraEnabled) "hands-free reps." else "tap to count.",
            color = colors.ink,
            style = OnboardingTitleStyle,
        )
        Spacer(Modifier.height(12.dp))
        if (cameraEnabled) {
            OnboardingBody(
                strong = "set your phone on the floor facing you.",
                rest = " watts up watches how close your face gets to the camera and counts every clean rep. no wearables, no tapping.",
            )
        } else {
            OnboardingBody(
                strong = "keep your phone within reach.",
                rest = " tap +1 after every rep. no camera, no setup, no wearables, and it works on any phone.",
            )
        }
        Spacer(Modifier.height(18.dp))
        if (cameraEnabled) {
            CheckBullet("front camera only")
            CheckBullet("frames stay on your phone")
            CheckBullet("tap +1 anytime to add a missed rep")
        } else {
            CheckBullet("no camera permission needed")
            CheckBullet("works on any phone")
            CheckBullet("hold finish set when a set is done")
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun OptInPage(
    selection: Boolean?,
    submitting: Boolean,
    onSelect: (Boolean) -> Unit,
    onComplete: () -> Unit,
) {
    val colors = WattsTheme.colors
    PageScaffold(
        ctaText = "continue",
        ctaEnabled = selection != null && !submitting,
        onCta = onComplete,
    ) {
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(colors.surface),
        ) {
            GlobeLockArt(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 48.dp, vertical = 12.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        MicroLabel(text = "YOUR CALL")
        Spacer(Modifier.height(8.dp))
        Text(
            text = "your reps. your call.",
            color = colors.ink,
            style = OnboardingTitleStyle,
        )
        Spacer(Modifier.height(10.dp))
        OnboardingBody(
            strong = "see the live global count anytime.",
            rest = " sharing is opt-in: we only send a finished workout's rep count, a random install ID and finish time.",
        )
        Spacer(Modifier.height(16.dp))
        OptInOption(
            selected = selection == true,
            title = "join the global count",
            subtitle = "add my workout totals to the live world count.",
            icon = Icons.Rounded.Public,
            onClick = { onSelect(true) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OptInOption(
            selected = selection == false,
            title = "keep it local",
            subtitle = "nothing leaves this phone. you can change this anytime.",
            icon = Icons.Rounded.Lock,
            onClick = { onSelect(false) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(14.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = if (BuildConfig.CAMERA_COUNTING) {
                    "never shared: camera frames, face data, location, contacts or an account."
                } else {
                    "never shared: location, contacts or an account."
                },
                color = colors.inkMuted,
                style = WattsType.body.copy(fontSize = 13.sp, lineHeight = 17.sp),
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ProfileSetupPage(
    name: String,
    avatar: String?,
    submitting: Boolean,
    onNameChange: (String) -> Unit,
    onAvatarSelect: (String) -> Unit,
    onSkip: () -> Unit,
    onComplete: () -> Unit,
) {
    val colors = WattsTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(6.dp))
            MicroLabel(text = "MAKE IT YOURS")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "make it yours.",
                color = colors.ink,
                style = OnboardingTitleStyle,
            )
            Spacer(Modifier.height(10.dp))
            OnboardingBody(
                strong = "pick a name and an avatar.",
                rest = " this is optional. skip and we'll pick something motivating for you.",
            )
            Spacer(Modifier.height(22.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(colors.surface)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .background(if (avatar != null) colors.volt else colors.surfaceAlt, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = avatar ?: "✨",
                            style = TextStyle(fontSize = 42.sp, lineHeight = 46.sp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = name.trim().ifBlank { "your name" },
                        color = if (name.isBlank()) colors.inkFaint else colors.ink,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 25.sp,
                            lineHeight = 28.sp,
                            letterSpacing = (-0.6).sp,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "name",
                color = colors.inkMuted,
                style = WattsType.label.copy(letterSpacing = 1.2.sp),
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                BasicTextField(
                    value = name,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        lineHeight = 21.sp,
                        color = colors.ink,
                    ),
                    cursorBrush = SolidColor(colors.ink),
                    decorationBox = { inner ->
                        if (name.isEmpty()) {
                            Text(
                                text = "your name",
                                color = colors.inkFaint,
                                style = TextStyle(
                                    fontFamily = InterTight,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 17.sp,
                                    lineHeight = 21.sp,
                                ),
                            )
                        }
                        inner()
                    },
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "avatar",
                color = colors.inkMuted,
                style = WattsType.label.copy(letterSpacing = 1.2.sp),
            )
            Spacer(Modifier.height(10.dp))
            ProfileDefaults.avatars.chunked(4).forEach { rowAvatars ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowAvatars.forEach { option ->
                        val selected = avatar == option
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (selected) colors.volt else colors.surface, RoundedCornerShape(18.dp))
                                .border(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) colors.ink else colors.hairline,
                                    RoundedCornerShape(18.dp),
                                )
                                .clickable(role = Role.RadioButton) { onAvatarSelect(option) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = option,
                                style = TextStyle(fontSize = 25.sp, lineHeight = 28.sp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(10.dp))
        PillButton(
            text = "start moving",
            onClick = onComplete,
            enabled = !submitting,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "skip for now",
            color = colors.inkMuted,
            style = WattsType.bodyStrong.copy(fontSize = 15.sp, lineHeight = 20.sp),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !submitting, onClick = onSkip)
                .padding(vertical = 10.dp),
        )
    }
}

@Composable
private fun OptInOption(
    selected: Boolean,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WattsTheme.colors
    val shape = RoundedCornerShape(26.dp)
    val borderColor = if (selected) colors.ink else colors.hairline
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .clip(shape)
            .background(colors.surface, shape)
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(if (selected) colors.volt else colors.surfaceAlt, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.inkOnVolt else colors.ink,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.ink,
                style = WattsType.settingTitle.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = colors.inkMuted,
                style = WattsType.settingSubtitle,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(if (selected) colors.volt else Color.Transparent, CircleShape)
                .border(1.5.dp, if (selected) colors.ink else colors.hairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.inkOnVolt,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun OnboardingBody(strong: String, rest: String) {
    val colors = WattsTheme.colors
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = colors.ink, fontWeight = FontWeight.SemiBold)) {
                append(strong)
            }
            withStyle(SpanStyle(color = colors.inkMuted, fontWeight = FontWeight.Medium)) {
                append(rest)
            }
        },
        style = WattsType.body.copy(fontSize = 17.sp, lineHeight = 24.sp),
    )
}

@Composable
private fun CheckBullet(text: String) {
    val colors = WattsTheme.colors
    Row(
        modifier = Modifier.padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(colors.volt, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.inkOnVolt,
                modifier = Modifier.size(14.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            color = colors.ink,
            style = WattsType.bodyStrong.copy(fontSize = 15.sp, lineHeight = 20.sp),
        )
    }
}
