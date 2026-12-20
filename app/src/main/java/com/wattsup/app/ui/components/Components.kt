package com.wattsup.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wattsup.app.util.formatCompactCount
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.ui.theme.WorkoutBg
import com.wattsup.app.ui.theme.WorkoutGlass
import com.wattsup.app.ui.theme.WorkoutGlassBorder
import com.wattsup.app.ui.theme.WorkoutText
import kotlin.math.abs
import kotlin.math.roundToInt

/** Brand wordmark: lowercase "watts" in Plus Jakarta Sans ExtraBold/Black plus a compact volt up-arrow badge. */
@Composable
fun WattsWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 28.sp,
    color: Color = WattsTheme.colors.ink,
    badgeColor: Color = WattsTheme.colors.volt,
    badgeContentColor: Color = WattsTheme.colors.inkOnVolt,
) {
    val badgeSize = (fontSize.value * 0.78f).dp
    val corner = (fontSize.value * 0.25f).dp
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "watts",
            color = color,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Black,
                fontSize = fontSize,
                lineHeight = fontSize * 1.02f,
                letterSpacing = (-0.055f * fontSize.value).sp,
            ),
            maxLines = 1,
        )
        Spacer(Modifier.width((fontSize.value * 0.10f).dp))
        Box(
            modifier = Modifier
                .size(badgeSize)
                .background(badgeColor, RoundedCornerShape(corner)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "up",
                tint = badgeContentColor,
                modifier = Modifier.size(badgeSize * 0.76f),
            )
        }
    }
}

/**
 * Pill button colour treatments. [Ink], [Surface], [Volt], [Ghost] and [Danger] follow the app
 * theme; [White] and [Glass] are fixed dark-surface treatments for the always-dark workout screen.
 */
enum class PillStyle { Ink, Surface, Volt, Ghost, Danger, White, Glass }

/** Full-rounded action button with scale press feedback and a consistent 58 dp minimum height. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: PillStyle = PillStyle.Ink,
    height: Dp = 58.dp,
    leadingIcon: ImageVector? = null,
    leadingIconInBadge: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
) {
    val colors = WattsTheme.colors
    val container: Color
    val content: Color
    var border: Color? = null
    when (style) {
        PillStyle.Ink -> {
            container = colors.ink
            content = colors.onInk
        }
        PillStyle.Surface -> {
            container = colors.surface
            content = colors.ink
            border = colors.hairline
        }
        PillStyle.Volt -> {
            container = colors.volt
            content = colors.inkOnVolt
        }
        PillStyle.Ghost -> {
            container = Color.Transparent
            content = colors.ink
        }
        PillStyle.Danger -> {
            container = colors.danger
            content = Color.White
        }
        PillStyle.White -> {
            container = WorkoutText
            content = WorkoutBg
        }
        PillStyle.Glass -> {
            container = WorkoutGlass
            content = WorkoutText
            border = WorkoutGlassBorder
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "pillPress",
    )

    val shape = RoundedCornerShape(percent = 50)
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.35f)
            .clip(shape)
            .background(container, shape)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = height)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                if (leadingIconInBadge) {
                    val badgeContainer = if (style == PillStyle.Ink) colors.volt else colors.ink
                    val badgeTint = if (style == PillStyle.Ink) colors.inkOnVolt else colors.onInk
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(badgeContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = badgeTint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = content,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = text,
                style = WattsType.button,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Plain text action with press alpha, used for tertiary actions such as "finish workout". */
@Composable
fun GhostTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = WattsTheme.colors.inkMuted,
    enabled: Boolean = true,
    fontSize: TextUnit = 15.sp,
    fontWeight: FontWeight = FontWeight.SemiBold,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(percent = 50))
            .alpha(if (pressed) 0.55f else if (enabled) 1f else 0.35f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = color,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = fontWeight,
                fontSize = fontSize,
                lineHeight = fontSize * 1.2f,
                letterSpacing = (-0.1).sp,
            ),
            textAlign = TextAlign.Center,
        )
    }
}

/** Circular icon button with consistent press scale. Used for back, settings, close, toggle. */
@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = WattsTheme.colors.surface,
    contentColor: Color = WattsTheme.colors.ink,
    borderColor: Color? = WattsTheme.colors.hairline,
    size: Dp = 46.dp,
    iconSize: Dp = 21.dp,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.93f else 1f,
        animationSpec = tween(90),
        label = "circlePress",
    )
    val shape = CircleShape
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(containerColor, shape)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Inset pill with equal-width options; the selected ink pill glides between choices with a
 * spring and a horizontal motion blur tied to its velocity, crisp again once it settles.
 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
) {
    val colors = WattsTheme.colors
    val shape = RoundedCornerShape(percent = 50)
    val count = options.size.coerceAtLeast(1)
    val safeIndex = selectedIndex.coerceIn(0, count - 1)
    val pillPosition = remember { Animatable(safeIndex.toFloat()) }
    LaunchedEffect(safeIndex) {
        pillPosition.animateTo(
            targetValue = safeIndex.toFloat(),
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(colors.surfaceAlt, shape)
            .selectableGroup(),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
        ) {
            val segmentWidth = maxWidth / count
            MotionBlurBox(
                position = { pillPosition.value },
                velocity = { pillPosition.velocity },
                maxBlurDp = 7f,
                velocityScale = 0.8f,
                color = colors.ink,
                shape = shape,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (segmentWidth.toPx() * pillPosition.value).roundToInt(),
                            y = 0,
                        )
                    }
                    .width(segmentWidth)
                    .fillMaxHeight(),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == safeIndex
                val textColor by animateColorAsState(
                    targetValue = if (selected) colors.onInk else colors.inkMuted,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    label = "segmentText",
                )
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(shape)
                        .selectable(
                            selected = selected,
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.RadioButton,
                            onClick = { onSelect(index) },
                        )
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = textColor,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            lineHeight = 16.sp,
                            letterSpacing = (-0.15).sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/**
 * Custom switch: 52 × 32 dp track with a spring-driven thumb and animated colors. On = ink track
 * with onInk thumb; off = surfaceAlt track with inkFaint thumb. The 54 × 44 dp touch target wraps
 * it. A subtle horizontal blur follows thumb velocity and clears at rest.
 */
@Composable
fun WattsSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
    onTrackColor: Color? = null,
    offTrackColor: Color? = null,
    onThumbColor: Color? = null,
    offThumbColor: Color? = null,
    offBorderColor: Color? = null,
) {
    val colors = WattsTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val thumbPosition = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) {
        thumbPosition.animateTo(
            targetValue = if (checked) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.76f, stiffness = 440f),
        )
    }
    val trackColor by animateColorAsState(
        targetValue = if (checked) onTrackColor ?: colors.ink else offTrackColor ?: colors.surfaceAlt,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "switchTrack",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) Color.Transparent else offBorderColor ?: colors.hairline,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "switchBorder",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) onThumbColor ?: colors.onInk else offThumbColor ?: colors.inkFaint,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "switchThumbColor",
    )
    val trackShape = RoundedCornerShape(percent = 50)
    val thumbShape = CircleShape
    val trackWidth = 52.dp
    val thumbSize = 24.dp
    val thumbInset = 4.dp
    val thumbTravel = trackWidth - thumbSize - thumbInset * 2
    Box(
        modifier = modifier
            .width(54.dp)
            .height(44.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            )
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(trackWidth)
                .height(32.dp)
                .background(trackColor, trackShape)
                .border(1.dp, borderColor, trackShape),
        ) {
            MotionBlurBox(
                position = { thumbPosition.value },
                velocity = { thumbPosition.velocity },
                maxBlurDp = 4.5f,
                velocityScale = 0.75f,
                color = thumbColor,
                shape = thumbShape,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset {
                        val x = thumbInset + thumbTravel * thumbPosition.value
                        IntOffset(x.roundToPx(), 0)
                    }
                    .size(thumbSize),
            )
        }
    }
}

/**
 * Box whose horizontal blur follows an animation velocity while it moves. The render effect is
 * applied inside [graphicsLayer] so each frame reads the live velocity without recomposition and
 * resting UI skips the effect entirely.
 */
@Composable
private fun MotionBlurBox(
    position: () -> Float,
    velocity: () -> Float,
    maxBlurDp: Float,
    velocityScale: Float,
    color: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val useRenderEffect = remember { android.os.Build.VERSION.SDK_INT >= 31 }
    Box(
        modifier = modifier.graphicsLayer {
            // Reading the animated position inside the layer subscribes the layer to every frame;
            // Animatable.velocity is a plain field, so it must be sampled on those frames.
            val frame = position()
            if (frame.isFinite()) {
                val radiusPx = (abs(velocity()) * velocityScale)
                    .coerceIn(0f, maxBlurDp)
                    .dp
                    .toPx()
                if (radiusPx >= 0.5f && useRenderEffect) {
                    renderEffect = BlurEffect(
                        radiusPx,
                        (radiusPx * 0.45f).coerceAtLeast(0.5f),
                        TileMode.Decal,
                    )
                } else {
                    renderEffect = null
                }
                // Slight horizontal stretch accompanies the blur so motion reads below API 31 too.
                val stretch = (radiusPx / maxBlurDp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                scaleX = 1f + stretch * 0.045f
            }
        }.background(color, shape),
    )
}

/** Small uppercase monospaced label used for sections and steps. */
@Composable
fun MicroLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = WattsTheme.colors.inkMuted,
    fontSize: TextUnit = 11.sp,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = WattsType.label.copy(fontSize = fontSize, lineHeight = fontSize * 1.3f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Surface card with the standard 30 dp hero radius. */
@Composable
fun WattsCard(
    modifier: Modifier = Modifier,
    color: Color = WattsTheme.colors.surface,
    radius: Dp = 30.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(radius),
        color = color,
        contentColor = WattsTheme.colors.ink,
        content = { Column(content = content) },
    )
}

/** Row inside a settings card: title, optional subtitle and trailing content. */
@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleColor: Color = WattsTheme.colors.ink,
    subtitleColor: Color = WattsTheme.colors.inkMuted,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = WattsTheme.colors
    val rowModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Button,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(rowModifier)
            .padding(horizontal = 20.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = WattsType.settingTitle,
                color = titleColor,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = WattsType.settingSubtitle,
                    color = subtitleColor,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** Custom rounded dialog wrapper used across the app so system AlertDialogs stay off-brand. */
@Composable
fun WattsDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            shape = RoundedCornerShape(32.dp),
            color = WattsTheme.colors.surface,
            contentColor = WattsTheme.colors.ink,
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = title,
                    style = WattsType.dialogTitle,
                    color = WattsTheme.colors.ink,
                )
                Spacer(Modifier.height(12.dp))
                content()
            }
        }
    }
}

/**
 * Bottom drawer used for contextual details and confirmations. Slides up from the bottom edge with
 * a drag handle and dismisses on scrim tap or system Back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WattsBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = WattsTheme.colors.surface,
    contentColor: Color = WattsTheme.colors.ink,
    handleColor: Color = WattsTheme.colors.inkFaint.copy(alpha = 0.55f),
    partiallyExpanded: Boolean = false,
    fillAvailableHeight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = !partiallyExpanded)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = containerColor,
        contentColor = contentColor,
        scrimColor = Color.Black.copy(alpha = 0.50f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .then(if (fillAvailableHeight) Modifier.statusBarsPadding() else Modifier)
                    .padding(top = 12.dp, bottom = 10.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .background(handleColor, RoundedCornerShape(percent = 50)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fillAvailableHeight) Modifier.fillMaxHeight() else Modifier)
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 24.dp),
            content = content,
        )
    }
}

/** Shared stat cell: mechanical rolling value over a lowercase label (or the inverse for strips). */
@Composable
fun StatCell(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    valueColor: Color = WattsTheme.colors.ink,
    labelColor: Color = WattsTheme.colors.inkMuted,
    valueSize: TextUnit = 28.sp,
    labelSize: TextUnit = 13.sp,
    alignment: Alignment.Horizontal = Alignment.Start,
    formatter: (Int) -> String = { formatCompactCount(it) },
    durationMs: Int = 560,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = alignment,
    ) {
        RollingNumber(
            value = value,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Bold,
                fontSize = valueSize,
                lineHeight = valueSize,
                letterSpacing = (-0.03f * valueSize.value).sp,
            ),
            color = valueColor,
            modifier = Modifier.fillMaxWidth(),
            durationMs = durationMs,
            formatter = formatter,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = labelColor,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Medium,
                fontSize = labelSize,
                lineHeight = labelSize * 1.25f,
                letterSpacing = (-0.05).sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
